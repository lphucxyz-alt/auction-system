package com.auction.common.model;

public class Auction {
    private String id;
    private String itemId;
    private String status; // Tạm để String cho dễ hiểu (OPEN, RUNNING,...)

    public Auction(String id, String itemId) {
        this.id = id;
        this.itemId = itemId;
        this.status = "OPEN";
    }
    // (Getter tự viết thêm nếu cần)
    public String getId() { return id; }
}