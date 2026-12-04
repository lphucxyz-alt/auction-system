package com.auction.common.model;

import com.auction.common.util.Money;
import java.util.Locale;

/** Abstract auction item defining validated common metadata and polymorphic formatting. */
public abstract class Item extends Entity {
  private static final long serialVersionUID = 1L;

  private final String name;
  private final String description;
  private final long startingPrice;

  protected Item(String name, String description, long startingPrice) {
    super();
    if (name == null
        || name.isBlank()
        || name.length() > 120
        || description == null
        || description.length() > 4000) {
      throw new IllegalArgumentException("Tên/mô tả sản phẩm không hợp lệ");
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

  /** Returns the canonical uppercase category identifier for protocol and UI display. */
  public String getCategory() {
    return getClass().getSimpleName().toUpperCase(Locale.ROOT);
  }

  /** Returns a concise human-readable summary suitable for logs and API snapshots. */
  public String formatInfo() {
    return "[" + getCategory() + "] " + name + " - khởi điểm " + startingPrice + " VND";
  }

  /** Prints item details to standard output polymorphically. */
  public abstract void printInfo();
}
