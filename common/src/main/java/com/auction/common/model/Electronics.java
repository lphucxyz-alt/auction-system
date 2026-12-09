package com.auction.common.model;

/** Electronic auction item with warranty period in months. */
public class Electronics extends Item {
  private static final long serialVersionUID = 1L;
  private int warrantyMonths;

  /** Creates an electronic item with validated warranty months. */
  public Electronics(String name, String description, long startingPrice, int warrantyMonths) {
    super(name, description, startingPrice);
    if (warrantyMonths < 0) {
      throw new IllegalArgumentException("Warranty months cannot be negative");
    }
    this.warrantyMonths = warrantyMonths;
  }

  public int getWarrantyMonths() {
    return warrantyMonths;
  }

  /** Updates warranty months; must be non-negative. */
  public void setWarrantyMonths(int warrantyMonths) {
    if (warrantyMonths < 0) {
      throw new IllegalArgumentException("Warranty months cannot be negative");
    }
    this.warrantyMonths = warrantyMonths;
  }

  @Override
  public String getCategory() {
    return "ELECTRONICS";
  }

  @Override
  public String formatInfo() {
    return super.formatInfo() + " | bảo hành " + warrantyMonths + " tháng";
  }

  @Override
  public void printInfo() {
    System.out.println("Type: Electronics");
    System.out.println("ID: " + getId());
    System.out.println("Name: " + getName());
    System.out.println("Description: " + getDescription());
    System.out.println("Starting price: " + getStartingPrice());
    System.out.println("Warranty: " + warrantyMonths + " months");
  }
}
