package com.auction.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Launches the auction client at the login screen. */
public class App extends Application {
  @Override
  public void start(Stage primaryStage) throws Exception {
    FXMLLoader loader = new FXMLLoader(getClass().getResource("login.fxml"));
    Parent root = loader.load();
    primaryStage.setTitle("Online Auction System - Đăng nhập");
    primaryStage.setScene(new Scene(root, 400, 320));
    primaryStage.show();
  }

  public static void main(String[] args) {
    launch(args);
  }
}
