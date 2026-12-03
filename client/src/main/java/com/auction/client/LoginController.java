package com.auction.client;

import com.auction.client.protocol.MessageType;
import com.auction.common.model.Role;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

/** Controller handling asynchronous Socket login/registration and 3-role navigation. */
public class LoginController {
    @FXML private TextField txtUsername;
    @FXML private PasswordField txtPassword;
    @FXML private ComboBox<Role> cbRole;
    @FXML private Button btnLogin;
    @FXML private Button btnRegister;
    @FXML private Label lblServerInfo;
    @FXML private Label lblStatus;

    private String host() {
        return System.getProperty("auction.host", "127.0.0.1");
    }

    private int port() {
        return Integer.getInteger("auction.port", 5000);
    }

    /** Initializes role selector and server endpoint indicator. */
    @FXML
    public void initialize() {
        cbRole.setItems(FXCollections.observableArrayList(Role.BIDDER, Role.SELLER));
        cbRole.getSelectionModel().selectFirst();
        lblServerInfo.setText("Máy chủ Socket: " + host() + ":" + port());
    }

    @FXML
    private void handleLogin(ActionEvent event) {
        String username = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
        String password = txtPassword.getText() != null ? txtPassword.getText() : "";
        if (username.isEmpty() || password.isEmpty()) {
            setStatus("Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu!", true);
            return;
        }

        setBusy(true);
        setStatus("Đang kết nối máy chủ...", false);
        Stage stage = (Stage) btnLogin.getScene().getWindow();

        CompletableFuture.supplyAsync(
                        () -> {
                            try {
                                AuctionConnection conn = new AuctionConnection(host(), port());
                                try {
                                    JsonObject payload = new JsonObject();
                                    payload.addProperty("username", username);
                                    payload.addProperty("password", password);
                                    JsonObject res = conn.request(MessageType.LOGIN, payload).join();
                                    ClientSession.open(conn, res.getAsJsonObject("user"));
                                    return ClientSession.role();
                                } catch (RuntimeException e) {
                                    conn.close();
                                    throw e;
                                }
                            } catch (IOException e) {
                                throw new CompletionException(e);
                            }
                        })
                .whenComplete(
                        (role, error) ->
                                Platform.runLater(
                                        () -> {
                                            setBusy(false);
                                            if (error != null) {
                                                setStatus(extractMessage(error), true);
                                                return;
                                            }
                                            navigateByRole(stage, role);
                                        }));
    }

    @FXML
    private void handleRegister(ActionEvent event) {
        String username = txtUsername.getText() != null ? txtUsername.getText().trim() : "";
        String password = txtPassword.getText() != null ? txtPassword.getText() : "";
        Role selectedRole = cbRole.getValue() != null ? cbRole.getValue() : Role.BIDDER;
        if (username.isEmpty() || password.isEmpty()) {
            setStatus("Vui lòng nhập tài khoản và mật khẩu để đăng ký!", true);
            return;
        }

        setBusy(true);
        setStatus("Đang gửi yêu cầu đăng ký...", false);

        CompletableFuture.runAsync(
                        () -> {
                            try (AuctionConnection conn = new AuctionConnection(host(), port())) {
                                JsonObject payload = new JsonObject();
                                payload.addProperty("username", username);
                                payload.addProperty("password", password);
                                payload.addProperty("role", selectedRole.name());
                                conn.request(MessageType.REGISTER, payload).join();
                            } catch (IOException e) {
                                throw new CompletionException(e);
                            }
                        })
                .whenComplete(
                        (ignored, error) ->
                                Platform.runLater(
                                        () -> {
                                            setBusy(false);
                                            if (error != null) {
                                                setStatus(extractMessage(error), true);
                                                return;
                                            }
                                            setStatus("Đăng ký thành công! Bạn có thể bấm Đăng nhập ngay.", false);
                                            UiAlerts.show(
                                                    Alert.AlertType.INFORMATION,
                                                    "Đăng ký thành công",
                                                    "Đã tạo tài khoản '"
                                                            + username
                                                            + "' ("
                                                            + selectedRole
                                                            + "). Bạn có thể đăng nhập ngay!");
                                        }));
    }

    private void navigateByRole(Stage stage, Role role) {
        String fxml =
                switch (role) {
                    case SELLER -> "seller.fxml";
                    case ADMIN -> "admin.fxml";
                    case BIDDER -> "main.fxml";
                };
        String title =
                switch (role) {
                    case SELLER ->
                            "Online Auction System - Quản lý sản phẩm (" + ClientSession.username() + ")";
                    case ADMIN ->
                            "Online Auction System - Bảng điều khiển Admin (" + ClientSession.username() + ")";
                    case BIDDER ->
                            "Online Auction System - Sàn đấu giá (" + ClientSession.username() + ")";
                };
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxml));
            stage.setScene(new Scene(root, 880, 560));
            stage.setTitle(title);
            stage.show();
        } catch (IOException e) {
            setStatus("Không thể tải màn hình " + fxml + ": " + e.getMessage(), true);
        }
    }

    private void setBusy(boolean busy) {
        btnLogin.setDisable(busy);
        btnRegister.setDisable(busy);
    }

    private void setStatus(String message, boolean isError) {
        lblStatus.setStyle(isError ? "-fx-text-fill: #d32f2f;" : "-fx-text-fill: #2e7d32;");
        lblStatus.setText(message);
    }

    static String extractMessage(Throwable error) {
        Throwable cause = error;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof AuctionConnection.RemoteException remote) {
            return remote.getMessage();
        }
        if (cause instanceof IOException) {
            return "Không kết nối được tới máy chủ (" + cause.getMessage() + ")";
        }
        return cause.getMessage() != null ? cause.getMessage() : "Lỗi không xác định";
    }
}

