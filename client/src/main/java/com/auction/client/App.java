package com.auction.client;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class App extends Application {
  public static class AuctionViewModel {
    private String itemName;
    private double currentHighestPrice;
    private String status;

    public AuctionViewModel(String itemName, double currentHighestPrice, String status) {
      this.itemName = itemName;
      this.currentHighestPrice = currentHighestPrice;
      this.status = status;
    }
    public String getItemName(){
      return itemName;
    }
    public double getCurrentHighestPrice(){
      return currentHighestPrice;
    }
    public String getStatus(){
      return status;
    }
  }

  @Override
  public void start(Stage primarystage) {
    Label label = new Label("Online Auction System - Client");
    TableView<AuctionViewModel> table = new TableView<>();
    TableColumn<AuctionViewModel,String> Item1 = new TableColumn<>("Tên sản phẩm");
    Item1.setCellValueFactory(new PropertyValueFactory<>("itemName"));
    TableColumn<AuctionViewModel,Double> Price1 = new TableColumn<>("Giá sản phẩm");
    Price1.setCellValueFactory(new PropertyValueFactory<>("currentHighestPrice"));
    TableColumn<AuctionViewModel,String> Status1 = new TableColumn<>("Trạng thái sản phẩm");
    Status1.setCellValueFactory(new PropertyValueFactory<>("status"));
    table.getColumns().addAll(Item1,Price1,Status1);
    ObservableList<AuctionViewModel> mockData = FXCollections.observableArrayList(
            new AuctionViewModel("Bức Tranh A",36000000,"Đang diễn ra"),new AuctionViewModel("Xe điện B",63000000,"Chuẩn bị bắt đầu"),new AuctionViewModel("Latop Văn Phòng",6300000,"Đang diễn ra")
    );
    table.setItems(mockData);
    VBox vbox = new VBox(10);
    vbox.setPadding(new Insets(15));
    vbox.getChildren().addAll(label,table);
    primarystage.setScene(new Scene(vbox, 640, 400));
    primarystage.setTitle("Auction Client");
    primarystage.show();
  }

  public static void main(String[] args) {
    launch(args);
  }
}
