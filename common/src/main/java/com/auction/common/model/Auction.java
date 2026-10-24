
package com.auction.common.model;

import java.time.LocalDateTime;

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

    public Auction(
            Item item,
            LocalDateTime startTime,
            LocalDateTime endTime) {

        super();

        if (item == null) {
            throw new IllegalArgumentException(
                    "Item cannot be null");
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
        updateStatus();
        return currentPrice;
    }

    public Bidder getHighestBidder() {
        return highestBidder;
    }

    public Status getStatus() {
        updateStatus();
        return status;
    }

    public void placeBid(Bidder bidder, double amount) {
        updateStatus();

        if (bidder == null) {
            throw new IllegalArgumentException(
                    "Bidder cannot be null");
        }

        if (status != Status.RUNNING) {
            throw new IllegalStateException(
                    "Auction is not running");
        }

        if (!Double.isFinite(amount) || amount <= currentPrice) {
            throw new IllegalArgumentException(
                    "Bid must be higher than the current price");
        }

        currentPrice = amount;
        highestBidder = bidder;
    }

    public void cancel() {
        updateStatus();

        if (status == Status.FINISHED
                || status == Status.PAID) {
            throw new IllegalStateException(
                    "Cannot cancel a finished or paid auction");
        }

        status = Status.CANCELED;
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

