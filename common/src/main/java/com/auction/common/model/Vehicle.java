package com.auction.common.model;

/** Vehicle auction item with recorded mileage in kilometers. */
public class Vehicle extends Item {
  private static final long serialVersionUID = 1L;
  private long mileage;

  /** Creates a vehicle item with non-negative mileage. */
  public Vehicle(String name, String description, long startingPrice, long mileage) {
    super(name, description, startingPrice);
    if (mileage < 0) {
      throw new IllegalArgumentException("Mileage cannot be negative");
    }
    this.mileage = mileage;
  }

  public long getMileage() {
    return mileage;
  }

  /** Updates vehicle mileage; must be non-negative. */
  public void setMileage(long mileage) {
    if (mileage < 0) {
      throw new IllegalArgumentException("Mileage cannot be negative");
    }
    this.mileage = mileage;
  }

  @Override
  public String getCategory() {
    return "VEHICLE";
  }

  @Override
  public String formatInfo() {
    return super.formatInfo() + " | đã đi " + mileage + " km";
  }

  @Override
  public void printInfo() {
    System.out.println("Type: Vehicle");
    System.out.println("ID: " + getId());
    System.out.println("Name: " + getName());
    System.out.println("Description: " + getDescription());
    System.out.println("Starting price: " + getStartingPrice());
    System.out.println("Mileage: " + mileage + " km");
  }
}
