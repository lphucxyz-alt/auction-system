package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.model.Art;
import com.auction.common.model.Auction;
import com.auction.common.model.AuctionClosedException;
import com.auction.common.model.AuctionException;
import com.auction.common.model.AuctionManager;
import com.auction.common.model.AuctionObserver;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.BidListener;
import com.auction.common.model.BidTransaction;
import com.auction.common.model.Bidder;
import com.auction.common.model.Electronics;
import com.auction.common.model.InvalidBidException;
import com.auction.common.model.Item;
import com.auction.common.model.Role;
import com.auction.common.model.User;
import com.auction.common.model.Vehicle;
import com.auction.server.AuctionApplication;
import com.auction.server.dao.FileStore;
import com.auction.server.dao.InMemoryAuctionDao;
import com.auction.server.dao.InMemoryItemDao;
import com.auction.server.dao.InMemoryUserDao;
import com.auction.server.network.AuctionServer;
import com.auction.server.protocol.ErrorCode;
import com.auction.server.protocol.JsonLines;
import com.auction.server.protocol.Message;
import com.auction.server.protocol.MessageType;
import com.auction.server.service.UserService;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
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
import javafx.scene.chart.LineChart;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Cross-module integration tests covering headless JavaFX UI, Socket protocol, DAO, and domain. */
class ClientWorkflowTest {
  private static final int WAIT_SECONDS = 10;

  @TempDir Path tempDir;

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
  void cleanupSession() {
    ClientSession.close();
    SellerController.setConfirmer(null);
    AdminController.setConfirmer(null);
    System.clearProperty("auction.port");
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
    assertTrue(Boolean.TRUE.equals(fx(condition)), "Timed out waiting for headless UI transition");
  }

  @Test
  void fxmlScreensNavigateOverRealSocketAndCaptureHeadlessScreenshots() throws Exception {
    try (WorkflowLoopbackServer stub = new WorkflowLoopbackServer()) {
      System.setProperty("auction.port", Integer.toString(stub.getPort()));
      App app = new App();
      Stage stage =
          fx(
              () -> {
                Stage created = new Stage();
                app.start(created);
                return created;
              });
      try {
        screenshot(stage, "login.png");

        fx(
            () -> {
              TextField user = (TextField) stage.getScene().lookup("#txtUsername");
              PasswordField pass = (PasswordField) stage.getScene().lookup("#txtPassword");
              assertNotNull(user);
              assertNotNull(pass);
              user.setText("seller");
              pass.setText("123456");
              findButton(stage, "Đăng nhập").fire();
              return null;
            });

        awaitFx(
            () ->
                stage.getScene().lookup("#sellerTable") instanceof TableView<?> tbl
                    && tbl.getItems().size() == 1);
        screenshot(stage, "seller.png");

        fx(
            () -> {
              Button backBtn = findButton(stage, "Quay lại danh sách đấu giá");
              assertNotNull(backBtn);
              backBtn.fire();
              return null;
            });

        awaitFx(
            () ->
                stage.getScene().lookup("#table") instanceof TableView<?> mainTbl
                    && mainTbl.getItems().size() == 2);
        screenshot(stage, "main.png");

        AdminController[] adminRef = new AdminController[1];
        fx(
            () -> {
              FXMLLoader loader = new FXMLLoader(App.class.getResource("admin.fxml"));
              Parent adminRoot = loader.load();
              adminRef[0] = loader.getController();
              stage.setScene(new Scene(adminRoot, 960, 620));
              return null;
            });

        awaitFx(
            () ->
                adminRef[0].getAllAuctions().size() == 2
                    && adminRef[0].getUsers().size() == 3);
        screenshot(stage, "admin.png");

        fx(
            () -> {
              Button logoutBtn = findButton(stage, "Đăng xuất / Quay lại");
              assertNotNull(logoutBtn);
              logoutBtn.fire();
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

  @Test
  void serverSocketProtocolHandlesSubscribeLogoutAndBadRequests() throws Exception {
    AuctionApplication app = new AuctionApplication();
    app.seedDemo();
    try (AuctionServer server = new AuctionServer(app, "127.0.0.1", 0)) {
      server.start();
      assertTrue(server.getPort() > 0);

      try (Socket socket = new Socket("127.0.0.1", server.getPort())) {
        socket.setSoTimeout(5000);
        BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
        BufferedWriter out =
            new BufferedWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        Message missingReqId = new Message(MessageType.SUBSCRIBE, null, new JsonObject());
        out.write(missingReqId.toJson() + "\n");
        out.flush();
        Message errMsg = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.ERROR, errMsg.getType());
        assertEquals(ErrorCode.BAD_REQUEST, errMsg.getPayload().get("code").getAsString());

        JsonObject unauthSub = new JsonObject();
        unauthSub.addProperty("auctionId", "auc-100");
        out.write(new Message(MessageType.SUBSCRIBE, "req-unauth", unauthSub).toJson() + "\n");
        out.flush();
        Message unauthErr = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.ERROR, unauthErr.getType());
        assertEquals(ErrorCode.NOT_LOGGED_IN, unauthErr.getPayload().get("code").getAsString());

        JsonObject loginPayload = new JsonObject();
        loginPayload.addProperty("username", "bidder1");
        loginPayload.addProperty("password", "DemoBidder123!");
        out.write(new Message(MessageType.LOGIN, "req-login-1", loginPayload).toJson() + "\n");
        out.flush();
        Message loginResult = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.RESULT, loginResult.getType());
        assertEquals(
            "bidder1",
            loginResult.getPayload().getAsJsonObject("user").get("username").getAsString());

        Message listReq = new Message(MessageType.LIST_AUCTIONS, "req-list-1", new JsonObject());
        out.write(listReq.toJson() + "\n");
        out.flush();
        Message listResult = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.RESULT, listResult.getType());
        JsonArray auctions = listResult.getPayload().getAsJsonArray("auctions");
        assertFalse(auctions.isEmpty());
        String auctionId = auctions.get(0).getAsJsonObject().get("id").getAsString();

        JsonObject subPayload = new JsonObject();
        subPayload.addProperty("auctionId", auctionId);
        Message subscribe = new Message(MessageType.SUBSCRIBE, "req-sub-1", subPayload);
        out.write(subscribe.toJson() + "\n");
        out.flush();
        Message subResult = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.RESULT, subResult.getType());
        assertEquals("req-sub-1", subResult.getRequestId());
        assertEquals(
            auctionId,
            subResult.getPayload().getAsJsonObject("auction").get("id").getAsString());

        Message unsubscribe = new Message("UNSUBSCRIBE", "req-unsub-1", subPayload);
        out.write(unsubscribe.toJson() + "\n");
        out.flush();
        Message unsubResult = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.RESULT, unsubResult.getType());
        assertEquals("req-unsub-1", unsubResult.getRequestId());

        Message logout = new Message("LOGOUT", "req-logout-1", new JsonObject());
        out.write(logout.toJson() + "\n");
        out.flush();
        Message logoutResult = Message.fromJson(JsonLines.read(in));
        assertEquals(MessageType.RESULT, logoutResult.getType());
      }
    }
  }

  @Test
  void realServerEndToEndSellerBidderAdminAndRestartPersistence() throws Exception {
    SellerController.setConfirmer((owner, msg) -> true);
    AdminController.setConfirmer((owner, msg) -> true);
    Path serverDir = tempDir.resolve("real-e2e");
    String createdAuctionId;

    try (FileStore store = new FileStore(serverDir)) {
      AuctionApplication app = new AuctionApplication(store);
      app.seedDemo();
      try (AuctionServer server = new AuctionServer(app, "127.0.0.1", 0)) {
        server.start();
        int port = server.getPort();
        System.setProperty("auction.port", Integer.toString(port));

        // 1. Real Seller GUI creates, updates, and starts a real lot.
        AuctionConnection sellerConn = new AuctionConnection("127.0.0.1", port);
        JsonObject sellerLogin = new JsonObject();
        sellerLogin.addProperty("username", "seller");
        sellerLogin.addProperty("password", "DemoSeller123!");
        JsonObject sellerUser =
            sellerConn
                .request(MessageType.LOGIN, sellerLogin)
                .get(WAIT_SECONDS, TimeUnit.SECONDS)
                .getAsJsonObject("user");
        ClientSession.open(sellerConn, sellerUser);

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
          awaitFx(
              () ->
                  stage.getScene().lookup("#sellerTable") instanceof TableView<?> tbl
                      && tbl.getItems().size() == 3);
          fx(
              () -> {
                ((TextField) stage.getScene().lookup("#txtItemName")).setText("iPad Pro M4 E2E");
                ((TextArea) stage.getScene().lookup("#txtDescription"))
                    .setText("Kiểm thử tích hợp thật tuần 12");
                ((TextField) stage.getScene().lookup("#txtStartingPrice")).setText("25000000");
                ((TextField) stage.getScene().lookup("#txtExtra2")).setText("12");
                ((TextField) stage.getScene().lookup("#txtDelay")).setText("300");
                ((TextField) stage.getScene().lookup("#txtDuration")).setText("180");
                ((Button) stage.getScene().lookup("#btnCreate")).fire();
                return null;
              });
          awaitFx(
              () ->
                  stage.getScene().lookup("#sellerTable") instanceof TableView<?> tbl
                      && tbl.getItems().size() == 4);

          createdAuctionId =
              fx(
                  () -> {
                    @SuppressWarnings("unchecked")
                    TableView<AuctionViewModel> tbl =
                        (TableView<AuctionViewModel>) stage.getScene().lookup("#sellerTable");
                    AuctionViewModel created =
                        tbl.getItems().stream()
                            .filter(a -> "iPad Pro M4 E2E".equals(a.getItemName()))
                            .findFirst()
                            .orElseThrow();
                    tbl.getSelectionModel().select(created);
                    ((Button) stage.getScene().lookup("#btnStart")).fire();
                    return created.getId();
                  });
          awaitFx(
              () -> {
                @SuppressWarnings("unchecked")
                TableView<AuctionViewModel> tbl =
                    (TableView<AuctionViewModel>) stage.getScene().lookup("#sellerTable");
                return tbl.getItems().stream()
                    .anyMatch(
                        a ->
                            createdAuctionId.equals(a.getId())
                                && a.getStatus() == AuctionStatus.RUNNING);
              });

          // 2. Real Bidder 1 GUI places a bid and receives realtime NEW_BID from Bidder 2 socket.
          ClientSession.close();
          AuctionConnection bidder1Conn = new AuctionConnection("127.0.0.1", port);
          JsonObject b1Login = new JsonObject();
          b1Login.addProperty("username", "bidder1");
          b1Login.addProperty("password", "DemoBidder123!");
          JsonObject b1User =
              bidder1Conn
                  .request(MessageType.LOGIN, b1Login)
                  .get(WAIT_SECONDS, TimeUnit.SECONDS)
                  .getAsJsonObject("user");
          ClientSession.open(bidder1Conn, b1User);

          fx(
              () -> {
                Parent mainRoot = FXMLLoader.load(App.class.getResource("main.fxml"));
                stage.setScene(new Scene(mainRoot, 1080, 700));
                return null;
              });
          awaitFx(
              () ->
                  stage.getScene().lookup("#table") instanceof TableView<?> tbl
                      && tbl.getItems().size() == 4);

          fx(
              () -> {
                @SuppressWarnings("unchecked")
                TableView<AuctionViewModel> tbl =
                    (TableView<AuctionViewModel>) stage.getScene().lookup("#table");
                AuctionViewModel target =
                    tbl.getItems().stream()
                        .filter(a -> createdAuctionId.equals(a.getId()))
                        .findFirst()
                        .orElseThrow();
                tbl.getSelectionModel().select(target);
                ((TextField) stage.getScene().lookup("#txtBidAmount")).setText("26000000");
                ((Button) stage.getScene().lookup("#btnPlaceBid")).fire();
                return null;
              });
          awaitFx(
              () ->
                  stage.getScene().lookup("#historyTable") instanceof TableView<?> hist
                      && hist.getItems().size() == 1);

          try (AuctionConnection bidder2Conn = new AuctionConnection("127.0.0.1", port)) {
            JsonObject b2Login = new JsonObject();
            b2Login.addProperty("username", "bidder2");
            b2Login.addProperty("password", "DemoBidder123!");
            bidder2Conn.request(MessageType.LOGIN, b2Login).get(WAIT_SECONDS, TimeUnit.SECONDS);
            JsonObject bid2 = new JsonObject();
            bid2.addProperty("auctionId", createdAuctionId);
            bid2.addProperty("amount", 27_000_000L);
            bidder2Conn.request(MessageType.PLACE_BID, bid2).get(WAIT_SECONDS, TimeUnit.SECONDS);
            awaitFx(
                () ->
                    stage.getScene().lookup("#historyTable") instanceof TableView<?> hist
                        && hist.getItems().size() == 2);
          }

          fx(
              () -> {
                @SuppressWarnings("unchecked")
                LineChart<String, Number> chart =
                    (LineChart<String, Number>) stage.getScene().lookup("#priceChart");
                assertNotNull(chart);
                assertEquals(1, chart.getData().size());
                var points = chart.getData().getFirst().getData();
                assertEquals(2, points.size());
                assertEquals(26_000_000L, points.get(0).getYValue().longValue());
                assertEquals(27_000_000L, points.get(1).getYValue().longValue());
                return null;
              });

          // 3. Real Admin GUI loads all 4 auctions and all 4 public accounts from real server.
          ClientSession.close();
          AuctionConnection adminConn = new AuctionConnection("127.0.0.1", port);
          JsonObject adminLogin = new JsonObject();
          adminLogin.addProperty("username", "admin");
          adminLogin.addProperty("password", "DemoAdmin123!");
          JsonObject adminUser =
              adminConn
                  .request(MessageType.LOGIN, adminLogin)
                  .get(WAIT_SECONDS, TimeUnit.SECONDS)
                  .getAsJsonObject("user");
          ClientSession.open(adminConn, adminUser);

          AdminController[] adminRef = new AdminController[1];
          fx(
              () -> {
                FXMLLoader loader = new FXMLLoader(App.class.getResource("admin.fxml"));
                Parent adminRoot = loader.load();
                adminRef[0] = loader.getController();
                stage.setScene(new Scene(adminRoot, 960, 620));
                return null;
              });
          awaitFx(
              () ->
                  adminRef[0].getAllAuctions().size() == 4
                      && adminRef[0].getUsers().size() == 4);
        } finally {
          fx(
              () -> {
                stage.close();
                return null;
              });
          ClientSession.close();
        }
      }
    }

    // 4. Restarting FileStore + AuctionApplication preserves price, leader, and history.
    try (FileStore reopened = new FileStore(serverDir)) {
      AuctionApplication restored = new AuctionApplication(reopened);
      User bidder2 = restored.login("bidder2", "DemoBidder123!");
      JsonObject req = new JsonObject();
      req.addProperty("auctionId", createdAuctionId);
      JsonObject saved = restored.execute(bidder2, "GET_AUCTION", req).getAsJsonObject("auction");
      assertEquals(27_000_000L, saved.get("currentPrice").getAsLong());
      assertEquals("bidder2", saved.get("leader").getAsString());
      assertEquals(2, saved.get("historyCount").getAsInt());
    }
  }

  @Test
  void domainLifecycleSerializationAndPersistenceWorkEndToEnd() throws Exception {
    Item electronics = new Electronics("Sony Alpha A7", "Mirrorless", 15_000_000L, 24);
    Item art = new Art("Tranh Lua", "Tac pham nghe thuat", 3_000_000L, "Hoa si Viet");
    Item vehicle = new Vehicle("VinFast Evo", "Xe may dien", 18_000_000L, 1200);
    electronics.printInfo();
    art.printInfo();
    vehicle.printInfo();

    Instant now = Instant.now();
    Auction auction =
        new Auction(electronics, "seller-1", now.plusSeconds(10), now.plusSeconds(300));
    assertEquals(AuctionStatus.OPEN, auction.getStatus());
    assertEquals("seller-1", auction.getSellerId());

    auction.update(art, now.minusSeconds(5), now.plusSeconds(5));
    auction.startNow(now);
    assertEquals(AuctionStatus.RUNNING, auction.getStatus());

    AtomicInteger listenerCount = new AtomicInteger();
    AtomicInteger observerCount = new AtomicInteger();
    BidListener listener = (id, tx) -> listenerCount.incrementAndGet();
    AuctionObserver observer = event -> observerCount.incrementAndGet();
    auction.addListener(listener);
    auction.addObserver(observer);

    auction.placeBid("bidder-a", 3_500_000L, now.plusSeconds(1));
    auction.placeBid("bidder-b", 3_700_000L, now.plusSeconds(2));
    assertEquals("bidder-b", auction.getLeaderId());
    assertEquals(3_700_000L, auction.getCurrentPrice());
    assertEquals(2, listenerCount.get());
    assertEquals(2, observerCount.get());

    auction.removeListener(listener);
    auction.removeObserver(observer);

    assertThrows(
        InvalidBidException.class,
        () -> auction.placeBid("seller-1", 5_000_000L, now.plusSeconds(2)));
    assertThrows(AuctionException.class, () -> auction.changeStatus(AuctionStatus.OPEN));

    auction.changeStatus(AuctionStatus.FINISHED);
    assertEquals("bidder-b", auction.getWinnerId());
    assertThrows(
        AuctionClosedException.class,
        () -> auction.placeBid(new Bidder("bidder-c", "c@example.com", "123456"), 6_000_000.0));
    auction.changeStatus(AuctionStatus.PAID);
    assertEquals(AuctionStatus.PAID, auction.getStatus());
    assertThrows(IllegalStateException.class, auction::cancel);

    AuctionManager manager = AuctionManager.getInstance();
    manager.addItem(vehicle);
    assertEquals(vehicle, manager.findItem(vehicle.getId()));
    assertTrue(manager.removeItem(vehicle.getId()));

    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    try (ObjectOutputStream out = new ObjectOutputStream(buffer)) {
      out.writeObject(auction);
    }
    try (ObjectInputStream in =
        new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
      Auction restoredAuction = (Auction) in.readObject();
      assertEquals(auction.getId(), restoredAuction.getId());
      assertEquals(auction.getSellerId(), restoredAuction.getSellerId());
    }

    InMemoryUserDao userDao = new InMemoryUserDao();
    UserService userService = new UserService(userDao);
    User registeredSeller = userService.register("seller_it", "Pass1234!", Role.SELLER);
    User loggedIn = userService.login("seller_it", "Pass1234!");
    assertEquals(registeredSeller.getId(), loggedIn.getId());

    InMemoryItemDao itemDao = new InMemoryItemDao();
    itemDao.save(electronics);
    assertEquals(1, itemDao.findAll().size());

    InMemoryAuctionDao auctionDao = new InMemoryAuctionDao();
    auctionDao.save(auction);
    assertEquals(1, auctionDao.findAll().size());
    List<BidTransaction> history = auction.getHistory();
    assertFalse(history.isEmpty());

    try (FileStore store = new FileStore(tempDir)) {
      store.save(new FileStore.State(userDao.findAll(), auctionDao.findAll()));
    }
    try (FileStore reopened = new FileStore(tempDir)) {
      FileStore.State loaded = reopened.load();
      assertEquals(1, loaded.users().size());
      assertEquals("seller_it", loaded.users().get(0).getUsername());
      assertEquals(1, loaded.auctions().size());
      assertEquals(auction.getId(), loaded.auctions().get(0).getId());
    }
  }

  private static Button findButton(Stage stage, String label) {
    if (stage.getScene() == null || stage.getScene().getRoot() == null) {
      return null;
    }
    return stage.getScene().getRoot().lookupAll(".button").stream()
        .filter(node -> node instanceof Button b && label.equals(b.getText()))
        .map(node -> (Button) node)
        .findFirst()
        .orElse(null);
  }

  private static void screenshot(Stage stage, String filename) throws Exception {
    WritableImage image =
        fx(
            () -> {
              stage.getScene().getRoot().applyCss();
              stage.getScene().getRoot().layout();
              return stage.getScene().snapshot(null);
            });
    BufferedImage buffered =
        new BufferedImage(
            (int) image.getWidth(), (int) image.getHeight(), BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < buffered.getHeight(); y++) {
      for (int x = 0; x < buffered.getWidth(); x++) {
        buffered.setRGB(x, y, image.getPixelReader().getArgb(x, y));
      }
    }
    Path directory = Path.of("target", "screenshots");
    Files.createDirectories(directory);
    ImageIO.write(buffered, "png", directory.resolve(filename).toFile());
  }

  /** Minimal real-TCP JSON Lines stub for deterministic cross-screen navigation screenshots. */
  private static final class WorkflowLoopbackServer implements AutoCloseable {
    private final ServerSocket socket;
    private final ExecutorService executor =
        Executors.newCachedThreadPool(
            task -> {
              Thread t = new Thread(task, "workflow-stub");
              t.setDaemon(true);
              return t;
            });

    WorkflowLoopbackServer() throws IOException {
      this.socket = new ServerSocket(0);
      executor.submit(this::acceptLoop);
    }

    int getPort() {
      return socket.getLocalPort();
    }

    private void acceptLoop() {
      while (!socket.isClosed()) {
        try {
          Socket peer = socket.accept();
          executor.submit(() -> serve(peer));
        } catch (IOException ignored) {
          return;
        }
      }
    }

    private void serve(Socket peer) {
      try (Socket client = peer;
          BufferedInputStream in = new BufferedInputStream(client.getInputStream());
          BufferedWriter out =
              new BufferedWriter(
                  new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = JsonLines.read(in)) != null) {
          Message req = Message.fromJson(line);
          Message res = route(req);
          out.write(res.toJson());
          out.newLine();
          out.flush();
        }
      } catch (IOException ignored) {
        // Closed on logout/teardown.
      }
    }

    private Message route(Message req) {
      return switch (req.getType()) {
        case "LOGIN" -> {
          JsonObject user = new JsonObject();
          user.addProperty("id", "seller-1");
          user.addProperty("username", "seller");
          user.addProperty("role", "SELLER");
          JsonObject payload = new JsonObject();
          payload.add("user", user);
          yield new Message(MessageType.RESULT, req.getRequestId(), payload);
        }
        case "LIST_AUCTIONS" -> {
          JsonArray list = new JsonArray();
          list.add(
              lot("auc-1", "seller-1", "seller", "Laptop Gaming LOQ", "ELECTRONICS",
                  15_000_000L, "OPEN"));
          list.add(
              lot("auc-2", "seller-2", "other", "Tranh Sơn Dầu Cổ", "ART",
                  3_600_000L, "RUNNING"));
          JsonObject payload = new JsonObject();
          payload.add("auctions", list);
          yield new Message(MessageType.RESULT, req.getRequestId(), payload);
        }
        case "LIST_USERS" -> {
          JsonArray users = new JsonArray();
          users.add(userObj("u-admin", "admin", "ADMIN"));
          users.add(userObj("seller-1", "seller", "SELLER"));
          users.add(userObj("u-bidder", "bidder1", "BIDDER"));
          JsonObject payload = new JsonObject();
          payload.add("users", users);
          yield new Message(MessageType.RESULT, req.getRequestId(), payload);
        }
        default -> new Message(MessageType.RESULT, req.getRequestId(), new JsonObject());
      };
    }

    private static JsonObject userObj(String id, String username, String role) {
      JsonObject u = new JsonObject();
      u.addProperty("id", id);
      u.addProperty("username", username);
      u.addProperty("role", role);
      return u;
    }

    private static JsonObject lot(
        String id,
        String sellerId,
        String seller,
        String name,
        String category,
        long price,
        String status) {
      Instant start = Instant.now().plusSeconds(120);
      JsonObject obj = new JsonObject();
      obj.addProperty("id", id);
      obj.addProperty("version", 1L);
      obj.addProperty("name", name);
      obj.addProperty("description", "Mô tả " + name);
      obj.addProperty("category", category);
      obj.addProperty("sellerId", sellerId);
      obj.addProperty("seller", seller);
      obj.addProperty("startingPrice", price);
      obj.addProperty("currentPrice", price);
      obj.addProperty("status", status);
      obj.addProperty("leader", "");
      obj.addProperty("winner", "");
      obj.addProperty("startTime", start.toString());
      obj.addProperty("endTime", start.plusSeconds(300).toString());
      obj.add("history", new JsonArray());
      return obj;
    }

    @Override
    public void close() throws IOException {
      socket.close();
      executor.shutdownNow();
    }
  }
}
