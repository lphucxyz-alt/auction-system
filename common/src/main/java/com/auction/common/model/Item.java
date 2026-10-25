package com.auction.common.model;

public abstract class Item {
    private String id;
    private String name;
    private double startingPrice;

    public Item(String id, String name, double startingPrice) {
        this.id = id;
        this.name = name;
        this.startingPrice = startingPrice;
    }
    // (Getter tự viết thêm nếu cần)
    public String getId() { return id; }
    public String getName() { return name; }
}