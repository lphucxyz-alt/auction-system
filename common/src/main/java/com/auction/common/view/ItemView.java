
package com.auction.common.view;

import com.auction.common.model.Art;
import com.auction.common.model.Electronics;
import com.auction.common.model.Item;
import com.auction.common.model.Vehicle;

import java.io.Serializable;

public class ItemView implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String name;
    private final String description;
    private final long startingPrice;
    private final String itemType;

    // Additional information for each Item subtype
    private final String artist;
    private final Integer warrantyMonths;
    private final Long mileage;

    public ItemView(
            String id,
            String name,
            String description,
            long startingPrice,
            String itemType,
            String artist,
            Integer warrantyMonths,
            Long mileage) {

        this.id = id;
        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.itemType = itemType;
        this.artist = artist;
        this.warrantyMonths = warrantyMonths;
        this.mileage = mileage;
    }

    public static ItemView from(Item item) {

        if (item == null) {
            throw new IllegalArgumentException(
                    "Item cannot be null");
        }

        String itemType = item.getClass().getSimpleName();

        String artist = null;
        Integer warrantyMonths = null;
        Long mileage = null;

        if (item instanceof Art) {
            artist = ((Art) item).getArtist();

        } else if (item instanceof Electronics) {
            warrantyMonths =
                    ((Electronics) item).getWarrantyMonths();

        } else if (item instanceof Vehicle) {
            mileage = ((Vehicle) item).getMileage();
        }

        return new ItemView(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getStartingPrice(),
                itemType,
                artist,
                warrantyMonths,
                mileage
        );
    }

    public String getId() {
        return id;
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

    public String getItemType() {
        return itemType;
    }

    public String getArtist() {
        return artist;
    }

    public Integer getWarrantyMonths() {
        return warrantyMonths;
    }

    public Long getMileage() {
        return mileage;
    }
}
