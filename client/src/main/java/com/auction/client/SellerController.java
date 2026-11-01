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
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.io.IOException;

public class SellerController {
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

    @FXML
    private void handleAddItem(ActionEvent event) {
        String name = txtItemName.getText();
        String priceText = txtStartingPrice.getText();
        if (name == null || name.isBlank() || priceText == null || priceText.isBlank()) {
            return;
        }
        try {
            double price = Double.parseDouble(priceText.trim());
            if (price >= 0) {
                sellerItems.add(new AuctionViewModel(name.trim(), price, AuctionStatus.OPEN));
                txtItemName.clear();
                txtStartingPrice.clear();
            }
        } catch (NumberFormatException ignored) {
        }
    }

    @FXML
    private void handleRemoveItem(ActionEvent event) {
        AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            sellerItems.remove(selected);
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
            System.err.println("Error: " + e.getMessage());
        }
    }
}
