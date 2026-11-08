package com.auction.common.model;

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
    private final double startingPrice;

    private AuctionStatus status;
    private double currentHighestPrice;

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

        this.item = item;
        this.startTime = startTime;
        this.endTime = endTime;
        this.startingPrice = item.getStartingPrice();

        this.currentHighestPrice = startingPrice;
        this.status = AuctionStatus.OPEN;

        this.bidHistory = new ArrayList<>();
        this.observers = new ArrayList<>();

        this.lock = new ReentrantLock();
        this.bidVersion = 0L;
    }

    // Bắt đầu phiên đấu giá
    public void start() {
        lock.lock();
        try {
            if (status != AuctionStatus.OPEN) {
                throw new IllegalStateException(
                        "Chỉ có thể bắt đầu phiên đấu giá từ trạng thái OPEN");
            }

            status = AuctionStatus.RUNNING;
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
        if (status == AuctionStatus.FINISHED
                || status == AuctionStatus.PAID
                || status == AuctionStatus.CANCELED) {
            return;
        }

        status = AuctionStatus.FINISHED;
        winner = currentLeader;
    }

    // Đánh dấu phiên đấu giá đã thanh toán
    public void markPaid() {
        lock.lock();
        try {
            if (status != AuctionStatus.FINISHED) {
                throw new IllegalStateException(
                        "Chỉ có thể chuyển sang PAID từ trạng thái FINISHED");
            }

            status = AuctionStatus.PAID;

        } finally {
            lock.unlock();
        }
    }

    // Hủy phiên đấu giá
    public void cancel() {
        lock.lock();
        try {
            if (status == AuctionStatus.FINISHED
                    || status == AuctionStatus.PAID) {
                throw new IllegalStateException(
                        "Không thể hủy phiên đã kết thúc hoặc thanh toán");
            }

            if (status == AuctionStatus.CANCELED) {
                return;
            }

            status = AuctionStatus.CANCELED;

        } finally {
            lock.unlock();
        }
    }

    // Tham gia đấu giá
    public void placeBid(Bidder bidder, double amount)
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

            if (!Double.isFinite(amount)
                    || amount <= currentHighestPrice) {

                throw new InvalidBidException(
                        "Giá đặt phải lớn hơn giá hiện tại: "
                                + currentHighestPrice);
            }

            double previousPrice = currentHighestPrice;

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

        // Thông báo sau khi giải phóng lock
        notifyBidObservers(eventToNotify);
    }

    // Tự động đóng phiên đấu giá
    private void scheduleAutoCloseLocked() {

        long delayMillis = Duration.between(
                LocalDateTime.now(), endTime).toMillis();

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

    // Hủy đăng ký Observer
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

    // Thông báo cho các Observer khi có bid mới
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

    // Getter
    public Item getItem() {
        return item;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public double getStartingPrice() {
        return startingPrice;
    }

    public double getCurrentHighestPrice() {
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

    // Các getter tương thích với tên phương thức ở phiên bản cũ
    public double getCurrentPrice() {
        return getCurrentHighestPrice();
    }

    public Bidder getHighestBidder() {
        return getCurrentLeader();
    }
}
