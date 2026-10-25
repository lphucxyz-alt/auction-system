
package com.auction.common.model;

import java.util.Locale;

public class ItemFactory {

    public static Item createItem(
            String type,
            String name,
            String description,
            double startingPrice) {

        return createItem(
                type, name, description, startingPrice,
                "Unknown", 0L, 0);
    }

    public static Item createItem(
            String type,
            String name,
            String description,
            double startingPrice,
            String artist,
            long mileage,
            int warrantyMonths) {

        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException(
                    "Item type cannot be empty");
        }

        switch (type.trim().toLowerCase(Locale.ROOT)) {
            case "art":
                return new Art(
                        name, description, startingPrice, artist);

            case "vehicle":
                return new Vehicle(
                        name, description, startingPrice, mileage);

            case "electronics":
                return new Electronics(
                        name, description,
                        startingPrice, warrantyMonths);

            default:
                throw new IllegalArgumentException(
                        "Unknown item type: " + type);
        }
    }
}
