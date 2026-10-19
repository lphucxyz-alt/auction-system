
package com.auction.common.model;

public abstract class Item extends Entity {
    private String name;
    private String description;
    private double startingPrice;
    private double currentPrice;

    protected Item(String name, String description, double startingPrice) {
        super();

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Item name cannot be empty");
        }

        if (startingPrice < 0 || !Double.isFinite(startingPrice)) {
            throw new IllegalArgumentException(
                    "Starting price must be finite and non-negative");
        }

        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.currentPrice = startingPrice;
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

    public double getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(double currentPrice) {
        if (!Double.isFinite(currentPrice)
                || currentPrice < this.currentPrice) {
            throw new IllegalArgumentException(
                    "Current price cannot be lower than the current price");
        }

        this.currentPrice = currentPrice;
    }
}
