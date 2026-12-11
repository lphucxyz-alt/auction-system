package com.auction.common.model;

/** Singleton holding global application configuration. */
public class AppConfig {
  private static final AppConfig INSTANCE = new AppConfig();

  private AppConfig() {}

  public static AppConfig getInstance() {
    return INSTANCE;
  }

  public String getApplicationName() {
    return "Online Auction";
  }
}
