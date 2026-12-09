package com.auction.server.dao;

import com.auction.common.model.Auction;
import java.util.List;

/** Persistence contract for server-managed auctions. */
public interface AuctionDao {
  /** Stores or updates an auction instance. */
  void save(Auction auction);

  /** Returns a snapshot list of all stored auctions. */
  List<Auction> findAll();
}
