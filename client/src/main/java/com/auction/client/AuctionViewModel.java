package com.auction.client;

import com.auction.common.model.AuctionStatus;
import com.google.gson.JsonObject;
import java.text.NumberFormat;
import java.util.Locale;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class AuctionViewModel {
    private static final NumberFormat VND_FORMAT =
            NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));

    private String id;
    private long version;
    private final StringProperty itemName = new SimpleStringProperty("");
    private String description;
    private String category;
    private String sellerId;
    private String sellerName;
    private long startingPrice;
    private long currentPrice;
    private final DoubleProperty currentHighestPrice = new SimpleDoubleProperty(0.0);
    private final ObjectProperty<AuctionStatus> status =
            new SimpleObjectProperty<>(AuctionStatus.OPEN);
    private String leaderId;
    private String leaderName;
    private String winnerId;
    private String winnerName;
    private String startTime;
    private String endTime;
    private JsonObject rawJson;

    /** Creates a lightweight view model for standalone UI tests. */
    public AuctionViewModel(String itemName, double currentHighestPrice, AuctionStatus status) {
        this.id = "";
        this.itemName.set(itemName != null ? itemName : "");
        this.description = "";
        this.category = "ELECTRONICS";
        this.sellerId = "";
        this.sellerName = "";
        this.startingPrice = (long) currentHighestPrice;
        this.currentPrice = (long) currentHighestPrice;
        this.currentHighestPrice.set(currentHighestPrice);
        this.status.set(status);
        this.leaderId = "";
        this.leaderName = "";
        this.winnerId = "";
        this.winnerName = "";
        this.startTime = "";
        this.endTime = "";
        this.rawJson = new JsonObject();
    }

    /** Creates a view model from a server JSON auction snapshot. */
    public static AuctionViewModel fromJson(JsonObject json) {
        AuctionStatus parsedStatus = AuctionStatus.OPEN;
        if (json.has("status")) {
            try {
                parsedStatus = AuctionStatus.valueOf(json.get("status").getAsString());
            } catch (IllegalArgumentException ignored) {
                parsedStatus = AuctionStatus.OPEN;
            }
        }
        long current = json.has("currentPrice") ? json.get("currentPrice").getAsLong() : 0L;
        AuctionViewModel vm =
                new AuctionViewModel(
                        text(json, "name"), (double) current, parsedStatus);
        vm.applyJson(json);
        return vm;
    }

    /** Updates fields from a newer server JSON snapshot. */
    public void applyJson(JsonObject json) {
        this.rawJson = json;
        this.id = text(json, "id");
        this.version = json.has("version") ? json.get("version").getAsLong() : 0L;
        this.itemName.set(text(json, "name"));
        this.description = text(json, "description");
        this.category = text(json, "category");
        this.sellerId = text(json, "sellerId");
        this.sellerName = text(json, "seller");
        this.startingPrice =
                json.has("startingPrice") ? json.get("startingPrice").getAsLong() : currentPrice;
        this.currentPrice =
                json.has("currentPrice") ? json.get("currentPrice").getAsLong() : currentPrice;
        this.currentHighestPrice.set((double) this.currentPrice);
        if (json.has("status")) {
            try {
                this.status.set(AuctionStatus.valueOf(json.get("status").getAsString()));
            } catch (IllegalArgumentException ignored) {
                // Keep previous status.
            }
        }
        this.leaderId = text(json, "leaderId");
        this.leaderName = text(json, "leader");
        this.winnerId = text(json, "winnerId");
        this.winnerName = text(json, "winner");
        this.startTime = text(json, "startTime");
        this.endTime = text(json, "endTime");
    }

    private static String text(JsonObject json, String key) {
        return json != null && json.has(key) && !json.get(key).isJsonNull()
                ? json.get(key).getAsString()
                : "";
    }

    public static String formatVnd(long amount) {
        synchronized (VND_FORMAT) {
            return VND_FORMAT.format(amount) + " VNĐ";
        }
    }

    public String getId() {
        return id;
    }

    public long getVersion() {
        return version;
    }

    public String getItemName() {
        return itemName.get();
    }

    public StringProperty itemNameProperty() {
        return itemName;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public String getSellerId() {
        return sellerId;
    }

    public String getSellerName() {
        return sellerName;
    }

    public long getStartingPriceVnd() {
        return startingPrice;
    }

    public long getCurrentPriceVnd() {
        return currentPrice;
    }

    public double getCurrentHighestPrice() {
        return currentHighestPrice.get();
    }

    public DoubleProperty currentHighestPriceProperty() {
        return currentHighestPrice;
    }

    public void setCurrentHighestPrice(double price) {
        this.currentPrice = (long) price;
        this.currentHighestPrice.set(price);
    }

    public String getFormattedPrice() {
        return formatVnd(currentPrice);
    }

    public AuctionStatus getStatus() {
        return status.get();
    }

    public ObjectProperty<AuctionStatus> statusProperty() {
        return status;
    }

    public void setStatus(AuctionStatus status) {
        this.status.set(status);
    }

    public String getLeaderId() {
        return leaderId;
    }

    public String getLeaderName() {
        return leaderName;
    }

    public String getWinnerId() {
        return winnerId;
    }

    public String getWinnerName() {
        return winnerName;
    }

    public String getStartTime() {
        return startTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public JsonObject getRawJson() {
        return rawJson;
    }
}

