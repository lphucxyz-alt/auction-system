package com.auction.server.dao;
import com.auction.common.model.Item;
import java.util.List;

public interface ItemDao {
    void save(Item item);
    List<Item> findAll();
}