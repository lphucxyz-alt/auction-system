
package com.auction.common.model;

import com.auction.common.util.Money;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public class Auction extends Entity {

    private static final ScheduledExecutorService autoCloseScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "auction-auto-close");
                thread.setDaemon(true);
                return thread;
            });

    private final Item item;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    // Sử dụng long để lưu tiền VND nguyên
    private final long startingPrice;

    private AuctionStatus status;
    private long currentHighestPrice;

    private final List<BidTransaction> bidHistory;
    private Bidder currentLeader;
    private Bidder winner;

    private final List<AuctionObserver> observers;

    private final ReentrantLock lock;
    private long bidVersion;

    public Auction(
            Item item,
            LocalDateTime startTime,
            LocalDateTime endTime) {

        super();

        if (item == null || startTime == null || endTime == null) {
            throw new IllegalArgumentException(
                    "Item, startTime và endTime không được null");
        }

        if (endTime.isBefore(startTime)) {
            throw new IllegalArgumentException(
                    "Thời gian kết thúc phải sau thời gian bắt đầu");
        }

        long price = item.getStartingPrice();

        if (price <= 0 || price > Money.MAX_VND) {
            throw new IllegalArgumentException(
                    "Giá khởi điểm không hợp lệ: " + price);
        }

        this.item = item;
        this.startTime = startTime;
        this.endTime = endTime;
        this.startingPrice = price;

        this.currentHighestPrice = startingPrice;
        this.status = AuctionStatus.OPEN;

        this.bidHistory = new ArrayList<>();
        this.observers = new ArrayList<>();

        this.lock = new ReentrantLock();
        this.bidVersion = 0L;
    }

    // Chuyển trạng thái phiên đấu giá thông qua AuctionStatus
    private void transitionTo(AuctionStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException(
                    "Không thể chuyển từ " + status + " sang " + next);
        }

        status = next;
    }

    // Bắt đầu phiên đấu giá
    public void start() {
        lock.lock();
        try {
            transitionTo(AuctionStatus.RUNNING);
            scheduleAutoCloseLocked();
        } finally {
            lock.unlock();
        }
    }

    // Kết thúc phiên đấu giá
    public void finish() {
        lock.lock();
        try {
            finishInternal();
        } finally {
            lock.unlock();
        }
    }

    private void finishInternal() {

        // Không thực hiện lại nếu phiên đã kết thúc
        if (status == AuctionStatus.FINISHED
                || status == AuctionStatus.PAID
                || status == AuctionStatus.CANCELED) {
            return;
        }

        transitionTo(AuctionStatus.FINISHED);

        // Người đặt giá cao nhất trở thành người thắng
        winner = currentLeader;
    }

    // Đánh dấu phiên đấu giá đã thanh toán
    public void markPaid() {
        lock.lock();
        try {
            transitionTo(AuctionStatus.PAID);
        } finally {
            lock.unlock();
        }
    }

    // Hủy phiên đấu giá
    public void cancel() {
        lock.lock();
        try {
            if (status == AuctionStatus.CANCELED) {
                return;
            }

            transitionTo(AuctionStatus.CANCELED);
        } finally {
            lock.unlock();
        }
    }

    // Tham gia đấu giá
    public void placeBid(Bidder bidder, long amount)
            throws AuctionClosedException, InvalidBidException {

        if (bidder == null) {
            throw new IllegalArgumentException(
                    "Bidder không được null");
        }

        BidEvent eventToNotify;

        lock.lock();
        try {
            if (status != AuctionStatus.RUNNING) {
                throw new AuctionClosedException(
                        "Phiên đấu giá không ở trạng thái RUNNING");
            }

            LocalDateTime now = LocalDateTime.now();

            if (!now.isBefore(endTime)) {
                finishInternal();

                throw new AuctionClosedException(
                        "Phiên đấu giá đã hết thời gian");
            }

            // Kiểm tra số tiền đặt giá
            if (amount <= currentHighestPrice
                    || amount > Money.MAX_VND) {

                throw new InvalidBidException(
                        "Giá đặt không hợp lệ. Giá hiện tại: "
                                + currentHighestPrice);
            }

            long previousPrice = currentHighestPrice;

            currentHighestPrice = amount;
            currentLeader = bidder;

            bidHistory.add(
                    new BidTransaction(bidder, amount, now));

            long version = ++bidVersion;

            eventToNotify = new BidEvent(
                    this,
                    bidder,
                    amount,
                    previousPrice,
                    now,
                    version
            );

        } finally {
            lock.unlock();
        }

        // Thông báo Observer sau khi giải phóng lock
        notifyBidObservers(eventToNotify);
    }

    // Tự động đóng phiên đấu giá
    private void scheduleAutoCloseLocked() {

        long delayMillis = Duration.between(
                LocalDateTime.now(),
                endTime
        ).toMillis();

        if (delayMillis <= 0) {
            finishInternal();
        } else {
            autoCloseScheduler.schedule(
                    this::finish,
                    delayMillis,
                    TimeUnit.MILLISECONDS
            );
        }
    }

    // Đăng ký Observer
    public void addObserver(AuctionObserver observer) {

        if (observer == null) {
            throw new IllegalArgumentException(
                    "Observer cannot be null");
        }

        lock.lock();
        try {
            if (!observers.contains(observer)) {
                observers.add(observer);
            }
        } finally {
            lock.unlock();
        }
    }

    public void removeObserver(AuctionObserver observer) {

        if (observer == null) {
            return;
        }

        lock.lock();
        try {
            observers.remove(observer);
        } finally {
            lock.unlock();
        }
    }

    private void notifyBidObservers(BidEvent event) {

        List<AuctionObserver> observerCopy;

        lock.lock();
        try {
            observerCopy = new ArrayList<>(observers);
        } finally {
            lock.unlock();
        }

        for (AuctionObserver observer : observerCopy) {
            try {
                observer.onBidPlaced(event);
            } catch (RuntimeException e) {
                System.err.println(
                        "Observer error: " + e.getMessage());
            }
        }
    }

    public Item getItem() {
        return item;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public long getStartingPrice() {
        return startingPrice;
    }

    public long getCurrentHighestPrice() {
        lock.lock();
        try {
            return currentHighestPrice;
        } finally {
            lock.unlock();
        }
    }

    public AuctionStatus getStatus() {
        lock.lock();
        try {
            return status;
        } finally {
            lock.unlock();
        }
    }

    public Bidder getCurrentLeader() {
        lock.lock();
        try {
            return currentLeader;
        } finally {
            lock.unlock();
        }
    }

    public Bidder getWinner() {
        lock.lock();
        try {
            return winner;
        } finally {
            lock.unlock();
        }
    }

    public List<BidTransaction> getBidHistory() {
        lock.lock();
        try {
            return Collections.unmodifiableList(
                    new ArrayList<>(bidHistory));
        } finally {
            lock.unlock();
        }
    }

    public long getCurrentPrice() {
        return getCurrentHighestPrice();
    }

    public Bidder getHighestBidder() {
        return getCurrentLeader();
    }
}
