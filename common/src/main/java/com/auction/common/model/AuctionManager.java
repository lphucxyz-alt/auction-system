package com.auction.common.model;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe Singleton catalog managing domain {@link Item} instances.
 *
 * <p>Scoped strictly to Role A (domain catalog): auction lifecycle and bidding live in Role B's
 * {@code Auction} and {@code AuctionApplication}.
 */
public final class AuctionManager {
  private static final AuctionManager INSTANCE = new AuctionManager();

  private final Map<String, Item> items = new ConcurrentHashMap<>();

  private AuctionManager() {}

  /** Returns the single shared manager instance. */
  public static AuctionManager getInstance() {
    return INSTANCE;
  }

  /**
   * Registers a new item in the catalog.
   *
   * @param item item to add
   * @throws IllegalArgumentException if {@code item} is null or already registered
   */
  public void addItem(Item item) {
    if (item == null) {
      throw new IllegalArgumentException("Item cannot be null");
    }
    if (items.putIfAbsent(item.getId(), item) != null) {
      throw new IllegalArgumentException("Item already exists: " + item.getId());
    }
  }

  /** Finds a registered item by identifier, or returns {@code null} if absent. */
  public Item findItem(String id) {
    return id == null ? null : items.get(id);
  }

  /** Removes a registered item by identifier. */
  public boolean removeItem(String id) {
    return id != null && items.remove(id) != null;
  }

  /** Returns an immutable snapshot of all registered items. */
  public Collection<Item> getAllItems() {
    return List.copyOf(items.values());
  }
}
