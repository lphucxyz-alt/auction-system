package com.auction.common.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class AuctionManager {

    private static final AuctionManager INSTANCE =
            new AuctionManager();

    private final Map<String, Item> items = new LinkedHashMap<>();

    private AuctionManager() {
    }

    public static AuctionManager getInstance() {
        return INSTANCE;
    }

    public void addItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException(
                    "Item cannot be null");
        }

        if (items.containsKey(item.getId())) {
            throw new IllegalArgumentException(
                    "Item already exists: " + item.getId());
        }

        items.put(item.getId(), item);
    }

    public Item findItem(String id) {
        return items.get(id);
    }

    public boolean removeItem(String id) {
        return items.remove(id) != null;
    }

    public Collection<Item> getAllItems() {
        return Collections.unmodifiableCollection(
                items.values());
    }
}