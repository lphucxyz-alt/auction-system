package com.auction.common.model;

import com.auction.common.util.Money;

public abstract class Item extends Entity {

    private String name;
    private String description;
    private double startingPrice;

    protected Item(String name, String description, double startingPrice) {
        super();

        if (name == null || name.isBlank() || name.length() > 120
                || description == null || description.length() > 4000) {
            throw new IllegalArgumentException(
                    "Tên/mô tả sản phẩm không hợp lệ");
        }

        Money.requireValidVnd(startingPrice);

        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public double getStartingPrice() {
        return startingPrice;
    }

    public abstract void printInfo();
}
