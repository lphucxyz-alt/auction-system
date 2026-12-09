package com.auction.server.dao;

import com.auction.common.model.Auction;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory {@link AuctionDao} implementation. */
public class InMemoryAuctionDao implements AuctionDao {
  private final Map<String, Auction> storage = new ConcurrentHashMap<>();

  @Override
  public void save(Auction auction) {
    storage.put(auction.getId(), auction);
  }

  @Override
  public List<Auction> findAll() {
    return new ArrayList<>(storage.values());
  }
}
