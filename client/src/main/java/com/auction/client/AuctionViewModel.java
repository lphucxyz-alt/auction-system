package com.auction.client;

import com.auction.common.model.AuctionStatus;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class AuctionViewModel {
    private final StringProperty itemName;
    private final DoubleProperty currentHighestPrice;
    private final SimpleObjectProperty<AuctionStatus> status;

    public AuctionViewModel(String itemName, double currentHighestPrice, AuctionStatus status) {
        this.itemName = new SimpleStringProperty(itemName);
        this.currentHighestPrice = new SimpleDoubleProperty(currentHighestPrice);
        this.status = new SimpleObjectProperty<>(status);
    }

    public String getItemName() { return itemName.get(); }
    public StringProperty itemNameProperty() { return itemName; }

    public double getCurrentHighestPrice() { return currentHighestPrice.get(); }
    public void setCurrentHighestPrice(double price) { this.currentHighestPrice.set(price); }
    public DoubleProperty currentHighestPriceProperty() { return currentHighestPrice; }

    public AuctionStatus getStatus() { return status.get(); }
    public SimpleObjectProperty<AuctionStatus> statusProperty() { return status; }
}
