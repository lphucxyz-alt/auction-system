package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.client.protocol.JsonLines;
import com.auction.client.protocol.Message;
import com.auction.client.protocol.MessageType;
import com.auction.server.AuctionApplication;
import com.auction.server.dao.FileStore;
import com.auction.server.network.AuctionServer;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Headless integration test verifying realtime LineChart price curve updates via TCP Socket. */
class PriceChartRealtimeTest {
  private static final int WAIT_SECONDS = 10;

  @TempDir Path dataDir;

  @BeforeAll
  static void initToolkit() throws Exception {
    CountDownLatch latch = new CountDownLatch(1);
    try {
      Platform.startup(
          () -> {
            Platform.setImplicitExit(false);
            latch.countDown();
          });
    } catch (IllegalStateException alreadyRunning) {
      Platform.setImplicitExit(false);
      latch.countDown();
    }
    assertTrue(latch.await(WAIT_SECONDS, TimeUnit.SECONDS));
  }

  @Test
  void offlineAccountCanLogInAfterRegistration() {
    LocalAuthStorage.register("user_offline_demo", "Offline123!");
    assertEquals(
        "user_offline_demo", LocalAuthStorage.login("user_offline_demo", "Offline123!").username());
  }

  @AfterEach
  void cleanup() {
    ClientSession.close();
    System.clearProperty("auction.host");
    System.clearProperty("auction.port");
  }

  private static <T> T fx(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    Platform.runLater(future);
    return future.get(WAIT_SECONDS, TimeUnit.SECONDS);
  }

  private static void awaitFx(BooleanSupplier condition) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
    while (System.nanoTime() < deadline) {
      if (fx(condition::getAsBoolean)) {
        return;
      }
      Thread.sleep(40);
    }
    assertTrue(fx(condition::getAsBoolean), "Condition not satisfied on FX thread within timeout");
  }

  private static int chartPointCount(Stage stage) {
    @SuppressWarnings("unchecked")
    LineChart<String, Number> chart =
        (LineChart<String, Number>) stage.getScene().lookup("#priceChart");
    if (chart == null || chart.getData().isEmpty()) {
      return 0;
    }
    return chart.getData().getFirst().getData().size();
  }

  @Test
  void priceChartAppendsPointsInRealtimeWhenAnotherClientBids() throws Exception {
    try (FileStore store = new FileStore(dataDir)) {
      AuctionApplication app = new AuctionApplication(store);
      app.seedDemo();
      try (AuctionServer server = new AuctionServer(app, "127.0.0.1", 0)) {
        server.start();
        int port = server.getPort();
        System.setProperty("auction.host", "127.0.0.1");
        System.setProperty("auction.port", Integer.toString(port));

        // Seller creates and starts a fresh auction for realtime chart verification.
        String auctionId;
        try (AuctionConnection sellerConn = new AuctionConnection("127.0.0.1", port)) {
          JsonObject sellerLogin = new JsonObject();
          sellerLogin.addProperty("username", "seller");
          sellerLogin.addProperty("password", "DemoSeller123!");
          sellerConn.request(MessageType.LOGIN, sellerLogin).get(WAIT_SECONDS, TimeUnit.SECONDS);

          JsonObject create = new JsonObject();
          create.addProperty("name", "Đồng hồ cơ Realtime Chart");
          create.addProperty("description", "Kiểm thử biểu đồ đường giá thời gian thực");
          create.addProperty("category", "ART");
          create.addProperty("extra1", "Nghệ nhân A");
          create.addProperty("startingPrice", 5_000_000L);
          create.addProperty("startDelaySeconds", 300L);
          create.addProperty("durationSeconds", 120L);
          auctionId =
              sellerConn
                  .request(MessageType.CREATE_AUCTION, create)
                  .get(WAIT_SECONDS, TimeUnit.SECONDS)
                  .getAsJsonObject("auction")
                  .get("id")
                  .getAsString();

          JsonObject startReq = new JsonObject();
          startReq.addProperty("auctionId", auctionId);
          sellerConn
              .request(MessageType.START_AUCTION, startReq)
              .get(WAIT_SECONDS, TimeUnit.SECONDS);
        }

        // Bidder 1 opens the real main.fxml GUI and selects the running auction.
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

        Stage stage =
            fx(
                () -> {
                  Stage s = new Stage();
                  Parent root = FXMLLoader.load(App.class.getResource("main.fxml"));
                  s.setScene(new Scene(root, 1080, 700));
                  s.show();
                  return s;
                });
        try {
          awaitFx(
              () ->
                  stage.getScene().lookup("#table") instanceof TableView<?> tbl
                      && tbl.getItems().size() >= 4);

          fx(
              () -> {
                @SuppressWarnings("unchecked")
                TableView<AuctionViewModel> tbl =
                    (TableView<AuctionViewModel>) stage.getScene().lookup("#table");
                AuctionViewModel target =
                    tbl.getItems().stream()
                        .filter(a -> auctionId.equals(a.getId()))
                        .findFirst()
                        .orElseThrow();
                tbl.getSelectionModel().select(target);
                return null;
              });
          awaitFx(() -> chartPointCount(stage) == 0);

          // 1. Bidder 1 places first bid from GUI -> LineChart plots point #1 (5,500,000).
          fx(
              () -> {
                ((TextField) stage.getScene().lookup("#txtBidAmount")).setText("5500000");
                ((Button) stage.getScene().lookup("#btnPlaceBid")).fire();
                return null;
              });
          awaitFx(() -> chartPointCount(stage) == 1);

          // 2. Bidder 2 places two bids over another Socket -> LineChart updates live to 3 points.
          try (AuctionConnection bidder2Conn = new AuctionConnection("127.0.0.1", port)) {
            JsonObject b2Login = new JsonObject();
            b2Login.addProperty("username", "bidder2");
            b2Login.addProperty("password", "DemoBidder123!");
            bidder2Conn.request(MessageType.LOGIN, b2Login).get(WAIT_SECONDS, TimeUnit.SECONDS);

            JsonObject bid2 = new JsonObject();
            bid2.addProperty("auctionId", auctionId);
            bid2.addProperty("amount", 6_000_000L);
            bidder2Conn.request(MessageType.PLACE_BID, bid2).get(WAIT_SECONDS, TimeUnit.SECONDS);
            awaitFx(() -> chartPointCount(stage) == 2);

            JsonObject bid3 = new JsonObject();
            bid3.addProperty("auctionId", auctionId);
            bid3.addProperty("amount", 6_750_000L);
            bidder2Conn.request(MessageType.PLACE_BID, bid3).get(WAIT_SECONDS, TimeUnit.SECONDS);
            awaitFx(() -> chartPointCount(stage) == 3);
          }

          long lastY =
              fx(
                  () -> {
                    @SuppressWarnings("unchecked")
                    LineChart<String, Number> chart =
                        (LineChart<String, Number>) stage.getScene().lookup("#priceChart");
                    return chart.getData().getFirst().getData().getLast().getYValue().longValue();
                  });
          assertEquals(6_750_000L, lastY);

          // 3. Clicking "Tải toàn bộ lịch sử" preserves all 3 points cleanly via GET_HISTORY.
          fx(
              () -> {
                ((Button) stage.getScene().lookup("#btnLoadAllHistory")).fire();
                return null;
              });
          awaitFx(
              () -> ((Label) stage.getScene().lookup("#lblMessage"))
                  .getText().startsWith("Đã tải toàn bộ 3 lượt"));
          assertEquals(3, fx(() -> chartPointCount(stage)));
          ClientWorkflowTest.screenshot(stage, "bid-history.png");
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
  }

  @Test
  void twoBiddersWatchingSameAuctionReceivePushUpdatesAndRejectEqualBid() throws Exception {
    try (FileStore store = new FileStore(dataDir)) {
      AuctionApplication app = new AuctionApplication(store);
      app.seedDemo();
      try (AuctionServer server = new AuctionServer(app, "127.0.0.1", 0)) {
        server.start();
        int port = server.getPort();

        String auctionId;
        try (AuctionConnection sellerConn = new AuctionConnection("127.0.0.1", port)) {
          JsonObject sellerLogin = new JsonObject();
          sellerLogin.addProperty("username", "seller");
          sellerLogin.addProperty("password", "DemoSeller123!");
          sellerConn.request(MessageType.LOGIN, sellerLogin).get(WAIT_SECONDS, TimeUnit.SECONDS);

          JsonObject create = new JsonObject();
          create.addProperty("name", "Xe đạp Carbon 2 Bidder");
          create.addProperty("description", "Kiểm thử 2 bidder theo dõi cùng phiên");
          create.addProperty("category", "VEHICLE");
          create.addProperty("extra2", 500L);
          create.addProperty("startingPrice", 10_000_000L);
          create.addProperty("startDelaySeconds", 300L);
          create.addProperty("durationSeconds", 120L);
          auctionId =
              sellerConn
                  .request(MessageType.CREATE_AUCTION, create)
                  .get(WAIT_SECONDS, TimeUnit.SECONDS)
                  .getAsJsonObject("auction")
                  .get("id")
                  .getAsString();

          JsonObject startReq = new JsonObject();
          startReq.addProperty("auctionId", auctionId);
          sellerConn
              .request(MessageType.START_AUCTION, startReq)
              .get(WAIT_SECONDS, TimeUnit.SECONDS);
        }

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

        Stage stage =
            fx(
                () -> {
                  Stage s = new Stage();
                  Parent root = FXMLLoader.load(App.class.getResource("main.fxml"));
                  s.setScene(new Scene(root, 1040, 660));
                  s.show();
                  return s;
                });

        try (AuctionConnection bidder2Conn = new AuctionConnection("127.0.0.1", port)) {
          JsonObject b2Login = new JsonObject();
          b2Login.addProperty("username", "bidder2");
          b2Login.addProperty("password", "DemoBidder123!");
          bidder2Conn.request(MessageType.LOGIN, b2Login).get(WAIT_SECONDS, TimeUnit.SECONDS);

          List<Message> bidder2Events = new CopyOnWriteArrayList<>();
          bidder2Conn.onEvent(bidder2Events::add);

          JsonObject sub2 = new JsonObject();
          sub2.addProperty("auctionId", auctionId);
          bidder2Conn.request(MessageType.SUBSCRIBE, sub2).get(WAIT_SECONDS, TimeUnit.SECONDS);

          awaitFx(
              () ->
                  stage.getScene().lookup("#table") instanceof TableView<?> tbl
                      && tbl.getItems().size() >= 4);

          fx(
              () -> {
                @SuppressWarnings("unchecked")
                TableView<AuctionViewModel> tbl =
                    (TableView<AuctionViewModel>) stage.getScene().lookup("#table");
                AuctionViewModel target =
                    tbl.getItems().stream()
                        .filter(a -> auctionId.equals(a.getId()))
                        .findFirst()
                        .orElseThrow();
                tbl.getSelectionModel().select(target);
                return null;
              });
          awaitFx(() -> chartPointCount(stage) == 0);

          // 1. Bidder 1 places 11,000,000 via GUI -> Bidder 2 receives NEW_BID push.
          fx(
              () -> {
                ((TextField) stage.getScene().lookup("#txtBidAmount")).setText("11000000");
                ((Button) stage.getScene().lookup("#btnPlaceBid")).fire();
                return null;
              });
          awaitFx(() -> chartPointCount(stage) == 1);

          long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
          while (System.nanoTime() < deadline
              && bidder2Events.stream().noneMatch(m -> MessageType.NEW_BID.equals(m.getType()))) {
            Thread.sleep(25);
          }
          assertTrue(
              bidder2Events.stream()
                  .anyMatch(
                      m ->
                          MessageType.NEW_BID.equals(m.getType())
                              && m.getPayload()
                                      .getAsJsonObject("auction")
                                      .get("currentPrice")
                                      .getAsLong()
                                  == 11_000_000L));

          // 2. Bidder 2 attempts to bid the same 11,000,000 -> rejected, GUI chart unchanged.
          JsonObject equalBid = new JsonObject();
          equalBid.addProperty("auctionId", auctionId);
          equalBid.addProperty("amount", 11_000_000L);
          ExecutionException rejected =
              assertThrows(
                  ExecutionException.class,
                  () ->
                      bidder2Conn
                          .request(MessageType.PLACE_BID, equalBid)
                          .get(WAIT_SECONDS, TimeUnit.SECONDS));
          assertEquals(
              "INVALID_BID",
              assertInstanceOf(AuctionConnection.RemoteException.class, rejected.getCause())
                  .getCode());
          assertEquals(1, fx(() -> chartPointCount(stage)));

          // 3. Bidder 2 places valid 12,500,000 -> Bidder 1 GUI updates live to 2 points & bidder2.
          JsonObject higherBid = new JsonObject();
          higherBid.addProperty("auctionId", auctionId);
          higherBid.addProperty("amount", 12_500_000L);
          bidder2Conn.request(MessageType.PLACE_BID, higherBid).get(WAIT_SECONDS, TimeUnit.SECONDS);
          awaitFx(
              () ->
                  chartPointCount(stage) == 2
                      && ((Label) stage.getScene().lookup("#lblDetailLeader"))
                          .getText()
                          .contains("bidder2"));
          fx(
              () -> {
                Scene scene = stage.getScene();
                Parent root = scene.getRoot();
                Label description = (Label) scene.lookup("#lblDetailDesc");
                description.setText("Mô tả sản phẩm dài. ".repeat(120));
                root.resize(940, 380);
                root.applyCss();
                root.layout();
                LineChart<?, ?> chart = (LineChart<?, ?>) scene.lookup("#priceChart");
                assertTrue(chart.isVisible() && chart.getHeight() >= 170);
                for (var point : chart.getData().getFirst().getData()) {
                  assertTrue(point.getNode().isVisible());
                  assertEquals(scene, point.getNode().getScene());
                }
                ScrollPane details = (ScrollPane) scene.lookup("#detailScroll");
                double chartBottom = chart.localToScene(chart.getBoundsInLocal()).getMaxY();
                assertTrue(
                    chartBottom <= root.getLayoutBounds().getHeight()
                        || (details != null
                            && details.getContent().getLayoutBounds().getHeight()
                                > details.getViewportBounds().getHeight()),
                    "Chart outside the window without scrolling");
                return null;
              });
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
  }

  @Test
  void switchingAuctionDuringAsyncBidAndHistoryDoesNotCorruptTargetScreen() throws Exception {
    try (DelayedStubServer stub = new DelayedStubServer()) {
      JsonObject user = new JsonObject();
      user.addProperty("id", "b-1");
      user.addProperty("username", "bidder1");
      user.addProperty("role", "BIDDER");
      AuctionConnection conn = new AuctionConnection("127.0.0.1", stub.getPort());
      ClientSession.open(conn, user);

      Stage stage =
          fx(
              () -> {
                Stage s = new Stage();
                Parent root = FXMLLoader.load(App.class.getResource("main.fxml"));
                s.setScene(new Scene(root, 1040, 660));
                s.show();
                return s;
              });
      try {
        awaitFx(
            () ->
                stage.getScene().lookup("#table") instanceof TableView<?> tbl
                    && tbl.getItems().size() == 2);

        // Select RUNNING lot A, trigger async PLACE_BID + GET_HISTORY, then switch to OPEN lot B.
        fx(
            () -> {
              @SuppressWarnings("unchecked")
              TableView<AuctionViewModel> tbl =
                  (TableView<AuctionViewModel>) stage.getScene().lookup("#table");
              tbl.getSelectionModel().select(0);
              ((TextField) stage.getScene().lookup("#txtBidAmount")).setText("2500000");
              ((Button) stage.getScene().lookup("#btnPlaceBid")).fire();
              ((Button) stage.getScene().lookup("#btnLoadAllHistory")).fire();
              tbl.getSelectionModel().select(1);
              ((TextField) stage.getScene().lookup("#txtBidAmount")).setText("5550000");
              return null;
            });

        stub.awaitInFlightRequests();
        stub.releaseDelayedResponses();

        // A reply on the same socket arrives after both delayed callbacks were queued on FX.
        conn.request(MessageType.LIST_AUCTIONS, new JsonObject())
            .get(WAIT_SECONDS, TimeUnit.SECONDS);
        fx(
            () -> {
              @SuppressWarnings("unchecked")
              TableView<AuctionViewModel> tbl =
                  (TableView<AuctionViewModel>) stage.getScene().lookup("#table");
              assertEquals("auc-open", tbl.getSelectionModel().getSelectedItem().getId());
              assertTrue(
                  ((Button) stage.getScene().lookup("#btnPlaceBid")).isDisabled(),
                  "Không được bật lại nút đặt giá cho phiên OPEN khi PLACE_BID cũ trả về");
              assertEquals(
                  0,
                  chartPointCount(stage),
                  "Lịch sử của phiên cũ không được ghi đè biểu đồ của phiên đang chọn");
              assertEquals(
                  "5550000",
                  ((TextField) stage.getScene().lookup("#txtBidAmount")).getText(),
                  "Không được xóa ô nhập của phiên mới khi PLACE_BID của phiên cũ hoàn tất");
              return null;
            });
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

  private static final class DelayedStubServer implements AutoCloseable {
    private final ServerSocket serverSocket = new ServerSocket(0);
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final CountDownLatch delayedLatch = new CountDownLatch(1);
    private final CountDownLatch bothWritten = new CountDownLatch(2);
    private final CountDownLatch bothStarted = new CountDownLatch(2);

    DelayedStubServer() throws IOException {
      pool.submit(this::acceptLoop);
    }

    int getPort() {
      return serverSocket.getLocalPort();
    }

    void awaitInFlightRequests() throws InterruptedException {
      assertTrue(bothStarted.await(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    void releaseDelayedResponses() throws InterruptedException {
      delayedLatch.countDown();
      assertTrue(bothWritten.await(WAIT_SECONDS, TimeUnit.SECONDS));
    }

    private void acceptLoop() {
      while (!serverSocket.isClosed()) {
        try {
          Socket peer = serverSocket.accept();
          pool.submit(() -> handle(peer));
        } catch (IOException ignored) {
          return;
        }
      }
    }

    private void handle(Socket peer) {
      try (Socket s = peer;
          BufferedInputStream in = new BufferedInputStream(s.getInputStream());
          BufferedWriter out =
              new BufferedWriter(
                  new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
        String line;
        while ((line = JsonLines.read(in)) != null) {
          Message req = Message.fromJson(line);
          if (MessageType.PLACE_BID.equals(req.getType())
              || MessageType.GET_HISTORY.equals(req.getType())) {
            bothStarted.countDown();
            pool.submit(
                () -> {
                  try {
                    delayedLatch.await(WAIT_SECONDS, TimeUnit.SECONDS);
                    Message reply = respond(req);
                    synchronized (out) {
                      out.write(reply.toJson());
                      out.newLine();
                      out.flush();
                    }
                    bothWritten.countDown();
                  } catch (Exception ignored) {
                    // Closed during teardown.
                  }
                });
            continue;
          }
          Message reply = respond(req);
          synchronized (out) {
            out.write(reply.toJson());
            out.newLine();
            out.flush();
          }
        }
      } catch (IOException ignored) {
        // Socket closed.
      }
    }

    private static Message respond(Message req) {
      return switch (req.getType()) {
        case MessageType.LIST_AUCTIONS -> {
          JsonArray list = new JsonArray();
          list.add(lot("auc-running", "Phiên A đang chạy", "RUNNING", 2_000_000L));
          list.add(lot("auc-open", "Phiên B chưa mở", "OPEN", 5_000_000L));
          JsonObject res = new JsonObject();
          res.add("auctions", list);
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.SUBSCRIBE -> {
          String id = req.getPayload().get("auctionId").getAsString();
          JsonObject res = new JsonObject();
          res.add(
              "auction",
              lot(
                  id,
                  "auc-running".equals(id) ? "Phiên A đang chạy" : "Phiên B chưa mở",
                  "auc-running".equals(id) ? "RUNNING" : "OPEN",
                  "auc-running".equals(id) ? 2_000_000L : 5_000_000L));
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.PLACE_BID -> {
          JsonObject updated = lot("auc-running", "Phiên A đang chạy", "RUNNING", 2_500_000L);
          updated.addProperty("version", 2L);
          JsonObject res = new JsonObject();
          res.add("auction", updated);
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        case MessageType.GET_HISTORY -> {
          JsonObject bid = new JsonObject();
          bid.addProperty("bidderId", "b-1");
          bid.addProperty("bidder", "bidder1");
          bid.addProperty("amount", 2_500_000L);
          bid.addProperty("time", Instant.now().toString());
          JsonArray history = new JsonArray();
          history.add(bid);
          JsonObject res = new JsonObject();
          res.add("history", history);
          res.addProperty("nextOffset", -1);
          yield new Message(MessageType.RESULT, req.getRequestId(), res);
        }
        default -> new Message(MessageType.RESULT, req.getRequestId(), new JsonObject());
      };
    }

    private static JsonObject lot(String id, String name, String status, long price) {
      Instant start = Instant.now().plusSeconds(120);
      JsonObject obj = new JsonObject();
      obj.addProperty("id", id);
      obj.addProperty("version", 1L);
      obj.addProperty("name", name);
      obj.addProperty("description", "Mô tả");
      obj.addProperty("category", "ELECTRONICS");
      obj.addProperty("sellerId", "s-1");
      obj.addProperty("seller", "seller");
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
      serverSocket.close();
      pool.shutdownNow();
    }
  }
}
