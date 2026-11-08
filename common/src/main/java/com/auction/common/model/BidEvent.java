
package com.auction.common.model;

import java.time.LocalDateTime;

public final class BidEvent {

    private final Auction auction;
    private final Bidder bidder;
    private final double amount;
    private final double previousPrice;
    private final LocalDateTime timestamp;
    private final long version;

    // Constructor có 5 tham số
    public BidEvent(
            Auction auction,
            Bidder bidder,
            double amount,
            double previousPrice,
            LocalDateTime timestamp) {

        this(auction, bidder, amount, previousPrice, timestamp, 0L);
    }

    // Constructor có 6 tham số
    public BidEvent(
            Auction auction,
            Bidder bidder,
            double amount,
            double previousPrice,
            LocalDateTime timestamp,
            long version) {

        if (auction == null || bidder == null || timestamp == null) {
            throw new IllegalArgumentException(
                    "Auction, bidder and timestamp cannot be null");
        }

        if (!Double.isFinite(amount) || !Double.isFinite(previousPrice)) {
            throw new IllegalArgumentException(
                    "Bid prices must be finite");
        }

        this.auction = auction;
        this.bidder = bidder;
        this.amount = amount;
        this.previousPrice = previousPrice;
        this.timestamp = timestamp;
        this.version = version;
    }

    public Auction getAuction() {
        return auction;
    }

    public Bidder getBidder() {
        return bidder;
    }

    public double getAmount() {
        return amount;
    }

    public double getPreviousPrice() {
        return previousPrice;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public long getVersion() {
        return version;
    }
}
