package com.auction.common.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

public class Auction {
    private String id;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private AuctionStatus status;
    private List<BidTransaction> bidHistory;
    private Bidder highestBidder;
    private double currentPrice;
    private final ReentrantLock lock;
    public Auction(String id, LocalDateTime startTime, LocalDateTime endTime, double startingPrice) {
        this.id = id;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = AuctionStatus.OPEN;
        this.bidHistory = new ArrayList<>();
        this.currentPrice = startingPrice;
        this.lock = new ReentrantLock();
    }
    public void start() {
        this.status = AuctionStatus.RUNNING;
    }
    public void placeBid(Bidder bidder, double amount) throws Exception {
        lock.lock();
        try {
            if (status != AuctionStatus.RUNNING) {
                throw new Exception("Auction is not running");
            }
            if (LocalDateTime.now().isAfter(endTime)) {
                finish();
                throw new Exception("Auction time has expired");
            }
            if (amount <= currentPrice) {
                throw new Exception("Bid amount must be strictly higher than current price");
            }
            currentPrice = amount;
            highestBidder = bidder;
            BidTransaction transaction = new BidTransaction(
                    java.util.UUID.randomUUID().toString(),
                    amount,
                    LocalDateTime.now()
            );
            bidHistory.add(transaction);
        } finally {
            lock.unlock();
        }
    }
    public void finish() {
        status = AuctionStatus.FINISHED;
    }
    public Bidder getHighestBidder() {
        return highestBidder;
    }
}
