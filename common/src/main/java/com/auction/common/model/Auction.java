
package com.auction.common.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantLock;

public class Auction extends Entity {

    public enum Status {
        OPEN,
        RUNNING,
        FINISHED,
        PAID,
        CANCELED
    }

    private final Item item;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    private double currentPrice;
    private Bidder highestBidder;
    private Status status;

    private final List<AuctionObserver> observers =
            new CopyOnWriteArrayList<>();

    private final ReentrantLock bidLock = new ReentrantLock();

    private long version = 0;

    public Auction(
            Item item,
            LocalDateTime startTime,
            LocalDateTime endTime) {

        super();

        if (item == null) {
            throw new IllegalArgumentException("Item cannot be null");
        }

        if (startTime == null || endTime == null
                || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time");
        }

        this.item = item;
        this.startTime = startTime;
        this.endTime = endTime;
        this.currentPrice = item.getStartingPrice();
        this.highestBidder = null;
        this.status = Status.OPEN;

        updateStatus();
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

    public double getCurrentPrice() {
        bidLock.lock();
        try {
            updateStatus();
            return currentPrice;
        } finally {
            bidLock.unlock();
        }
    }

    public Bidder getHighestBidder() {
        bidLock.lock();
        try {
            return highestBidder;
        } finally {
            bidLock.unlock();
        }
    }

    public Status getStatus() {
        bidLock.lock();
        try {
            updateStatus();
            return status;
        } finally {
            bidLock.unlock();
        }
    }

    public void addObserver(AuctionObserver observer) {
        if (observer == null) {
            throw new IllegalArgumentException(
                    "Observer cannot be null");
        }

        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void removeObserver(AuctionObserver observer) {
        observers.remove(observer);
    }

    private void notifyObservers(BidEvent event) {
        for (AuctionObserver observer : observers) {
            try {
                observer.onBidPlaced(event);
            } catch (RuntimeException exception) {

            }
        }
    }

    public void placeBid(Bidder bidder, double amount) {

        BidEvent event;

        bidLock.lock();
        try {
            updateStatus();

            if (bidder == null) {
                throw new IllegalArgumentException(
                        "Bidder cannot be null");
            }

            if (status != Status.RUNNING) {
                throw new IllegalStateException(
                        "Auction is not running");
            }

            if (!Double.isFinite(amount)
                    || amount <= currentPrice) {
                throw new IllegalArgumentException(
                        "Bid must be higher than the current price");
            }

            double previousPrice = currentPrice;

            currentPrice = amount;
            highestBidder = bidder;
            version++;

            event = new BidEvent(
                    this,
                    bidder,
                    amount,
                    previousPrice,
                    LocalDateTime.now(),
                    version
            );

        } finally {
            bidLock.unlock();
        }

        notifyObservers(event);
    }

    public void cancel() {
        bidLock.lock();
        try {
            updateStatus();

            if (status == Status.FINISHED
                    || status == Status.PAID) {
                throw new IllegalStateException(
                        "Cannot cancel a finished or paid auction");
            }

            status = Status.CANCELED;
        } finally {
            bidLock.unlock();
        }
    }

    private void updateStatus() {
        if (status == Status.CANCELED
                || status == Status.PAID
                || status == Status.FINISHED) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        if (now.isBefore(startTime)) {
            status = Status.OPEN;
        } else if (now.isBefore(endTime)) {
            status = Status.RUNNING;
        } else {
            status = Status.FINISHED;
        }
    }
}
