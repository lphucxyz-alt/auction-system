package com.auction.common.model;

import com.auction.common.util.Money;

public abstract class Item extends Entity {
    private static final long serialVersionUID = 1L;
    private String name;
    private String description;
    private long startingPrice;

    protected Item(String name, String description, long startingPrice) {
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

    public long getStartingPrice() {
        return startingPrice;
    }

    public abstract void printInfo();
}
