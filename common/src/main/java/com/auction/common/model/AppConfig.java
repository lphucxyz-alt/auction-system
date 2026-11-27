
package com.auction.common.model;

public class AppConfig {

    private static final AppConfig INSTANCE = new AppConfig();

    private AppConfig() {
    }

    public static AppConfig getInstance() {
        return INSTANCE;
    }

    public String getApplicationName() {
        return "Online Auction";
    }
}
