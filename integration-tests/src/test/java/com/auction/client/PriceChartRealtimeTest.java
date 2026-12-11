package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.client.protocol.MessageType;
import com.auction.server.AuctionApplication;
import com.auction.server.dao.FileStore;
import com.auction.server.network.AuctionServer;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.control.Button;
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
          awaitFx(() -> chartPointCount(stage) == 3);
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
}
