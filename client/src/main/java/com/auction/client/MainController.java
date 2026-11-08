package com.auction.client;

import com.auction.common.model.AuctionStatus;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;

public class MainController {
    @FXML private TableView<AuctionViewModel> table; // khai báo thành phần giao diện
    @FXML private TableColumn<AuctionViewModel, String> itemNameColumn;
    @FXML private TableColumn<AuctionViewModel, Double> priceColumn;
    @FXML private TableColumn<AuctionViewModel, String> statusColumn;

    @FXML
    public void initialize() {
        itemNameColumn.setCellValueFactory(new PropertyValueFactory<>("itemName")); //setCellValueFactory(new PropertyValueFactory<>("...")) dùng để lk cột giao diện vs lớp dữ liệu
        priceColumn.setCellValueFactory(new PropertyValueFactory<>("currentHighestPrice")); // PropertyValueFactory tự động tìm phương thức trong ngoặc để lấy dữ liệu
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));
        ObservableList<AuctionViewModel> mockData = FXCollections.observableArrayList(
                new AuctionViewModel("Bức Tranh A", 3600000.0, AuctionStatus.RUNNING),
                new AuctionViewModel("Xe điện B", 5400000.0, AuctionStatus.OPEN)
        );
        //ObservableList là danh sách khi dữ liệu thay đổi thì TableView sẽ tự động cập nhật lại
        table.setItems(mockData);
    }
}
