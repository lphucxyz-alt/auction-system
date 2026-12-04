package com.auction.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.model.Auction;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.Role;
import com.auction.common.model.User;
import com.auction.server.dao.FileStore;
import com.auction.server.protocol.ErrorCode;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Unit and persistence tests for Role B's Week 9-10 {@link AuctionApplication} facade. */
class AuctionApplicationTest {
  @TempDir Path tempDir;

  @Test
  void registerLoginBootstrapAndUserViewHideSecrets() throws Exception {
    try (FileStore store = new FileStore(tempDir)) {
      AuctionApplication app = new AuctionApplication(store);
      app.bootstrap("root_admin", "AdminPass123!");
      app.bootstrap("second_admin", "AdminPass123!");

      User admin = app.login("root_admin", "AdminPass123!");
      assertEquals(Role.ADMIN, admin.getRole());

      JsonObject regBidder = new JsonObject();
      regBidder.addProperty("username", "alice_01");
      regBidder.addProperty("password", "Secret123!");
      regBidder.addProperty("role", "BIDDER");
      User bidder = app.register(regBidder);
      assertEquals(Role.BIDDER, bidder.getRole());

      JsonObject view = AuctionApplication.userView(bidder);
      assertEquals("alice_01", view.get("username").getAsString());
      assertFalse(view.has("passwordHash"));

      JsonObject forbidAdmin = new JsonObject();
      forbidAdmin.addProperty("username", "hacker");
      forbidAdmin.addProperty("password", "Secret123!");
      forbidAdmin.addProperty("role", "ADMIN");
      ApiException forbidden =
          assertThrows(ApiException.class, () -> app.register(forbidAdmin));
      assertEquals("FORBIDDEN", forbidden.getCode());

      JsonObject usersRes = app.execute(admin, "LIST_USERS", new JsonObject());
      assertEquals(2, usersRes.getAsJsonArray("users").size());
      assertThrows(
          ApiException.class, () -> app.execute(bidder, "LIST_USERS", new JsonObject()));
    }
  }

  @Test
  void fullAuctionLifecycleObserverTickAndRestartPersistence() throws Exception {
    List<String> events = new CopyOnWriteArrayList<>();
    String auctionId;

    try (FileStore store = new FileStore(tempDir)) {
      AuctionApplication app = new AuctionApplication(store);
      app.seedDemo();
      app.addObserver((type, auction) -> events.add(type + ":" + auction.getId()));

      User seller = app.login("seller", "DemoSeller123!");
      final User bidder1 = app.login("bidder1", "DemoBidder123!");
      final User bidder2 = app.login("bidder2", "DemoBidder123!");

      JsonObject createPayload = new JsonObject();
      createPayload.addProperty("name", "MacBook Pro M3");
      createPayload.addProperty("description", "Like new");
      createPayload.addProperty("category", "ELECTRONICS");
      createPayload.addProperty("extra1", "Apple");
      createPayload.addProperty("extra2", 12);
      createPayload.addProperty("startingPrice", 20_000_000L);
      createPayload.addProperty("startDelaySeconds", 300L);
      createPayload.addProperty("durationSeconds", 1L);
      createPayload.addProperty("antiSniping", false);

      JsonObject created = app.execute(seller, "CREATE_AUCTION", createPayload);
      JsonObject snap = created.getAsJsonObject("auction");
      auctionId = snap.get("id").getAsString();
      assertEquals("OPEN", snap.get("status").getAsString());
      assertEquals("ELECTRONICS", snap.get("category").getAsString());

      JsonObject updatePayload = new JsonObject();
      updatePayload.addProperty("auctionId", auctionId);
      updatePayload.addProperty("version", snap.get("version").getAsLong());
      updatePayload.addProperty("name", "MacBook Pro M3 Pro");
      updatePayload.addProperty("description", "Updated description");
      updatePayload.addProperty("category", "ELECTRONICS");
      updatePayload.addProperty("extra2", 24);
      updatePayload.addProperty("startingPrice", 21_000_000L);
      JsonObject updated = app.execute(seller, "UPDATE_AUCTION", updatePayload);
      assertEquals(
          "MacBook Pro M3 Pro", updated.getAsJsonObject("auction").get("name").getAsString());

      JsonObject idPayload = new JsonObject();
      idPayload.addProperty("auctionId", auctionId);
      app.execute(seller, "START_AUCTION", idPayload);

      JsonObject bid1 = new JsonObject();
      bid1.addProperty("auctionId", auctionId);
      bid1.addProperty("amount", 22_000_000L);
      JsonObject bidRes = app.execute(bidder1, "PLACE_BID", bid1);
      assertEquals(22_000_000L, bidRes.getAsJsonObject("auction").get("currentPrice").getAsLong());
      assertTrue(events.contains("NEW_BID:" + auctionId));

      JsonObject lowBid = new JsonObject();
      lowBid.addProperty("auctionId", auctionId);
      lowBid.addProperty("amount", 21_500_000L);
      ApiException invalidBid =
          assertThrows(ApiException.class, () -> app.execute(bidder2, "PLACE_BID", lowBid));
      assertEquals(ErrorCode.INVALID_BID, invalidBid.getCode());

      JsonObject autoBid = new JsonObject();
      autoBid.addProperty("auctionId", auctionId);
      autoBid.addProperty("maxBid", 25_000_000L);
      autoBid.addProperty("increment", 500_000L);
      JsonObject autoRes = app.execute(bidder2, "AUTO_BID", autoBid);
      assertEquals(22_500_000L, autoRes.getAsJsonObject("auction").get("currentPrice").getAsLong());
      assertEquals("bidder2", autoRes.getAsJsonObject("auction").get("leader").getAsString());

      Thread.sleep(1150L);
      app.tick();
      assertTrue(events.contains("AUCTION_FINISHED:" + auctionId));

      JsonObject closedBid = new JsonObject();
      closedBid.addProperty("auctionId", auctionId);
      closedBid.addProperty("amount", 30_000_000L);
      ApiException closed =
          assertThrows(ApiException.class, () -> app.execute(bidder1, "PLACE_BID", closedBid));
      assertEquals(ErrorCode.AUCTION_CLOSED, closed.getCode());

      assertThrows(ApiException.class, () -> app.execute(bidder1, "PAY_AUCTION", idPayload));
      JsonObject paid = app.execute(bidder2, "PAY_AUCTION", idPayload);
      assertEquals("PAID", paid.getAsJsonObject("auction").get("status").getAsString());
      assertEquals("bidder2", paid.getAsJsonObject("auction").get("winner").getAsString());
    }

    try (FileStore reopened = new FileStore(tempDir)) {
      AuctionApplication restored = new AuctionApplication(reopened);
      User bidder2 = restored.login("bidder2", "DemoBidder123!");
      JsonObject idPayload = new JsonObject();
      idPayload.addProperty("auctionId", auctionId);
      JsonObject saved = restored.execute(bidder2, "GET_AUCTION", idPayload);
      assertEquals("PAID", saved.getAsJsonObject("auction").get("status").getAsString());
      assertEquals(2, saved.getAsJsonObject("auction").get("historyCount").getAsInt());

      JsonObject history = restored.execute(bidder2, "GET_HISTORY", idPayload);
      JsonArray bids = history.getAsJsonArray("history");
      assertEquals(2, bids.size());
    }
  }

  @Test
  void concurrentBidsThroughApplicationMaintainStrictOrdering() throws Exception {
    AuctionApplication app = new AuctionApplication();
    app.seedDemo();
    User seller = app.login("seller", "DemoSeller123!");
    final User bidder1 = app.login("bidder1", "DemoBidder123!");
    User bidder2 = app.login("bidder2", "DemoBidder123!");

    JsonObject createPayload = new JsonObject();
    createPayload.addProperty("name", "Tranh Lụa Cổ");
    createPayload.addProperty("description", "Hiếm");
    createPayload.addProperty("category", "ART");
    createPayload.addProperty("extra1", "Tô Ngọc Vân");
    createPayload.addProperty("startingPrice", 1_000_000L);
    createPayload.addProperty("startDelaySeconds", 0L);
    createPayload.addProperty("durationSeconds", 60L);
    String auctionId =
        app.execute(seller, "CREATE_AUCTION", createPayload)
            .getAsJsonObject("auction")
            .get("id")
            .getAsString();
    app.tick();

    int threads = 12;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch startGate = new CountDownLatch(1);
    CountDownLatch done = new CountDownLatch(threads);
    AtomicInteger accepted = new AtomicInteger();

    for (int i = 0; i < threads; i++) {
      final int idx = i;
      final User actor = (i % 2 == 0) ? bidder1 : bidder2;
      pool.submit(
          () -> {
            try {
              startGate.await(5, TimeUnit.SECONDS);
              JsonObject bid = new JsonObject();
              bid.addProperty("auctionId", auctionId);
              bid.addProperty("amount", 1_000_000L + (idx + 1) * 100_000L);
              app.execute(actor, "PLACE_BID", bid);
              accepted.incrementAndGet();
            } catch (Exception ignored) {
              // Lower concurrent bids are legitimately rejected with INVALID_BID.
            } finally {
              done.countDown();
            }
          });
    }
    startGate.countDown();
    assertTrue(done.await(10, TimeUnit.SECONDS));
    pool.shutdownNow();

    JsonObject idPayload = new JsonObject();
    idPayload.addProperty("auctionId", auctionId);
    JsonObject finalAuction =
        app.execute(bidder1, "GET_AUCTION", idPayload).getAsJsonObject("auction");
    assertTrue(accepted.get() >= 1);
    assertEquals(2_200_000L, finalAuction.get("currentPrice").getAsLong());
    assertEquals(accepted.get(), finalAuction.get("historyCount").getAsInt());

    JsonObject list = app.execute(seller, "LIST_AUCTIONS", new JsonObject());
    assertTrue(list.getAsJsonArray("auctions").size() >= 4);
    assertNotNull(list.get("total"));
  }

  @Test
  void deleteDraftAndCancelLifecycleAreEnforced() {
    AuctionApplication app = new AuctionApplication();
    app.seedDemo();
    User seller = app.login("seller", "DemoSeller123!");
    final User bidder1 = app.login("bidder1", "DemoBidder123!");

    JsonObject createPayload = new JsonObject();
    createPayload.addProperty("name", "Xe Đạp Thể Thao");
    createPayload.addProperty("description", "Mới 100%");
    createPayload.addProperty("category", "VEHICLE");
    createPayload.addProperty("extra2", 15L);
    createPayload.addProperty("startingPrice", 3_000_000L);
    createPayload.addProperty("startDelaySeconds", 300L);
    createPayload.addProperty("durationSeconds", 60L);
    String auctionId =
        app.execute(seller, "CREATE_AUCTION", createPayload)
            .getAsJsonObject("auction")
            .get("id")
            .getAsString();

    JsonObject idPayload = new JsonObject();
    idPayload.addProperty("auctionId", auctionId);
    assertThrows(ApiException.class, () -> app.execute(bidder1, "DELETE_AUCTION", idPayload));

    JsonObject deleted = app.execute(seller, "DELETE_AUCTION", idPayload);
    assertEquals(auctionId, deleted.get("deletedId").getAsString());
    assertThrows(ApiException.class, () -> app.execute(seller, "GET_AUCTION", idPayload));

    ApiException unauth =
        assertThrows(
            ApiException.class, () -> app.execute(null, "LIST_AUCTIONS", new JsonObject()));
    assertEquals(ErrorCode.NOT_LOGGED_IN, unauth.getCode());
    assertEquals(AuctionStatus.OPEN, AuctionStatus.valueOf("OPEN"));
  }
}
