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
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.IOException;

public class SellerController {
    public static final int MAX_NAME_LENGTH = 120;
    public static final double MAX_VND_PRICE = 1_000_000_000_000_000.0; // 10^15 VND

    @FXML private TextField txtItemName;
    @FXML private TextField txtStartingPrice;
    @FXML private ComboBox<String> cbItemType;
    @FXML private TableView<AuctionViewModel> sellerTable;
    @FXML private TableColumn<AuctionViewModel, String> colName;
    @FXML private TableColumn<AuctionViewModel, Double> colPrice;
    @FXML private TableColumn<AuctionViewModel, String> colStatus;

    private final ObservableList<AuctionViewModel> sellerItems = FXCollections.observableArrayList(
            new AuctionViewModel("Laptop Gaming LOQ", 15000000.0, AuctionStatus.OPEN),
            new AuctionViewModel("Tranh Sơn Dầu Cổ Điển", 3600000.0, AuctionStatus.RUNNING)
    );

    @FXML
    public void initialize() {
        cbItemType.setItems(FXCollections.observableArrayList("Electronics", "Art", "Vehicle"));
        cbItemType.getSelectionModel().selectFirst();
        colName.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        colPrice.setCellValueFactory(new PropertyValueFactory<>("currentHighestPrice"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        sellerTable.setItems(sellerItems);
    }

    public static void validateInput(String name, String priceText) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Tên sản phẩm không được để trống!");
        }
        if (name.trim().length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Tên sản phẩm không được vượt quá " + MAX_NAME_LENGTH + " ký tự!");
        }
        if (priceText == null || priceText.trim().isEmpty()) {
            throw new IllegalArgumentException("Giá khởi điểm không được để trống!");
        }
        try {
            double price = Double.parseDouble(priceText.trim());
            if (price <= 0 || price > MAX_VND_PRICE) {
                throw new IllegalArgumentException("Giá khởi điểm phải từ 1 đến 1.000.000.000.000.000 VNĐ!");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Giá khởi điểm phải là một số hợp lệ!");
        }
    }

    @FXML
    private void handleAddItem(ActionEvent event) {
        String name = txtItemName.getText();
        String priceText = txtStartingPrice.getText();

        try {
            validateInput(name, priceText);
            double price = Double.parseDouble(priceText.trim());
            sellerItems.add(new AuctionViewModel(name.trim(), price, AuctionStatus.OPEN));
            txtItemName.clear();
            txtStartingPrice.clear();
            UiAlerts.show(Alert.AlertType.INFORMATION, "Thành công",
                    "Đã thêm sản phẩm '" + name.trim() + "' thành công!");
        } catch (IllegalArgumentException e) {
            UiAlerts.show(Alert.AlertType.WARNING, "Lỗi nhập liệu", e.getMessage());
        }
    }

    @FXML
    private void handleRemoveItem(ActionEvent event) {
        AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiAlerts.show(Alert.AlertType.WARNING, "Chưa chọn", "Vui lòng chọn một sản phẩm trong bảng để xóa!");
            return;
        }

        boolean confirmed = UiAlerts.confirm(((Node) event.getSource()).getScene().getWindow(),
                "Bạn có chắc chắn muốn xóa sản phẩm '" + selected.getItemName() + "'?");
        if (confirmed) {
            sellerItems.remove(selected);
            UiAlerts.show(Alert.AlertType.INFORMATION, "Đã xóa", "Đã xóa sản phẩm thành công!");
        }
    }

    @FXML
    private void handleBackToMain(ActionEvent event) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource("main.fxml"));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 640, 400));
            stage.setTitle("Online Auction System - Danh sách đấu giá");
            stage.show();
        } catch (IOException e) {
            UiAlerts.show(Alert.AlertType.ERROR, "Lỗi giao diện", "Không thể quay lại màn hình chính: " + e.getMessage());
        }
    }

    public ObservableList<AuctionViewModel> getSellerItems() {
        return sellerItems;
    }
}
