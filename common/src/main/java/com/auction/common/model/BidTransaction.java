package com.auction.common.model;
import java.time.LocalDateTime;
public class BidTransaction extends Entity {
    private final Bidder bidder;
    private final double amount;
    private final LocalDateTime bidTime;
    public BidTransaction(Bidder bidder, double amount, LocalDateTime bidTime) {
        this.bidder = bidder;
        this.amount = amount;
        this.bidTime = bidTime;
    }
    public Bidder getBidder() {
        return bidder;
    }
    public double getAmount() {
        return amount;
    }
    public LocalDateTime getBidTime() {
        return bidTime;
    }
}
