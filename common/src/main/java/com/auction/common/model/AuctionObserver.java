package com.auction.common.model;

@FunctionalInterface
public interface AuctionObserver {
    void onBidPlaced(BidEvent event);
}
