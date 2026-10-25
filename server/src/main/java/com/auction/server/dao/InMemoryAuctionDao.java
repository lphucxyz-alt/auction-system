package com.auction.server.dao;
import com.auction.common.model.Auction;
import java.util.*;

public class InMemoryAuctionDao implements AuctionDao {
    private Map<String, Auction> storage = new HashMap<>();

    @Override
    public void save(Auction auction) {
        storage.put(auction.getId(), auction);
    }

    @Override
    public List<Auction> findAll() {
        return new ArrayList<>(storage.values());
    }
}