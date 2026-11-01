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

    private static final ScheduledExecutorService autoCloseScheduler =
            Executors.newScheduledThreadPool(
                    Runtime.getRuntime().availableProcessors(),
                    r -> {
                        Thread t = new Thread(r, "auction-auto-close");
                        t.setDaemon(true);
                        return t;
                    });

    public Auction(Item item, LocalDateTime startTime, LocalDateTime endTime) {
        super();
        if (item == null || startTime == null || endTime == null) {
            throw new IllegalArgumentException("Item, startTime và endTime không được null");
        }
        if (endTime.isBefore(startTime)) {
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu");
        }
        this.item = item;
        this.startTime = startTime;
        this.endTime = endTime;
        this.startingPrice = item.getStartingPrice();
        this.currentHighestPrice = item.getStartingPrice();
        this.status = AuctionStatus.OPEN;
        this.bidHistory = new ArrayList<>();
        this.observers = new ArrayList<>();
        this.lock = new ReentrantLock();
        this.bidVersion = 0L;
    }

    public void addObserver(AuctionObserver observer) {
        if (observer == null) return;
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
        if (observer == null) return;
        lock.lock();
        try {
            observers.remove(observer);
        } finally {
            lock.unlock();
        }
    }

    public void start() {
        lock.lock();
        try {
            if (this.status != AuctionStatus.OPEN) {
                throw new IllegalStateException("Chỉ có thể chuyển sang RUNNING từ trạng thái OPEN. Trạng thái hiện tại: " + this.status);
            }
            this.status = AuctionStatus.RUNNING;
            scheduleAutoCloseLocked();
        } finally {
            lock.unlock();
        }
    }

    public void finish() {
        lock.lock();
        try {
            finishInternal();
        } finally {
            lock.unlock();
        }
    }

    private void finishInternal() {
        if (this.status == AuctionStatus.FINISHED || this.status == AuctionStatus.PAID || this.status == AuctionStatus.CANCELED) {
            return;
        }
        this.status = AuctionStatus.FINISHED;
        this.winner = this.currentLeader;
    }

    public void markPaid() {
        lock.lock();
        try {
            if (this.status != AuctionStatus.FINISHED) {
                throw new IllegalStateException("Chỉ có thể chuyển sang PAID từ trạng thái FINISHED");
            }
            this.status = AuctionStatus.PAID;
        } finally {
            lock.unlock();
        }
    }

    public void cancel() {
        lock.lock();
        try {
            if (this.status == AuctionStatus.PAID) {
                throw new IllegalStateException("Không thể hủy phiên đã thanh toán");
            }
            this.status = AuctionStatus.CANCELED;
        } finally {
            lock.unlock();
        }
    }

    public void placeBid(Bidder bidder, double amount) throws AuctionClosedException, InvalidBidException {
        if (bidder == null) {
            throw new IllegalArgumentException("Bidder không được null");
        }
        BidEvent eventToNotify;
        lock.lock();
        try {
            if (status != AuctionStatus.RUNNING) {
                throw new AuctionClosedException("Phiên đấu giá hiện tại không ở trạng thái RUNNING. Trạng thái hiện tại: " + this.status);
            }
            if (LocalDateTime.now().isAfter(endTime)) {
                finishInternal();
                throw new AuctionClosedException("Phiên đấu giá đã hết thời gian vào lúc " + endTime);
            }
            if (!Double.isFinite(amount) || amount <= currentHighestPrice) {
                throw new InvalidBidException("Giá đặt (" + amount + ") phải lớn hơn hẳn giá hiện tại (" + currentHighestPrice + ")");
            }
            double previousPrice = this.currentHighestPrice;
            this.currentHighestPrice = amount;
            this.currentLeader = bidder;
            LocalDateTime now = LocalDateTime.now();
            this.bidHistory.add(new BidTransaction(bidder, amount, now));
            long ver = ++this.bidVersion;
            eventToNotify = new BidEvent(this, bidder, amount, previousPrice, now, ver);
        } finally {
            lock.unlock();
        }
        notifyBidObservers(eventToNotify);
    }

    private void scheduleAutoCloseLocked() {
        long delayMillis = Duration.between(LocalDateTime.now(), endTime).toMillis();
        if (delayMillis <= 0) {
            finishInternal();
        } else {
            autoCloseScheduler.schedule(this::finish, delayMillis, TimeUnit.MILLISECONDS);
        }
    }

    private void notifyBidObservers(BidEvent event) {
        List<AuctionObserver> copy;
        lock.lock();
        try {
            copy = new ArrayList<>(observers);
        } finally {
            lock.unlock();
        }
        for (AuctionObserver observer : copy) {
            try {
                observer.onBidPlaced(event);
            } catch (Exception e) {
                System.err.println("Observer error: " + e.getMessage());
            }
        }
    }

    public Item getItem() { return item; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public double getStartingPrice() { return startingPrice; }

    public double getCurrentHighestPrice() {
        lock.lock();
        try { return currentHighestPrice; } finally { lock.unlock(); }
    }

    public AuctionStatus getStatus() {
        lock.lock();
        try { return status; } finally { lock.unlock(); }
    }

    public Bidder getCurrentLeader() {
        lock.lock();
        try { return currentLeader; } finally { lock.unlock(); }
    }

    public Bidder getWinner() {
        lock.lock();
        try { return winner; } finally { lock.unlock(); }
    }

    public List<BidTransaction> getBidHistory() {
        lock.lock();
        try { return Collections.unmodifiableList(new ArrayList<>(bidHistory)); } finally { lock.unlock(); }
    }
}
