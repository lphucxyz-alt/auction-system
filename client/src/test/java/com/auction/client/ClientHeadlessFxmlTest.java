package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.model.AuctionStatus;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Headless JavaFX unit tests verifying FXML screens, chart node, and ViewModels. */
class ClientHeadlessFxmlTest {
  private static final int FX_WAIT_SECONDS = 10;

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
    assertTrue(ready.await(FX_WAIT_SECONDS, TimeUnit.SECONDS));
  }

  @AfterEach
  void cleanupSession() {
    ClientSession.close();
  }

  private static <T> T runOnFx(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    Platform.runLater(future);
    return future.get(FX_WAIT_SECONDS, TimeUnit.SECONDS);
  }

  @Test
  void auctionViewModelExposesObservableProperties() {
    AuctionViewModel vm = new AuctionViewModel("MacBook Pro", 25_000_000.0, AuctionStatus.OPEN);
    assertEquals("MacBook Pro", vm.getItemName());
    assertEquals("MacBook Pro", vm.itemNameProperty().get());
    assertEquals(25_000_000.0, vm.getCurrentHighestPrice());
    assertEquals(AuctionStatus.OPEN, vm.getStatus());
    assertEquals(AuctionStatus.OPEN, vm.statusProperty().get());

    vm.setCurrentHighestPrice(26_500_000.0);
    assertEquals(26_500_000.0, vm.currentHighestPriceProperty().get());
  }

  @Test
  void sellerInputValidationRejectsOutOfBoundsValues() {
    SellerController.validateInput("Laptop Dell", "15000000");

    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput(" ", "1000"));
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateInput("a".repeat(121), "1000"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Item", ""));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Item", "0"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Item", "99.5"));
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateInput("Item", "1000000000000000"));
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateInput("Item", "1000000000000001"));
    assertThrows(
        IllegalArgumentException.class, () -> SellerController.validateInput("Item", "abc"));
  }

  @Test
  void allFourFxmlScreensLoadSafelyWithPriceChartWhenDisconnected() throws Exception {
    ClientSession.close();

    LoginController loginController = loadFxml("login.fxml", 440, 380);
    assertNotNull(loginController);

    Boolean hasChart =
        runOnFx(
            () -> {
              FXMLLoader loader = new FXMLLoader(App.class.getResource("main.fxml"));
              Parent root = loader.load();
              Stage stage = new Stage();
              stage.setScene(new Scene(root, 1080, 700));
              stage.show();
              boolean found = stage.getScene().lookup("#priceChart") instanceof LineChart<?, ?>;
              stage.close();
              return found;
            });
    assertTrue(hasChart);

    SellerController sellerController = loadFxml("seller.fxml", 960, 620);
    assertNotNull(sellerController);
    assertTrue(sellerController.getSellerItems().isEmpty());

    AdminController adminController = loadFxml("admin.fxml", 960, 620);
    assertNotNull(adminController);
    assertTrue(adminController.getAllAuctions().isEmpty());
    assertTrue(adminController.getUsers().isEmpty());
  }

  private static <T> T loadFxml(String name, double width, double height) throws Exception {
    return runOnFx(
        () -> {
          FXMLLoader loader = new FXMLLoader(App.class.getResource(name));
          Parent root = loader.load();
          Stage stage = new Stage();
          stage.setScene(new Scene(root, width, height));
          stage.show();
          T controller = loader.getController();
          stage.close();
          return controller;
        });
  }
}
