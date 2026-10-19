
package com.auction.common.model;

import java.util.Locale;

public class ItemFactory {

    public static Item createItem(
            String type,
            String name,
            String description,
            double startingPrice) {

        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException(
                    "Item type cannot be empty");
        }

        switch (type.trim().toLowerCase(Locale.ROOT)) {
            case "electronics":
                return new Electronics(
                        name, description, startingPrice);

            case "art":
                return new Art(
                        name, description, startingPrice);

            case "vehicle":
                return new Vehicle(
                        name, description, startingPrice);

            default:
                throw new IllegalArgumentException(
                        "Unknown item type: " + type);
        }
    }
}
