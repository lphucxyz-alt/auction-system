package com.auction.common.model;

/** Lifecycle statuses for an auction and their permitted state transitions. */
public enum AuctionStatus {
  OPEN,
  RUNNING,
  FINISHED,
  PAID,
  CANCELED;

  /** Returns {@code true} if transitioning from this status to {@code next} is valid. */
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
