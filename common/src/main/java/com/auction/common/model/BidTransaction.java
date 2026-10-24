package com.auction.common.model;
import java.time.LocalDateTime;
public class BidTransaction {
    private String id;
    private double amount;
    private LocalDateTime bidTime;
    public BidTransaction(String id, double amount, LocalDateTime bidTime) {
        this.id = id;
        this.amount = amount;
        this.bidTime = bidTime;
    }
    public double getAmount() {
        return amount;
    }
    public LocalDateTime getBidTime() {
        return bidTime;
    }
}
