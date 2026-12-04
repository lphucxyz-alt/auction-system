package com.auction.server.dao;

import com.auction.common.model.Item;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory {@link ItemDao} implementation. */
public class InMemoryItemDao implements ItemDao {
  private final Map<String, Item> storage = new ConcurrentHashMap<>();

  @Override
  public void save(Item item) {
    storage.put(item.getId(), item);
  }

  @Override
  public List<Item> findAll() {
    return new ArrayList<>(storage.values());
  }
}
