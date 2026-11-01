package com.auction.server.dao;
import com.auction.common.model.Auction;
import java.util.List;

public interface AuctionDao {
    void save(Auction auction);
    List<Auction> findAll();
}