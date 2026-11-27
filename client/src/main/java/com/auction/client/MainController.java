package com.auction.client;

import com.auction.common.model.AuctionStatus;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

public class MainController {
    @FXML private TableView<AuctionViewModel> table;
    @FXML private TableColumn<AuctionViewModel, String> itemNameColumn;
    @FXML private TableColumn<AuctionViewModel, Double> priceColumn;
    @FXML private TableColumn<AuctionViewModel, AuctionStatus> statusColumn;
    @FXML private TextField txtBidAmount;
    @FXML private Label lblMessage;

    private final ObservableList<AuctionViewModel> auctionList = FXCollections.observableArrayList(
            new AuctionViewModel("Bức Tranh Sơn Mài Cổ", 3600000.0, AuctionStatus.RUNNING),
            new AuctionViewModel("Xe Máy Điện VinFast", 15400000.0, AuctionStatus.OPEN),
            new AuctionViewModel("Laptop Gaming Asus TUF", 21000000.0, AuctionStatus.RUNNING)
    );

    @FXML
    public void initialize() {
        itemNameColumn.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        priceColumn.setCellValueFactory(new PropertyValueFactory<>("currentHighestPrice"));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));

        table.setItems(auctionList);
        table.getSelectionModel().selectFirst();
    }

    @FXML
    private void handlePlaceBid(ActionEvent event) {
        AuctionViewModel selectedAuction = table.getSelectionModel().getSelectedItem();

        if (selectedAuction == null) {
            showAlert(Alert.AlertType.WARNING, "Chưa chọn phiên", "Vui lòng chọn một phiên đấu giá trong bảng!");
            return;
        }

        if (selectedAuction.getStatus() != AuctionStatus.RUNNING) {
            showAlert(Alert.AlertType.ERROR, "Phiên chưa bắt đầu hoặc đã đóng",
                    "Phiên đấu giá đang ở trạng thái " + selectedAuction.getStatus() + ". Chỉ được đặt giá khi RUNNING!");
            return;
        }

        String input = txtBidAmount.getText();
        if (input == null || input.trim().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Thiếu số tiền", "Vui lòng nhập mức giá bạn muốn đặt!");
            return;
        }

        try {
            double bidAmount = Double.parseDouble(input.trim());
            double currentPrice = selectedAuction.getCurrentHighestPrice();

            if (bidAmount <= currentPrice) {
                showAlert(Alert.AlertType.ERROR, "Giá đặt không hợp lệ",
                        "Giá đặt (" + String.format("%,.0f", bidAmount) + " VNĐ) phải lớn hơn hẳn giá hiện tại (" 
                        + String.format("%,.0f", currentPrice) + " VNĐ)!");
                return;
            }

            selectedAuction.setCurrentHighestPrice(bidAmount);
            table.refresh();
            txtBidAmount.clear();
            lblMessage.setText("Đặt giá thành công: " + String.format("%,.0f", bidAmount) + " VNĐ cho " + selectedAuction.getItemName());
            showAlert(Alert.AlertType.INFORMATION, "Thành công", 
                    "Bạn đã đặt giá thành công " + String.format("%,.0f", bidAmount) + " VNĐ!");

        } catch (NumberFormatException e) {
            showAlert(Alert.AlertType.ERROR, "Lỗi định dạng", "Vui lòng chỉ nhập số nguyên hoặc số thập phân hợp lệ!");
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
