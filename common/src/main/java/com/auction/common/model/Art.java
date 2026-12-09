package com.auction.common.model;

/** Artwork auction item attributed to an artist. */
public class Art extends Item {
  private static final long serialVersionUID = 1L;
  private String artist;

  /** Creates an artwork item with a non-blank artist name. */
  public Art(String name, String description, long startingPrice, String artist) {
    super(name, description, startingPrice);
    if (artist == null || artist.isBlank()) {
      throw new IllegalArgumentException("Artist cannot be empty");
    }
    this.artist = artist;
  }

  public String getArtist() {
    return artist;
  }

  /** Updates the artist name; must not be null or blank. */
  public void setArtist(String artist) {
    if (artist == null || artist.isBlank()) {
      throw new IllegalArgumentException("Artist cannot be empty");
    }
    this.artist = artist;
  }

  @Override
  public String getCategory() {
    return "ART";
  }

  @Override
  public String formatInfo() {
    return super.formatInfo() + " | họa sĩ " + artist;
  }

  @Override
  public void printInfo() {
    System.out.println("Type: Art");
    System.out.println("ID: " + getId());
    System.out.println("Name: " + getName());
    System.out.println("Description: " + getDescription());
    System.out.println("Starting price: " + getStartingPrice());
    System.out.println("Artist: " + artist);
  }
}
