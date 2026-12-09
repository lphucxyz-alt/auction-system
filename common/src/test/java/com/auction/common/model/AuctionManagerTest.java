package com.auction.common.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import org.junit.jupiter.api.Test;

/** Unit tests for Role A's Singleton {@link AuctionManager} item catalog. */
class AuctionManagerTest {
  private final AuctionManager manager = AuctionManager.getInstance();

  @Test
  void getInstanceShouldReturnSameObject() {
    assertSame(AuctionManager.getInstance(), AuctionManager.getInstance());
  }

  @Test
  void shouldAddFindAndRemoveItem() {
    Item item = new Electronics("Laptop", "Gaming laptop", 1000L, 24);

    manager.addItem(item);
    assertSame(item, manager.findItem(item.getId()));
    assertTrue(manager.removeItem(item.getId()));
    assertNull(manager.findItem(item.getId()));
    assertFalse(manager.removeItem(item.getId()));
  }

  @Test
  void shouldRejectNullAndDuplicateItems() {
    assertThrows(IllegalArgumentException.class, () -> manager.addItem(null));

    Item item = new Electronics("Phone", "Smartphone", 500L, 12);
    manager.addItem(item);
    try {
      assertThrows(IllegalArgumentException.class, () -> manager.addItem(item));
    } finally {
      manager.removeItem(item.getId());
    }
  }

  @Test
  void findAndRemoveShouldHandleNullIds() {
    assertNull(manager.findItem(null));
    assertFalse(manager.removeItem(null));
  }

  @Test
  void getAllItemsShouldReturnUnmodifiableSnapshot() {
    Item item = new Electronics("Tablet", "Android tablet", 700L, 12);
    manager.addItem(item);
    try {
      Collection<Item> snapshot = manager.getAllItems();
      assertTrue(snapshot.contains(item));
      assertThrows(UnsupportedOperationException.class, snapshot::clear);
    } finally {
      manager.removeItem(item.getId());
    }
  }
}
