package com.auction.server.dao;
import com.auction.common.model.Item;
import java.util.*;

public class InMemoryItemDao implements ItemDao {
    private Map<String, Item> storage = new HashMap<>();

    @Override
    public void save(Item item) {
        storage.put(item.getId(), item);
    }

    @Override
    public List<Item> findAll() {
        return new ArrayList<>(storage.values());
    }
}