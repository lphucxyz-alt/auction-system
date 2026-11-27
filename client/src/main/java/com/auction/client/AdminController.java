package com.auction.client;

import com.auction.common.model.AuctionStatus;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.IOException;

public class AdminController {
    @FXML private Label lblAdminStatus;
    @FXML private TableView<AuctionViewModel> adminTable;
    @FXML private TableColumn<AuctionViewModel, String> colItemName;
    @FXML private TableColumn<AuctionViewModel, Double> colCurrentPrice;
    @FXML private TableColumn<AuctionViewModel, AuctionStatus> colStatus;

    private final ObservableList<AuctionViewModel> allAuctions = FXCollections.observableArrayList(
            new AuctionViewModel("Bức Tranh Sơn Mài Cổ", 3600000.0, AuctionStatus.RUNNING),
            new AuctionViewModel("Xe Máy Điện VinFast", 15400000.0, AuctionStatus.OPEN),
            new AuctionViewModel("Laptop Gaming Asus TUF", 21000000.0, AuctionStatus.RUNNING)
    );

    @FXML
    public void initialize() {
        colItemName.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        colCurrentPrice.setCellValueFactory(new PropertyValueFactory<>("currentHighestPrice"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        adminTable.setItems(allAuctions);
    }

    @FXML
    private void handleRefresh(ActionEvent event) {
        adminTable.refresh();
        UiAlerts.show(Alert.AlertType.INFORMATION, "Làm mới", "Đã cập nhật danh sách phiên đấu giá!");
    }

    @FXML
    private void handleCancelAuction(ActionEvent event) {
        AuctionViewModel selected = adminTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiAlerts.show(Alert.AlertType.WARNING, "Chưa chọn phiên", "Vui lòng chọn một phiên đấu giá trong bảng!");
            return;
        }

        boolean confirmed = UiAlerts.confirm(((Node) event.getSource()).getScene().getWindow(),
                "Bạn có chắc chắn muốn hủy phiên: " + selected.getItemName() + "?");
        if (confirmed) {
            allAuctions.remove(selected);
            UiAlerts.show(Alert.AlertType.INFORMATION, "Thành công", "Đã hủy phiên đấu giá thành công.");
        }
    }

    @FXML
    private void handleBack(ActionEvent event) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource("login.fxml"));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 400, 320));
            stage.setTitle("Online Auction System - Đăng nhập");
            stage.show();
        } catch (IOException e) {
            UiAlerts.show(Alert.AlertType.ERROR, "Lỗi điều hướng", "Không thể quay lại màn hình đăng nhập: " + e.getMessage());
        }
    }

    public ObservableList<AuctionViewModel> getAllAuctions() {
        return allAuctions;
    }
}
