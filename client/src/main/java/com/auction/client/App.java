package com.auction.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** JavaFX entry point for the Online Auction desktop client. */
public class App extends Application {
  @Override
  public void start(Stage primaryStage) throws Exception {
    FXMLLoader loader = new FXMLLoader(getClass().getResource("login.fxml"));
    Parent root = loader.load();
    String presetUser = System.getProperty("auction.username", "").trim();
    String title =
        presetUser.isEmpty()
            ? "Online Auction System - Đăng nhập"
            : "Online Auction System - " + presetUser;
    primaryStage.setTitle(title);
    primaryStage.setScene(new Scene(root, 440, 380));
    primaryStage.show();
  }

  /** Launches the JavaFX desktop client. */
  public static void main(String[] args) {
    launch(args);
  }
}
