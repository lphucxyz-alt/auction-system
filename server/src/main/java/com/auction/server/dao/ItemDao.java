package com.auction.server.dao;

import com.auction.common.model.Item;
import java.util.List;

/** Persistence contract for auction items managed on the server. */
public interface ItemDao {
  /** Stores or updates an auction item. */
  void save(Item item);

  /** Returns a snapshot list of all stored items. */
  List<Item> findAll();
}
