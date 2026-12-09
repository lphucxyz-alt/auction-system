package com.auction.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

      JsonObject bid2 = new JsonObject();
      bid2.addProperty("auctionId", auctionId);
      bid2.addProperty("amount", 22_500_000L);
      JsonObject bid2Res = app.execute(bidder2, "PLACE_BID", bid2);
      assertEquals(22_500_000L, bid2Res.getAsJsonObject("auction").get("currentPrice").getAsLong());
      assertEquals("bidder2", bid2Res.getAsJsonObject("auction").get("leader").getAsString());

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

  @Test
  void validatesRegistrationConflictsPermissionsAndInvalidCommands() {
    AuctionApplication app = new AuctionApplication();
    app.seedDemo();

    ApiException shortUser =
        assertThrows(
            ApiException.class, () -> app.register(registerPayload("a", "Secret123!", "BIDDER")));
    assertEquals(ErrorCode.BAD_REQUEST, shortUser.getCode());

    ApiException shortPass =
        assertThrows(
            ApiException.class,
            () -> app.register(registerPayload("valid_user", "123", "BIDDER")));
    assertEquals(ErrorCode.BAD_REQUEST, shortPass.getCode());

    ApiException duplicateUser =
        assertThrows(
            ApiException.class,
            () -> app.register(registerPayload("bidder1", "Secret123!", "BIDDER")));
    assertEquals(ErrorCode.CONFLICT, duplicateUser.getCode());

    app.register(registerPayload("seller2", "Secret123!", "SELLER"));
    User seller = app.login("seller", "DemoSeller123!");
    final User seller2 = app.login("seller2", "Secret123!");
    final User bidder1 = app.login("bidder1", "DemoBidder123!");

    JsonObject draft =
        app.execute(
                seller,
                "CREATE_AUCTION",
                auctionPayload("Draft Item", "ELECTRONICS", 500_000L, 300L, 60L))
            .getAsJsonObject("auction");
    String auctionId = draft.get("id").getAsString();
    long version = draft.get("version").getAsLong();

    JsonObject staleUpdate = auctionPayload("Draft Item", "ELECTRONICS", 600_000L, 300L, 60L);
    staleUpdate.addProperty("auctionId", auctionId);
    staleUpdate.addProperty("version", version + 99L);
    ApiException staleConflict =
        assertThrows(
            ApiException.class, () -> app.execute(seller, "UPDATE_AUCTION", staleUpdate));
    assertEquals(ErrorCode.CONFLICT, staleConflict.getCode());

    JsonObject idPayload = idPayload(auctionId);
    ApiException cancelForbidden =
        assertThrows(
            ApiException.class, () -> app.execute(seller2, "CANCEL_AUCTION", idPayload));
    assertEquals(ErrorCode.FORBIDDEN, cancelForbidden.getCode());

    ApiException deleteForbidden =
        assertThrows(
            ApiException.class, () -> app.execute(seller2, "DELETE_AUCTION", idPayload));
    assertEquals(ErrorCode.FORBIDDEN, deleteForbidden.getCode());

    ApiException bidderCreate =
        assertThrows(
            ApiException.class,
            () ->
                app.execute(
                    bidder1,
                    "CREATE_AUCTION",
                    auctionPayload("Forbidden", "ART", 500_000L, 300L, 60L)));
    assertEquals(ErrorCode.FORBIDDEN, bidderCreate.getCode());

    ApiException badCategory =
        assertThrows(
            ApiException.class,
            () ->
                app.execute(
                    seller,
                    "CREATE_AUCTION",
                    auctionPayload("Unknown Cat", "UNKNOWN", 500_000L, 300L, 60L)));
    assertEquals(ErrorCode.BAD_REQUEST, badCategory.getCode());

    ApiException unknownCommand =
        assertThrows(
            ApiException.class, () -> app.execute(seller, "UNKNOWN_COMMAND", idPayload));
    assertEquals(ErrorCode.BAD_REQUEST, unknownCommand.getCode());

    app.execute(seller, "START_AUCTION", idPayload);

    ApiException deleteRunning =
        assertThrows(
            ApiException.class, () -> app.execute(seller, "DELETE_AUCTION", idPayload));
    assertEquals(ErrorCode.CONFLICT, deleteRunning.getCode());

    ApiException restartRunning =
        assertThrows(
            ApiException.class, () -> app.execute(seller, "START_AUCTION", idPayload));
    assertEquals(ErrorCode.CONFLICT, restartRunning.getCode());

    JsonObject bidPayload = idPayload(auctionId);
    bidPayload.addProperty("amount", 600_000L);
    app.execute(bidder1, "PLACE_BID", bidPayload);

    ApiException payRunning =
        assertThrows(
            ApiException.class, () -> app.execute(bidder1, "PAY_AUCTION", idPayload));
    assertEquals(ErrorCode.CONFLICT, payRunning.getCode());
  }

  @Test
  void getHistoryPreservesStrictlyIncreasingAmountsAndPagination() {
    AuctionApplication app = new AuctionApplication();
    app.seedDemo();
    User seller = app.login("seller", "DemoSeller123!");
    User bidder1 = app.login("bidder1", "DemoBidder123!");
    User bidder2 = app.login("bidder2", "DemoBidder123!");

    String auctionId =
        app.execute(
                seller,
                "CREATE_AUCTION",
                auctionPayload("Chart Lot", "ART", 1_000_000L, 300L, 60L))
            .getAsJsonObject("auction")
            .get("id")
            .getAsString();
    app.execute(seller, "START_AUCTION", idPayload(auctionId));

    long[] amounts = {1_100_000L, 1_200_000L, 1_300_000L, 1_400_000L};
    User[] actors = {bidder1, bidder2, bidder1, bidder2};
    for (int i = 0; i < amounts.length; i++) {
      JsonObject bid = idPayload(auctionId);
      bid.addProperty("amount", amounts[i]);
      app.execute(actors[i], "PLACE_BID", bid);
    }

    JsonObject page1Req = idPayload(auctionId);
    page1Req.addProperty("offset", 0);
    JsonObject page1 = app.execute(bidder1, "GET_HISTORY", page1Req);
    assertEquals(4, page1.get("total").getAsInt());
    assertEquals(-1, page1.get("nextOffset").getAsInt());

    JsonArray history = page1.getAsJsonArray("history");
    assertEquals(4, history.size());
    long previous = 0L;
    for (int i = 0; i < history.size(); i++) {
      JsonObject item = history.get(i).getAsJsonObject();
      long amount = item.get("amount").getAsLong();
      assertEquals(amounts[i], amount);
      assertTrue(amount > previous);
      assertFalse(item.get("time").getAsString().isBlank());
      assertFalse(item.get("bidder").getAsString().isBlank());
      previous = amount;
    }

    JsonObject page2Req = idPayload(auctionId);
    page2Req.addProperty("offset", 2);
    JsonObject page2 = app.execute(bidder1, "GET_HISTORY", page2Req);
    assertEquals(4, page2.get("total").getAsInt());
    assertEquals(-1, page2.get("nextOffset").getAsInt());
    JsonArray slice = page2.getAsJsonArray("history");
    assertEquals(2, slice.size());
    assertEquals(1_300_000L, slice.get(0).getAsJsonObject().get("amount").getAsLong());
    assertEquals(1_400_000L, slice.get(1).getAsJsonObject().get("amount").getAsLong());
  }

  private static JsonObject registerPayload(String username, String password, String role) {
    JsonObject payload = new JsonObject();
    payload.addProperty("username", username);
    payload.addProperty("password", password);
    payload.addProperty("role", role);
    return payload;
  }

  private static JsonObject auctionPayload(
      String name, String category, long startingPrice, long delaySeconds, long durationSeconds) {
    JsonObject payload = new JsonObject();
    payload.addProperty("name", name);
    payload.addProperty("description", "Mô tả " + name);
    payload.addProperty("category", category);
    payload.addProperty("extra1", "Demo");
    payload.addProperty("extra2", 12);
    payload.addProperty("startingPrice", startingPrice);
    payload.addProperty("startDelaySeconds", delaySeconds);
    payload.addProperty("durationSeconds", durationSeconds);
    return payload;
  }

  private static JsonObject idPayload(String auctionId) {
    JsonObject payload = new JsonObject();
    payload.addProperty("auctionId", auctionId);
    return payload;
  }
}

