
package com.auction.common.model;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionManager {

    // Singleton Pattern
    private static final AuctionManager INSTANCE = new AuctionManager();

    private final Map<String, Item> items = new ConcurrentHashMap<>();
    private final Map<String, Auction> auctions = new ConcurrentHashMap<>();

    private AuctionManager() {
    }

    public static AuctionManager getInstance() {
        return INSTANCE;
    }

    // Quản lý Item
    public void addItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException("Item cannot be null");
        }

        if (items.putIfAbsent(item.getId(), item) != null) {
            throw new IllegalArgumentException(
                    "Item already exists: " + item.getId());
        }
    }

    public Item findItem(String id) {
        return id == null ? null : items.get(id);
    }

    public boolean removeItem(String id) {
        return id != null && items.remove(id) != null;
    }

    public Collection<Item> getAllItems() {
        return Collections.unmodifiableCollection(items.values());
    }

    // Tạo phiên đấu giá
    public Auction createAuction(
            Item item,
            LocalDateTime startTime,
            LocalDateTime endTime) {

        if (item == null) {
            throw new IllegalArgumentException("Item cannot be null");
        }

        Auction auction = new Auction(item, startTime, endTime);

        items.putIfAbsent(item.getId(), item);
        auctions.put(auction.getId(), auction);

        return auction;
    }

    public Auction findAuction(String id) {
        return id == null ? null : auctions.get(id);
    }

    public boolean removeAuction(String id) {
        return id != null && auctions.remove(id) != null;
    }

    public Collection<Auction> getAllAuctions() {
        return Collections.unmodifiableCollection(auctions.values());
    }
}
