
package com.auction.common.model;

import java.time.LocalDateTime;

public final class BidEvent {

    private final Auction auction;
    private final Bidder bidder;
    private final long amount;
    private final long previousPrice;
    private final LocalDateTime timestamp;
    private final long version;

    // Constructor có 5 tham số
    public BidEvent(
            Auction auction,
            Bidder bidder,
            long amount,
            long previousPrice,
            LocalDateTime timestamp) {

        this(auction, bidder, amount, previousPrice, timestamp, 0L);
    }

    // Constructor có 6 tham số
    public BidEvent(
            Auction auction,
            Bidder bidder,
            long amount,
            long previousPrice,
            LocalDateTime timestamp,
            long version) {

        if (auction == null || bidder == null || timestamp == null) {
            throw new IllegalArgumentException(
                    "Auction, bidder and timestamp cannot be null");
        }

        if (amount < 0 || previousPrice < 0) {
            throw new IllegalArgumentException(
                    "Bid prices cannot be negative");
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

    public long getAmount() {
        return amount;
    }

    public long getPreviousPrice() {
        return previousPrice;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public long getVersion() {
        return version;
    }
}
