package com.auction.client;

import com.auction.common.model.Role;
import com.google.gson.JsonObject;

/** Holds the active authenticated client Socket connection and user profile. */
public final class ClientSession {
  private static volatile AuctionConnection connection;
  private static volatile JsonObject userJson;

  private ClientSession() {}

  /** Replaces the current session with a newly authenticated connection and user snapshot. */
  public static synchronized void open(AuctionConnection conn, JsonObject user) {
    close();
    connection = conn;
    userJson = user;
  }

  public static AuctionConnection connection() {
    return connection;
  }

  public static JsonObject user() {
    return userJson;
  }

  public static String userId() {
    JsonObject u = userJson;
    return u != null && u.has("id") ? u.get("id").getAsString() : "";
  }

  public static String username() {
    JsonObject u = userJson;
    return u != null && u.has("username") ? u.get("username").getAsString() : "";
  }

  /** Returns the logged-in user's role, falling back to {@link Role#BIDDER} if unrecognized. */
  public static Role role() {
    JsonObject u = userJson;
    if (u != null && u.has("role")) {
      try {
        return Role.valueOf(u.get("role").getAsString());
      } catch (IllegalArgumentException ignored) {
        // Fallback below.
      }
    }
    return Role.BIDDER;
  }

  public static boolean isConnected() {
    AuctionConnection conn = connection;
    return conn != null && !conn.isClosed();
  }

  /** Closes the active connection and clears all cached user session state. */
  public static synchronized void close() {
    AuctionConnection old = connection;
    connection = null;
    userJson = null;
    if (old != null) {
      old.close();
    }
  }
}
