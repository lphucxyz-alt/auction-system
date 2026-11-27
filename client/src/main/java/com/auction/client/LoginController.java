package com.auction.client;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Role;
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
        String username = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
        String password = txtPassword.getText() != null ? txtPassword.getText() : "";

        try {
            LocalAuthStorage.StoredAccount user = LocalAuthStorage.login(username, password);

            String fxml = (user.role() == Role.SELLER) ? "seller.fxml" : "main.fxml";
            String title = (user.role() == Role.SELLER)
                    ? "Online Auction System - Quản lý sản phẩm (Seller)"
                    : "Online Auction System - Danh sách đấu giá (" + user.username() + ")";

            Parent root = FXMLLoader.load(getClass().getResource(fxml));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 680, 460));
            stage.setTitle(title);
            stage.show();
        } catch (AuthenticationException e) {
            showAlert(Alert.AlertType.ERROR, "Đăng nhập thất bại", e.getMessage());
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi giao diện", "Không thể tải màn hình: " + e.getMessage());
        }
    }

    @FXML
    private void handleRegister(ActionEvent event) {
        String username = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
        String password = txtPassword.getText() != null ? txtPassword.getText() : "";

        try {
            LocalAuthStorage.register(username, password);
            showAlert(Alert.AlertType.INFORMATION, "Đăng ký thành công",
                    "Đăng ký thành công tài khoản '" + username + "'. Bạn có thể dùng tài khoản này để đăng nhập ngay!");
        } catch (InvalidArgumentException e) {
            showAlert(Alert.AlertType.WARNING, "Đăng ký thất bại", e.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
