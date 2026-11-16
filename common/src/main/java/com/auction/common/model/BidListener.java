package com.auction.common.model;

public interface BidListener {
    void onNewBid(String auctionId, BidTransaction bid);
}