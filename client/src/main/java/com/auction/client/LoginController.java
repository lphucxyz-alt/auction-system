package com.auction.client;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;

public class LoginController {
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;

    @FXML
    private void handleLogin(ActionEvent event) {
        try {
            String user = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
            String fxml = user.equalsIgnoreCase("seller") ? "seller.fxml" : "main.fxml";
            String title = user.equalsIgnoreCase("seller")
                    ? "Online Auction System - Quản lý sản phẩm (Seller)"
                    : "Online Auction System - Danh sách đấu giá";
            Parent root = FXMLLoader.load(getClass().getResource(fxml));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 680, 440));
            stage.setTitle(title);
            stage.show();
        } catch (IOException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    @FXML
    private void handleRegister(ActionEvent event) {
        String user = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
        String pass = txtPassword.getText() != null ? txtPassword.getText() : "";
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Đăng ký tài khoản");
        alert.setHeaderText(null);
        if (user.isEmpty() || pass.length() < 6) {
            alert.setAlertType(Alert.AlertType.WARNING);
            alert.setContentText("Vui lòng nhập tên đăng nhập và mật khẩu từ 6 ký tự trở lên!");
        } else {
            alert.setContentText("Đăng ký thành công tài khoản: " + user + ". Bạn có thể bấm Đăng nhập!");
        }
        alert.showAndWait();
    }
}
