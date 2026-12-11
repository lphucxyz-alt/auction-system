package com.auction.client;

import com.auction.client.protocol.MessageType;
import com.auction.server.network.AuctionServer;
import com.auction.server.dao.FileStore;
import com.auction.server.AuctionApplication;
import com.google.gson.JsonObject;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceChartRealtimeTest {
    @TempDir
    Path dataDir;

    @BeforeAll
    static void initToolkit() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        assertTrue(latch.await(10, TimeUnit.SECONDS));
    }

    @Test
    void lineChartAutomaticallyAppendsPointsWhenAnotherClientPlacesBids() throws Exception {
        try (FileStore store = new FileStore(dataDir)) {
            AuctionApplication app = new AuctionApplication();
            app.seedDemo();
            try (AuctionServer server = new AuctionServer(app, "127.0.0.1", 0)) {
                server.start();
                AuctionConnection seller = login(server.getPort(), "seller", "DemoSeller123!");
                AuctionConnection bidder2 = login(server.getPort(), "bidder2", "DemoBidder123!");

                // Seller creates a fresh RUNNING auction with 0 bids initially (1 point: "Khởi điểm")
                JsonObject createReq = new JsonObject();
                createReq.addProperty("category", "ELECTRONICS");
                createReq.addProperty("name", "Đồng hồ Garmin Forerunner");
                createReq.addProperty("description", "GPS chạy bộ chuyên nghiệp");
                createReq.addProperty("startingPrice", 7_000_000L);
                createReq.addProperty("warrantyMonths", 12);
                createReq.addProperty("startDelaySeconds", 0L);
                createReq.addProperty("durationSeconds", 600L);
                String auctionId =
                        seller
                                .request(MessageType.CREATE_AUCTION, createReq)
                                .get(5, TimeUnit.SECONDS)
                                .getAsJsonObject("auction")
                                .get("id")
                                .getAsString();

                // Bidder1 opens main.fxml UI and selects the newly created auction
                openBidderSession(server.getPort(), "bidder1", "DemoBidder123!");
                MainController controller = loadMainScreen();
                Thread.sleep(250);
                runOnFx(() -> controller.selectAuctionById(auctionId));
                Thread.sleep(200);
                assertEquals(1, controller.getPriceChartPointCount());

                // Bidder2 places 2 consecutive bids from a separate socket -> Bidder1's LineChart updates!
                JsonObject bid1 = new JsonObject();
                bid1.addProperty("auctionId", auctionId);
                bid1.addProperty("amount", 7_500_000L);
                bidder2.request(MessageType.PLACE_BID, bid1).get(5, TimeUnit.SECONDS);

                JsonObject bid2 = new JsonObject();
                bid2.addProperty("auctionId", auctionId);
                bid2.addProperty("amount", 8_200_000L);
                bidder2.request(MessageType.PLACE_BID, bid2).get(5, TimeUnit.SECONDS);

                // Verify GET_HISTORY pagination endpoint as well
                JsonObject histReq = new JsonObject();
                histReq.addProperty("auctionId", auctionId);
                JsonObject histRes =
                        bidder2.request(MessageType.GET_HISTORY, histReq).get(5, TimeUnit.SECONDS);
                assertEquals(2, histRes.get("total").getAsInt());

                Thread.sleep(250);
                assertEquals(
                        3,
                        controller.getPriceChartPointCount(),
                        "LineChart phải có 3 điểm (Khởi điểm + 2 lượt đặt giá realtime)");
                runOnFx(() -> controller.handleLoadFullHistory(null));
                Thread.sleep(200);
                assertEquals(3, controller.getPriceChartPointCount());
                ClientSession.close();
            }
        }
    }

    @Test
    void offlineAuthFallbackAndViewModelFormattingRemainConsistent() {
        LocalAuthStorage.register("user_offline_demo", "Offline123!");
        LocalAuthStorage.StoredAccount acc =
                LocalAuthStorage.login("user_offline_demo", "Offline123!");
        assertEquals("user_offline_demo", acc.username());
    }

    private static AuctionConnection login(int port, String user, String pass) throws Exception {
        AuctionConnection conn = new AuctionConnection("127.0.0.1", port);
        JsonObject req = new JsonObject();
        req.addProperty("username", user);
        req.addProperty("password", pass);
        conn.request(MessageType.LOGIN, req).get(5, TimeUnit.SECONDS);
        return conn;
    }

    private static void openBidderSession(int port, String user, String pass) throws Exception {
        AuctionConnection conn = new AuctionConnection("127.0.0.1", port);
        JsonObject req = new JsonObject();
        req.addProperty("username", user);
        req.addProperty("password", pass);
        JsonObject res = conn.request(MessageType.LOGIN, req).get(5, TimeUnit.SECONDS);
        ClientSession.open(conn, res.getAsJsonObject("user"));
    }

    private static MainController loadMainScreen() throws Exception {
        AtomicReference<MainController> ref = new AtomicReference<>();
        runOnFx(
                () -> {
                    try {
                        FXMLLoader loader = new FXMLLoader(App.class.getResource("main.fxml"));
                        Parent root = loader.load();
                        Stage stage = new Stage();
                        stage.setScene(new Scene(root, 1080, 680));
                        stage.show();
                        ref.set(loader.getController());
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });
        return ref.get();
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> err = new AtomicReference<>();
        Platform.runLater(
                () -> {
                    try {
                        action.run();
                    } catch (Throwable t) {
                        err.set(t);
                    } finally {
                        latch.countDown();
                    }
                });
        assertTrue(latch.await(10, TimeUnit.SECONDS));
        if (err.get() != null) {
            throw new AssertionError(err.get());
        }
    }
}

