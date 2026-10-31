package com.auction.client;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import java.io.IOException;

public class LoginController {

    @FXML private TextField txtUsername; // @FXML dùng để liên kết đến ấy cái file .fxml ở phần resource ở dưới
    @FXML private PasswordField txtPassword; //TextField dùng để nhập tên tkh còn PasswordField kế thừa từ TextField nhưng ẩn kí tự thành dấu (.)

    @FXML
    private void handleLogin(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("main.fxml")); // Tìm đg dẫn. FXMLLoader dùng đọc file .fxml
            Parent mainRoot = loader.load();
            //loader.load() đọc file .fxml --> tạo ra mấy cái nút bấm, khung, ô đăng nhập,...
            //Parent là abstract class cha chứa tất cả các bố cục ( nút,khung,...)
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            //event.getSource() : tìm nguồn gây ra sự kiện (VD: A click vào button --> trả về button đó)
            stage.setScene(new Scene(mainRoot, 640, 400));
            stage.setTitle("Online Auction System - Danh sách đấu giá");
            stage.show();
        } catch (IOException e) {
            System.out.println("Error: "+e.getMessage());
        }
    }

    @FXML
    private void handleRegister(ActionEvent event) {
        System.out.println(); // Tuần 7 chỉ ms đến đăng nhập th
    }
}
