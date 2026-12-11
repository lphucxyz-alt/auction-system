package com.auction.common.model;

/** Lifecycle states of an auction and their valid transitions. */
public enum AuctionStatus {
  OPEN,
  RUNNING,
  FINISHED,
  PAID,
  CANCELED;

  /** Returns whether transitioning from this status to {@code next} is allowed. */
  public boolean canTransitionTo(AuctionStatus next) {
    if (next == null) {
      return false;
    }

    return switch (this) {
      case OPEN -> next == RUNNING || next == CANCELED;
      case RUNNING -> next == FINISHED || next == CANCELED;
      case FINISHED -> next == PAID || next == CANCELED;
      case PAID, CANCELED -> false;
    };
  }
}
