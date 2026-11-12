package com.auction.common.model;
import java.time.LocalDateTime;
public class BidTransaction extends Entity {
    private final Bidder bidder;
    private final long amount;
    private final LocalDateTime bidTime;
    public BidTransaction(Bidder bidder, long amount, LocalDateTime bidTime) {
        this.bidder = bidder;
        this.amount = amount;
        this.bidTime = bidTime;
    }
    public Bidder getBidder() {
        return bidder;
    }
    public long getAmount() {
        return amount;
    }
    public LocalDateTime getBidTime() {
        return bidTime;
    }
}
