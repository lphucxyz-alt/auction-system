package com.auction.common.model;

import java.io.Serializable;
import java.util.UUID;

/** Base serializable domain entity identified by a generated UUID. */
public abstract class Entity implements Serializable {
  private static final long serialVersionUID = 1L;

  private final String id;

  protected Entity() {
    this.id = UUID.randomUUID().toString();
  }

  public String getId() {
    return id;
  }
}
