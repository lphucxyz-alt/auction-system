package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.Role;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Headless JavaFX unit tests verifying FXML screens, ViewModels, and auth helpers. */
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
    System.clearProperty("auction.username");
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
  void localAuthStorageSupportsRegisterAndLoginValidation() {
    LocalAuthStorage.StoredAccount seller = LocalAuthStorage.login("seller", "123456");
    assertEquals(Role.SELLER, seller.role());

    LocalAuthStorage.StoredAccount admin = LocalAuthStorage.login("admin", "123456");
    assertEquals(Role.ADMIN, admin.role());

    String uniqueUser = "bidder_fx_" + System.nanoTime();
    LocalAuthStorage.register(uniqueUser, "secret12");
    LocalAuthStorage.StoredAccount registered = LocalAuthStorage.login(uniqueUser, "secret12");
    assertEquals(Role.BIDDER, registered.role());

    assertThrows(InvalidArgumentException.class, () -> LocalAuthStorage.register("  ", "123456"));
    assertThrows(InvalidArgumentException.class, () -> LocalAuthStorage.register("u2", "123"));
    assertThrows(
        InvalidArgumentException.class, () -> LocalAuthStorage.register(uniqueUser, "123456"));
    assertThrows(
        AuthenticationException.class, () -> LocalAuthStorage.login("seller", "wrongpass"));
    assertThrows(AuthenticationException.class, () -> LocalAuthStorage.login("", "123456"));
  }

  @Test
  void sellerInputValidationRejectsOutOfBoundsValues() {
    SellerController.validateInput("Laptop Dell", "15000000");

    assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput(" ", "1000"));
    assertThrows(
        IllegalArgumentException.class,
        () -> SellerController.validateInput("a".repeat(121), "1000"));
    assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Item", ""));
    assertThrows(IllegalArgumentException.class, () -> SellerController.validateInput("Item", "0"));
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
  void allFourFxmlScreensLoadSafelyWithoutMockRowsWhenDisconnected() throws Exception {
    ClientSession.close();

    LoginController loginController = loadFxml("login.fxml", 440, 380);
    assertNotNull(loginController);

    MainController mainController = loadFxml("main.fxml", 960, 600);
    assertNotNull(mainController);

    SellerController sellerController = loadFxml("seller.fxml", 960, 620);
    assertNotNull(sellerController);
    assertTrue(sellerController.getSellerItems().isEmpty());

    AdminController adminController = loadFxml("admin.fxml", 980, 620);
    assertNotNull(adminController);
    assertTrue(adminController.getAllAuctions().isEmpty());
    assertTrue(adminController.getUsers().isEmpty());
  }

  @Test
  void loginScreenPrefillsPresetUsernameAndShowsSessionNotice() throws Exception {
    System.setProperty("auction.username", "bidder2");
    runOnFx(
        () -> {
          FXMLLoader loader = new FXMLLoader(App.class.getResource("login.fxml"));
          Parent root = loader.load();
          Stage stage = new Stage();
          stage.setScene(new Scene(root, 440, 380));
          stage.show();

          assertEquals("bidder2", ((TextField) stage.getScene().lookup("#txtUsername")).getText());
          LoginController controller = loader.getController();
          controller.showSessionNotice("Phiên đã đăng nhập từ thiết bị khác");
          assertEquals(
              "Phiên đã đăng nhập từ thiết bị khác",
              ((Label) stage.getScene().lookup("#lblStatus")).getText());
          stage.close();
          return null;
        });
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
