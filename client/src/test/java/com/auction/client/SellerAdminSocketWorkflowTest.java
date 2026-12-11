package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.client.protocol.JsonLines;
import com.auction.client.protocol.Message;
import com.auction.client.protocol.MessageType;
import com.auction.common.model.AuctionStatus;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Headless JavaFX + real loopback TCP Socket tests for Seller CRUD and Admin management workflows.
 */
class SellerAdminSocketWorkflowTest {
  private static final int WAIT_SECONDS = 10;

  @BeforeAll
  static void initToolkit() throws Exception {
    CountDownLatch ready = new CountDownLatch(1);
    try {
      Platform.startup(
          () -> {
            Platform.setImplicitExit(false);
            ready.countDown();
          });
    } catch (IllegalStateException alreadyStarted) {
      Platform.setImplicitExit(false);
      ready.countDown();
    }
    assertTrue(ready.await(WAIT_SECONDS, TimeUnit.SECONDS));
  }

  @AfterEach
  void resetHooks() {
    ClientSession.close();
    SellerController.setConfirmer(null);
    AdminController.setConfirmer(null);
  }

  private static <T> T fx(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    Platform.runLater(future);
    return future.get(WAIT_SECONDS, TimeUnit.SECONDS);
  }

  private static void awaitFx(Callable<Boolean> condition) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
    while (System.nanoTime() < deadline) {
      if (Boolean.TRUE.equals(fx(condition))) {
        return;
      }
      Thread.sleep(25);
    }
    assertTrue(Boolean.TRUE.equals(fx(condition)), "Timed out waiting for UI/Socket update");
  }

  @Test
  void sellerCreatesEditsStartsReceivesBidCancelsAndDeletesOverRealSocket() throws Exception {
    SellerController.setConfirmer((owner, msg) -> true);

    try (LoopbackAuctionStub server = new LoopbackAuctionStub()) {
      server.addAuction(
          auctionJson(
              "auc-other",
              "seller-other",
              "other_seller",
              "Phiên người khác",
              "ELECTRONICS",
              2_000_000L,
              2_000_000L,
              "OPEN",
              1L,
              "",
              0));
      server.addAuction(
          auctionJson(
              "auc-mine-1",
              "seller-1",
              "seller",
              "Laptop Dell XPS",
              "ELECTRONICS",
              15_000_000L,
              15_000_000L,
              "OPEN",
              1L,
              "",
              0));

      AuctionConnection conn = new AuctionConnection("127.0.0.1", server.getPort());
      ClientSession.open(conn, userJson("seller-1", "seller", "SELLER"));

      Stage stage =
          fx(
              () -> {
                FXMLLoader loader = new FXMLLoader(App.class.getResource("seller.fxml"));
                Parent root = loader.load();
                Stage window = new Stage();
                window.setScene(new Scene(root, 960, 620));
                window.show();
                return window;
              });

      try {
        // 1. Initial LIST_AUCTIONS filters to current seller only.
        awaitFx(() -> table(stage, "#sellerTable").getItems().size() == 1);
        fx(
            () -> {
              AuctionViewModel first = table(stage, "#sellerTable").getItems().get(0);
              assertEquals("auc-mine-1", first.getId());
              assertEquals("seller [SELLER]", label(stage, "#lblUserBadge").getText());
              return null;
            });

        // 2. Client-side validation rejects decimal price without sending a request.
        int countBeforeInvalid = server.recordedMessages().size();
        fx(
            () -> {
              textField(stage, "#txtItemName").setText("Tranh Sơn Mài");
              textField(stage, "#txtStartingPrice").setText("1500000.5");
              button(stage, "#btnCreate").fire();
              return null;
            });
        fx(
            () -> {
              assertTrue(label(stage, "#lblStatus").getText().contains("số nguyên"));
              assertEquals(countBeforeInvalid, server.recordedMessages().size());
              return null;
            });

        // 3. Create new ART auction over Socket and verify exact payload fields.
        fx(
            () -> {
              textField(stage, "#txtItemName").setText("Tranh Sơn Mài Cổ");
              textArea(stage, "#txtDescription").setText("Tranh thủ công chất lượng cao");
              comboBox(stage, "#cbItemType").setValue("ART");
              textField(stage, "#txtStartingPrice").setText("3500000");
              textField(stage, "#txtExtra1").setText("Họa sĩ Nguyễn");
              textField(stage, "#txtExtra2").setText("2025");
              textField(stage, "#txtDelay").setText("600");
              textField(stage, "#txtDuration").setText("240");
              button(stage, "#btnCreate").fire();
              return null;
            });
        awaitFx(() -> table(stage, "#sellerTable").getItems().size() == 2);

        Message createMsg = server.lastMessageOfType(MessageType.CREATE_AUCTION);
        assertNotNull(createMsg);
        assertEquals("Tranh Sơn Mài Cổ", createMsg.getPayload().get("name").getAsString());
        assertEquals("ART", createMsg.getPayload().get("category").getAsString());
        assertEquals(3_500_000L, createMsg.getPayload().get("startingPrice").getAsLong());
        assertEquals("Họa sĩ Nguyễn", createMsg.getPayload().get("extra1").getAsString());
        assertEquals(2025L, createMsg.getPayload().get("extra2").getAsLong());
        assertEquals(600L, createMsg.getPayload().get("startDelaySeconds").getAsLong());
        assertEquals(240L, createMsg.getPayload().get("durationSeconds").getAsLong());

        // 4. Select created OPEN lot and edit name/description ONLY -> schedule fields omitted!
        fx(
            () -> {
              TableView<AuctionViewModel> tbl = table(stage, "#sellerTable");
              AuctionViewModel created =
                  tbl.getItems().stream()
                      .filter(a -> "Tranh Sơn Mài Cổ".equals(a.getItemName()))
                      .findFirst()
                      .orElseThrow();
              tbl.getSelectionModel().select(created);
              textField(stage, "#txtItemName").setText("Tranh Sơn Mài Đã Sửa");
              textArea(stage, "#txtDescription").setText("Cập nhật mô tả chi tiết");
              button(stage, "#btnUpdate").fire();
              return null;
            });
        awaitFx(
            () ->
                table(stage, "#sellerTable").getItems().stream()
                    .anyMatch(a -> "Tranh Sơn Mài Đã Sửa".equals(a.getItemName())));

        Message updateKeepSchedule = server.lastMessageOfType(MessageType.UPDATE_AUCTION);
        assertNotNull(updateKeepSchedule);
        assertTrue(updateKeepSchedule.getPayload().has("version"));
        assertFalse(
            updateKeepSchedule.getPayload().has("startDelaySeconds"),
            "Sửa mô tả/tên không đổi lịch thì không được gửi startDelaySeconds");
        assertFalse(
            updateKeepSchedule.getPayload().has("durationSeconds"),
            "Sửa mô tả/tên không đổi lịch thì không được gửi durationSeconds");

        // 5. Modify delay explicitly -> startDelaySeconds IS sent in UPDATE_AUCTION.
        fx(
            () -> {
              textField(stage, "#txtDelay").setText("900");
              button(stage, "#btnUpdate").fire();
              return null;
            });
        awaitFx(
            () ->
                server.countMessagesOfType(MessageType.UPDATE_AUCTION) == 2
                    && !button(stage, "#btnStart").isDisabled());
        Message updateNewDelay = server.lastMessageOfType(MessageType.UPDATE_AUCTION);
        assertEquals(900L, updateNewDelay.getPayload().get("startDelaySeconds").getAsLong());

        // 6. Start auction -> status becomes RUNNING, edit/start buttons disabled.
        fx(
            () -> {
              button(stage, "#btnStart").fire();
              return null;
            });
        awaitFx(
            () ->
                table(stage, "#sellerTable").getItems().stream()
                    .anyMatch(
                        a ->
                            "Tranh Sơn Mài Đã Sửa".equals(a.getItemName())
                                && a.getStatus() == AuctionStatus.RUNNING));
        fx(
            () -> {
              assertTrue(button(stage, "#btnUpdate").isDisabled());
              assertTrue(button(stage, "#btnStart").isDisabled());
              assertFalse(button(stage, "#btnCancel").isDisabled());
              return null;
            });

        // 7. Server pushes NEW_BID -> price updates live and Seller can no longer cancel.
        String runningId =
            fx(
                () ->
                    table(stage, "#sellerTable").getItems().stream()
                        .filter(a -> "Tranh Sơn Mài Đã Sửa".equals(a.getItemName()))
                        .findFirst()
                        .orElseThrow()
                        .getId());
        JsonObject bidSnap =
            auctionJson(
                runningId,
                "seller-1",
                "seller",
                "Tranh Sơn Mài Đã Sửa",
                "ART",
                3_500_000L,
                4_200_000L,
                "RUNNING",
                10L,
                "bidder1",
                1);
        JsonObject bidPayload = new JsonObject();
        bidPayload.add("auction", bidSnap);
        server.pushEvent(MessageType.NEW_BID, bidPayload);

        awaitFx(
            () ->
                table(stage, "#sellerTable").getItems().stream()
                    .anyMatch(
                        a -> runningId.equals(a.getId()) && a.getCurrentPriceVnd() == 4_200_000L));
        fx(
            () -> {
              assertTrue(
                  button(stage, "#btnCancel").isDisabled(),
                  "Seller không được hủy phiên đã có người đặt giá");
              return null;
            });

        // 8. Select unbid OPEN lot -> test server CONFLICT error displays cleanly without crash.
        server.failNextUpdateWith("CONFLICT", "Phiên đã thay đổi ở nơi khác");
        fx(
            () -> {
              TableView<AuctionViewModel> tbl = table(stage, "#sellerTable");
              AuctionViewModel openLot =
                  tbl.getItems().stream()
                      .filter(a -> "auc-mine-1".equals(a.getId()))
                      .findFirst()
                      .orElseThrow();
              tbl.getSelectionModel().select(openLot);
              textField(stage, "#txtItemName").setText("Laptop Dell Conflict");
              button(stage, "#btnUpdate").fire();
              return null;
            });
        awaitFx(() -> label(stage, "#lblStatus").getText().contains("Phiên đã thay đổi"));

        // 9. Cancel unbid OPEN lot, then delete it -> removed from Seller table.
        fx(
            () -> {
              button(stage, "#btnCancel").fire();
              return null;
            });
        awaitFx(
            () ->
                table(stage, "#sellerTable").getItems().stream()
                    .anyMatch(
                        a ->
                            "auc-mine-1".equals(a.getId())
                                && a.getStatus() == AuctionStatus.CANCELED));

        fx(
            () -> {
              button(stage, "#btnDelete").fire();
              return null;
            });
        awaitFx(
            () ->
                table(stage, "#sellerTable").getItems().stream()
                    .noneMatch(a -> "auc-mine-1".equals(a.getId())));
      } finally {
        fx(
            () -> {
              stage.close();
              return null;
            });
      }
    }
  }

  @Test
  void adminListsUsersCancelsBidLotDeletesCanceledLotAndHandlesKickedOutAndLogout()
      throws Exception {
    AdminController.setConfirmer((owner, msg) -> true);

    try (LoopbackAuctionStub server = new LoopbackAuctionStub()) {
      server.addUser("u-1", "admin", "ADMIN");
      server.addUser("u-2", "seller", "SELLER");
      server.addUser("u-3", "bidder1", "BIDDER");

      server.addAuction(
          auctionJson(
              "auc-running-bid",
              "u-2",
              "seller",
              "Xe VinFast VF8",
              "VEHICLE",
              800_000_000L,
              850_000_000L,
              "RUNNING",
              2L,
              "bidder1",
              3));
      server.addAuction(
          auctionJson(
              "auc-canceled-empty",
              "u-2",
              "seller",
              "Đồng hồ cổ",
              "ART",
              5_000_000L,
              5_000_000L,
              "CANCELED",
              1L,
              "",
              0));

      AuctionConnection conn = new AuctionConnection("127.0.0.1", server.getPort());
      ClientSession.open(conn, userJson("u-1", "admin", "ADMIN"));

      AdminController[] controllerRef = new AdminController[1];
      Stage stage =
          fx(
              () -> {
                FXMLLoader loader = new FXMLLoader(App.class.getResource("admin.fxml"));
                Parent root = loader.load();
                controllerRef[0] = loader.getController();
                Stage window = new Stage();
                window.setScene(new Scene(root, 960, 620));
                window.show();
                return window;
              });

      try {
        // 1. Both LIST_AUCTIONS and LIST_USERS load automatically on startup.
        awaitFx(
            () ->
                controllerRef[0].getAllAuctions().size() == 2
                    && controllerRef[0].getUsers().size() == 3);

        fx(
            () -> {
              assertTrue(label(stage, "#lblAdminStatus").getText().contains("admin [ADMIN]"));
              assertEquals("Tổng số tài khoản: 3", label(stage, "#lblUserCount").getText());
              List<String> usernames =
                  controllerRef[0].getUsers().stream()
                      .map(AdminController.UserRow::username)
                      .toList();
              assertEquals(List.of("admin", "seller", "bidder1"), usernames);
              return null;
            });

        // 2. Admin can cancel a RUNNING auction that already has bids, while delete is disabled.
        fx(
            () -> {
              TableView<AuctionViewModel> tbl = table(stage, "#adminTable");
              AuctionViewModel running =
                  tbl.getItems().stream()
                      .filter(a -> "auc-running-bid".equals(a.getId()))
                      .findFirst()
                      .orElseThrow();
              tbl.getSelectionModel().select(running);
              assertFalse(button(stage, "#btnCancelAuction").isDisabled());
              assertTrue(button(stage, "#btnDeleteAuction").isDisabled());
              button(stage, "#btnCancelAuction").fire();
              return null;
            });
        awaitFx(
            () ->
                controllerRef[0].getAllAuctions().stream()
                    .anyMatch(
                        a ->
                            "auc-running-bid".equals(a.getId())
                                && a.getStatus() == AuctionStatus.CANCELED));

        // 3. Admin deletes the unbid CANCELED auction.
        fx(
            () -> {
              TableView<AuctionViewModel> tbl = table(stage, "#adminTable");
              AuctionViewModel canceled =
                  tbl.getItems().stream()
                      .filter(a -> "auc-canceled-empty".equals(a.getId()))
                      .findFirst()
                      .orElseThrow();
              tbl.getSelectionModel().select(canceled);
              assertFalse(button(stage, "#btnDeleteAuction").isDisabled());
              button(stage, "#btnDeleteAuction").fire();
              return null;
            });
        awaitFx(
            () ->
                controllerRef[0].getAllAuctions().stream()
                    .noneMatch(a -> "auc-canceled-empty".equals(a.getId())));

        // 4. Server pushes KICKED_OUT -> warning shown & controls disabled.
        JsonObject kickPayload = new JsonObject();
        kickPayload.addProperty("message", "Tài khoản admin vừa đăng nhập ở máy khác");
        server.pushEvent(MessageType.KICKED_OUT, kickPayload);

        awaitFx(() -> label(stage, "#lblStatus").getText().contains("đăng nhập ở máy khác"));
        fx(
            () -> {
              assertTrue(button(stage, "#btnRefresh").isDisabled());
              assertTrue(button(stage, "#btnCancelAuction").isDisabled());
              return null;
            });

        // 5. Logout closes ClientSession and navigates back to login.fxml.
        fx(
            () -> {
              button(stage, "#btnBack").fire();
              return null;
            });
        fx(
            () -> {
              assertNull(ClientSession.connection());
              assertNotNull(stage.getScene().lookup("#txtUsername"));
              return null;
            });
      } finally {
        fx(
            () -> {
              stage.close();
              return null;
            });
      }
    }
  }

  @SuppressWarnings("unchecked")
  private static TableView<AuctionViewModel> table(Stage stage, String selector) {
    return (TableView<AuctionViewModel>) stage.getScene().lookup(selector);
  }

  private static TextField textField(Stage stage, String selector) {
    return (TextField) stage.getScene().lookup(selector);
  }

  private static TextArea textArea(Stage stage, String selector) {
    return (TextArea) stage.getScene().lookup(selector);
  }

  @SuppressWarnings("unchecked")
  private static ComboBox<String> comboBox(Stage stage, String selector) {
    return (ComboBox<String>) stage.getScene().lookup(selector);
  }

  private static Button button(Stage stage, String selector) {
    return (Button) stage.getScene().lookup(selector);
  }

  private static Label label(Stage stage, String selector) {
    return (Label) stage.getScene().lookup(selector);
  }

  private static JsonObject userJson(String id, String username, String role) {
    JsonObject user = new JsonObject();
    user.addProperty("id", id);
    user.addProperty("username", username);
    user.addProperty("role", role);
    return user;
  }

  private static JsonObject auctionJson(
      String id,
      String sellerId,
      String sellerName,
      String name,
      String category,
      long startingPrice,
      long currentPrice,
      String status,
      long version,
      String leader,
      int historyCount) {
    Instant start = Instant.now().plusSeconds(300);
    Instant end = start.plusSeconds(180);
    JsonObject json = new JsonObject();
    json.addProperty("id", id);
    json.addProperty("version", version);
    json.addProperty("name", name);
    json.addProperty("description", "Mô tả " + name);
    json.addProperty("category", category);
    json.addProperty("extra1", "DemoBrand");
    json.addProperty("extra2", 12);
    json.addProperty("sellerId", sellerId);
    json.addProperty("seller", sellerName);
    json.addProperty("startingPrice", startingPrice);
    json.addProperty("currentPrice", currentPrice);
    json.addProperty("status", status);
    json.addProperty("leader", leader);
    json.addProperty("leaderId", leader.isEmpty() ? "" : "bidder-id");
    json.addProperty("winner", "");
    json.addProperty("winnerId", "");
    json.addProperty("startTime", start.toString());
    json.addProperty("endTime", end.toString());
    json.addProperty("historyCount", historyCount);
    json.add("history", new JsonArray());
    return json;
  }

  /** Lightweight real-TCP JSON Lines stub speaking protocol.md for deterministic GUI tests. */
  private static final class LoopbackAuctionStub implements AutoCloseable {
    private final ServerSocket serverSocket;
    private final ExecutorService executor =
        Executors.newCachedThreadPool(
            task -> {
              Thread t = new Thread(task, "loopback-stub");
              t.setDaemon(true);
              return t;
            });
    private final Map<String, JsonObject> auctions = new LinkedHashMap<>();
    private final List<JsonObject> users = new ArrayList<>();
    private final List<Message> recorded = new CopyOnWriteArrayList<>();
    private final AtomicInteger idSeq = new AtomicInteger(100);
    private final Object writeLock = new Object();
    private volatile BufferedWriter activeOut;
    private volatile String nextUpdateErrorCode;
    private volatile String nextUpdateErrorMsg;

    LoopbackAuctionStub() throws IOException {
      this.serverSocket = new ServerSocket(0);
      executor.submit(this::acceptLoop);
    }

    int getPort() {
      return serverSocket.getLocalPort();
    }

    synchronized void addAuction(JsonObject auction) {
      auctions.put(auction.get("id").getAsString(), auction.deepCopy());
    }

    synchronized void addUser(String id, String username, String role) {
      JsonObject user = userJson(id, username, role);
      user.addProperty("passwordHash", "SHOULD_NEVER_BE_SHOWN");
      users.add(user);
    }

    void failNextUpdateWith(String code, String message) {
      this.nextUpdateErrorCode = code;
      this.nextUpdateErrorMsg = message;
    }

    List<Message> recordedMessages() {
      return recorded;
    }

    Message lastMessageOfType(String type) {
      for (int i = recorded.size() - 1; i >= 0; i--) {
        if (type.equals(recorded.get(i).getType())) {
          return recorded.get(i);
        }
      }
      return null;
    }

    long countMessagesOfType(String type) {
      return recorded.stream().filter(m -> type.equals(m.getType())).count();
    }

    void pushEvent(String type, JsonObject payload) throws IOException {
      synchronized (writeLock) {
        if (activeOut != null) {
          activeOut.write(new Message(type, null, payload).toJson());
          activeOut.newLine();
          activeOut.flush();
        }
      }
    }

    private void acceptLoop() {
      while (!serverSocket.isClosed()) {
        try {
          Socket client = serverSocket.accept();
          executor.submit(() -> handleClient(client));
        } catch (IOException ignored) {
          return;
        }
      }
    }

    private void handleClient(Socket socket) {
      try (Socket peer = socket;
          BufferedInputStream in = new BufferedInputStream(peer.getInputStream());
          BufferedWriter out =
              new BufferedWriter(
                  new OutputStreamWriter(peer.getOutputStream(), StandardCharsets.UTF_8))) {
        activeOut = out;
        String line;
        while ((line = JsonLines.read(in)) != null) {
          Message req = Message.fromJson(line);
          recorded.add(req);
          Message response = handleRequest(req);
          synchronized (writeLock) {
            out.write(response.toJson());
            out.newLine();
            out.flush();
          }
        }
      } catch (IOException ignored) {
        // Socket closed by client or test teardown.
      }
    }

    private synchronized Message handleRequest(Message req) {
      JsonObject p = req.getPayload();
      return switch (req.getType()) {
        case MessageType.LIST_AUCTIONS -> {
          JsonArray arr = new JsonArray();
          auctions.values().forEach(a -> arr.add(a.deepCopy()));
          JsonObject res = new JsonObject();
          res.add("auctions", arr);
          res.addProperty("total", arr.size());
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.LIST_USERS -> {
          JsonArray arr = new JsonArray();
          for (JsonObject u : users) {
            JsonObject pub = new JsonObject();
            pub.addProperty("id", u.get("id").getAsString());
            pub.addProperty("username", u.get("username").getAsString());
            pub.addProperty("role", u.get("role").getAsString());
            arr.add(pub);
          }
          JsonObject res = new JsonObject();
          res.add("users", arr);
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.CREATE_AUCTION -> {
          String id = "auc-new-" + idSeq.incrementAndGet();
          long delay = p.has("startDelaySeconds") ? p.get("startDelaySeconds").getAsLong() : 300L;
          long dur = p.has("durationSeconds") ? p.get("durationSeconds").getAsLong() : 180L;
          Instant start = Instant.now().plusSeconds(delay);
          JsonObject created =
              auctionJson(
                  id,
                  "seller-1",
                  "seller",
                  p.get("name").getAsString(),
                  p.get("category").getAsString(),
                  p.get("startingPrice").getAsLong(),
                  p.get("startingPrice").getAsLong(),
                  "OPEN",
                  1L,
                  "",
                  0);
          created.addProperty("description", p.get("description").getAsString());
          created.addProperty("extra1", p.get("extra1").getAsString());
          created.addProperty("extra2", p.get("extra2").getAsLong());
          created.addProperty("startTime", start.toString());
          created.addProperty("endTime", start.plusSeconds(dur).toString());
          auctions.put(id, created);
          JsonObject res = new JsonObject();
          res.add("auction", created.deepCopy());
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.UPDATE_AUCTION -> {
          if (nextUpdateErrorCode != null) {
            JsonObject err = new JsonObject();
            err.addProperty("code", nextUpdateErrorCode);
            err.addProperty("message", nextUpdateErrorMsg);
            nextUpdateErrorCode = null;
            nextUpdateErrorMsg = null;
            yield new Message(MessageType.ERROR, req.getRequestId(), err);
          }
          String id = p.get("auctionId").getAsString();
          JsonObject lot = auctions.get(id);
          lot.addProperty("name", p.get("name").getAsString());
          lot.addProperty("description", p.get("description").getAsString());
          lot.addProperty("category", p.get("category").getAsString());
          lot.addProperty("startingPrice", p.get("startingPrice").getAsLong());
          lot.addProperty("currentPrice", p.get("startingPrice").getAsLong());
          lot.addProperty("version", lot.get("version").getAsLong() + 1L);
          JsonObject res = new JsonObject();
          res.add("auction", lot.deepCopy());
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.START_AUCTION -> {
          JsonObject lot = auctions.get(p.get("auctionId").getAsString());
          lot.addProperty("status", "RUNNING");
          lot.addProperty("version", lot.get("version").getAsLong() + 1L);
          JsonObject res = new JsonObject();
          res.add("auction", lot.deepCopy());
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.CANCEL_AUCTION -> {
          JsonObject lot = auctions.get(p.get("auctionId").getAsString());
          lot.addProperty("status", "CANCELED");
          lot.addProperty("version", lot.get("version").getAsLong() + 1L);
          JsonObject res = new JsonObject();
          res.add("auction", lot.deepCopy());
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.DELETE_AUCTION -> {
          String id = p.get("auctionId").getAsString();
          auctions.remove(id);
          JsonObject res = new JsonObject();
          res.addProperty("deletedId", id);
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        default -> new Message(MessageType.RESULT, req.getRequestId(), new JsonObject());
      };
    }

    @Override
    public void close() throws IOException {
      serverSocket.close();
      executor.shutdownNow();
    }
  }
}
