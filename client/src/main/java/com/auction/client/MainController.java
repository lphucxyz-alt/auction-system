package com.auction.client;

import com.auction.client.protocol.Message;
import com.auction.client.protocol.MessageType;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.Role;
import com.auction.common.util.Money;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

public class MainController {
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter CHART_TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    @FXML private TableView<AuctionViewModel> table;
    @FXML private TableColumn<AuctionViewModel, String> itemNameColumn;
    @FXML private TableColumn<AuctionViewModel, String> priceColumn;
    @FXML private TableColumn<AuctionViewModel, AuctionStatus> statusColumn;
    @FXML private TableColumn<AuctionViewModel, String> leaderColumn;

    @FXML private Label lblDetailCategory;
    @FXML private Label lblDetailTitle;
    @FXML private Label lblDetailDesc;
    @FXML private Label lblDetailPrice;
    @FXML private Label lblDetailLeader;
    @FXML private Label lblCountdown;
    @FXML private HBox boxBidControls;
    @FXML private TextField txtBidAmount;
    @FXML private Button btnPlaceBid;
    @FXML private Button btnPayWinner;

    @FXML private LineChart<String, Number> priceChart;
    @FXML private TableView<JsonObject> historyTable;
    @FXML private TableColumn<JsonObject, String> colBidUser;
    @FXML private TableColumn<JsonObject, String> colBidAmount;
    @FXML private TableColumn<JsonObject, String> colBidTime;

    @FXML private Label lblMessage;
    @FXML private Label lblUserBadge;
    @FXML private Button btnRoleWorkspace;

    private final ObservableList<AuctionViewModel> auctionList = FXCollections.observableArrayList();
    private final ObservableList<JsonObject> historyRows = FXCollections.observableArrayList();
    private String subscribedAuctionId;
    private Timeline countdownTimer;

    /** Binds table columns, chart, Socket push listener, and loads live auctions. */
    @FXML
    public void initialize() {
        itemNameColumn.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        priceColumn.setCellValueFactory(
                cell -> new ReadOnlyStringWrapper(cell.getValue().getFormattedPrice()));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));
        leaderColumn.setCellValueFactory(
                cell -> {
                    String leader = cell.getValue().getLeaderName();
                    return new ReadOnlyStringWrapper(leader.isEmpty() ? "—" : leader);
                });
        table.setItems(auctionList);

        colBidUser.setCellValueFactory(
                c -> new ReadOnlyStringWrapper(c.getValue().get("bidder").getAsString()));
        colBidAmount.setCellValueFactory(
                c ->
                        new ReadOnlyStringWrapper(
                                AuctionViewModel.formatVnd(c.getValue().get("amount").getAsLong())));
        colBidTime.setCellValueFactory(
                c ->
                        new ReadOnlyStringWrapper(
                                formatInstant(c.getValue().get("time").getAsString())));
        historyTable.setItems(historyRows);

        Role role = ClientSession.role();
        lblUserBadge.setText(ClientSession.username() + " [" + role + "]");
        if (role == Role.SELLER || role == Role.ADMIN) {
            btnRoleWorkspace.setVisible(true);
            btnRoleWorkspace.setManaged(true);
            btnRoleWorkspace.setText(role == Role.SELLER ? "Màn hình Seller" : "Bảng Admin");
        }

        table
                .getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, oldSel, newSel) -> onSelectAuction(newSel));

        AuctionConnection conn = ClientSession.connection();
        if (conn != null) {
            conn.onEvent(msg -> Platform.runLater(() -> handleServerEvent(msg)));
            conn.onDisconnect(
                    err ->
                            Platform.runLater(
                                    () ->
                                            returnToLoginOnSessionLoss(
                                                    "Mất kết nối tới máy chủ: " + LoginController.extractMessage(err))));
            loadAuctionsFromServer();
        }

        countdownTimer =
                new Timeline(
                        new KeyFrame(javafx.util.Duration.seconds(1), e -> refreshCountdownLabel()));
        countdownTimer.setCycleCount(Animation.INDEFINITE);
        countdownTimer.play();
    }

    private void onSelectAuction(AuctionViewModel selected) {
        renderDetail(selected);
        AuctionConnection conn = ClientSession.connection();
        if (conn == null || selected == null || selected.getId().isEmpty()) {
            return;
        }
        if (subscribedAuctionId != null && !subscribedAuctionId.equals(selected.getId())) {
            JsonObject unsub = new JsonObject();
            unsub.addProperty("auctionId", subscribedAuctionId);
            conn.request(MessageType.UNSUBSCRIBE, unsub);
        }
        subscribedAuctionId = selected.getId();
        JsonObject sub = new JsonObject();
        sub.addProperty("auctionId", subscribedAuctionId);
        conn.request(MessageType.SUBSCRIBE, sub)
                .whenComplete(
                        (res, err) -> {
                            if (err == null && res != null && res.has("auction")) {
                                Platform.runLater(() -> mergeSnapshot(res.getAsJsonObject("auction")));
                            }
                        });
    }

    private void handleServerEvent(Message msg) {
        JsonObject payload = msg.getPayload();
        switch (msg.getType()) {
            case MessageType.NEW_BID,
                 MessageType.AUCTION_UPDATED,
                 MessageType.AUCTION_FINISHED -> {
                if (payload.has("auction")) {
                    JsonObject snap = payload.getAsJsonObject("auction");
                    mergeSnapshot(snap);
                    if (MessageType.NEW_BID.equals(msg.getType())) {
                        lblMessage.setText(
                                "Giá mới & biểu đồ cập nhật cho '"
                                        + snap.get("name").getAsString()
                                        + "': "
                                        + AuctionViewModel.formatVnd(snap.get("currentPrice").getAsLong()));
                    } else if (MessageType.AUCTION_FINISHED.equals(msg.getType())) {
                        String winner = snap.get("winner").getAsString();
                        lblMessage.setText(
                                "Phiên '"
                                        + snap.get("name").getAsString()
                                        + "' đã kết thúc! "
                                        + (winner.isEmpty() ? "Không có người đặt giá." : "Người thắng: " + winner));
                    }
                }
            }
            case MessageType.AUCTION_DELETED -> {
                if (payload.has("deletedId")) {
                    String deletedId = payload.get("deletedId").getAsString();
                    auctionList.removeIf(vm -> deletedId.equals(vm.getId()));
                    renderDetail(table.getSelectionModel().getSelectedItem());
                }
            }
            case MessageType.KICKED_OUT -> {
                String reason =
                        payload.has("message")
                                ? payload.get("message").getAsString()
                                : "Tài khoản đã đăng nhập ở thiết bị khác.";
                returnToLoginOnSessionLoss(reason);
            }
            default -> {
                // Unhandled event type ignored safely.
            }
        }
    }

    private void mergeSnapshot(JsonObject snapshot) {
        String id = snapshot.get("id").getAsString();
        long incomingVersion = snapshot.has("version") ? snapshot.get("version").getAsLong() : 0L;
        AuctionViewModel target = null;
        for (AuctionViewModel vm : auctionList) {
            if (id.equals(vm.getId())) {
                target = vm;
                break;
            }
        }
        if (target == null) {
            AuctionViewModel created = AuctionViewModel.fromJson(snapshot);
            auctionList.add(created);
            if (table.getSelectionModel().getSelectedItem() == null) {
                table.getSelectionModel().select(created);
            }
            return;
        }
        if (incomingVersion < target.getVersion()) {
            return;
        }
        target.applyJson(snapshot);
        table.refresh();
        AuctionViewModel selected = table.getSelectionModel().getSelectedItem();
        if (selected != null && id.equals(selected.getId())) {
            renderDetail(target);
        }
    }

    private void renderDetail(AuctionViewModel vm) {
        boolean canBidRole = ClientSession.role() == Role.BIDDER;
        boxBidControls.setVisible(canBidRole);
        boxBidControls.setManaged(canBidRole);
        boolean canPay =
                vm != null
                        && vm.getStatus() == AuctionStatus.FINISHED
                        && !vm.getWinnerId().isEmpty()
                        && vm.getWinnerId().equals(ClientSession.userId());
        btnPayWinner.setVisible(canPay);
        btnPayWinner.setManaged(canPay);
        if (vm == null) {
            lblDetailCategory.setText("CHI TIẾT PHIÊN");
            lblDetailTitle.setText("Chọn một phiên đấu giá bên trái");
            lblDetailDesc.setText("");
            lblDetailPrice.setText("— VNĐ");
            lblDetailLeader.setText("");
            lblCountdown.setText("");
            historyRows.clear();
            priceChart.getData().clear();
            btnPlaceBid.setDisable(true);
            return;
        }

        lblDetailCategory.setText(vm.getCategory() + " • " + vm.getStatus());
        lblDetailTitle.setText(vm.getItemName());
        JsonObject raw = vm.getRawJson();
        String itemInfo =
                raw != null && raw.has("itemInfo") ? raw.get("itemInfo").getAsString() : vm.getCategory();
        lblDetailDesc.setText(
                vm.getDescription()
                        + "\n"
                        + itemInfo
                        + " | Người bán: "
                        + (vm.getSellerName().isEmpty() ? "—" : vm.getSellerName()));
        lblDetailPrice.setText(vm.getFormattedPrice());

        if (vm.getStatus() == AuctionStatus.FINISHED || vm.getStatus() == AuctionStatus.PAID) {
            lblDetailLeader.setText(
                    vm.getWinnerName().isEmpty()
                            ? "Kết quả: Không có người thắng"
                            : "Người thắng cuộc: " + vm.getWinnerName());
        } else {
            lblDetailLeader.setText(
                    vm.getLeaderName().isEmpty()
                            ? "Chưa có lượt đặt giá nào"
                            : "Đang dẫn đầu: " + vm.getLeaderName());
        }
        btnPlaceBid.setDisable(vm.getStatus() != AuctionStatus.RUNNING);

        List<JsonObject> chronologicalBids = new ArrayList<>();
        if (raw != null && raw.has("history")) {
            for (JsonElement elem : raw.getAsJsonArray("history")) {
                chronologicalBids.add(elem.getAsJsonObject());
            }
        }
        renderPriceChart(vm, chronologicalBids);

        List<JsonObject> latestFirst = new ArrayList<>(chronologicalBids);
        Collections.reverse(latestFirst);
        historyRows.setAll(latestFirst);
        refreshCountdownLabel();
    }

    /** Builds a chronological XYChart series starting at startingPrice through every accepted bid. */
    public static XYChart.Series<String, Number> buildPriceSeries(
            AuctionViewModel vm, List<JsonObject> chronologicalBids) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.getData().add(new XYChart.Data<>("Khởi điểm", vm.getStartingPriceVnd()));
        int step = 0;
        for (JsonObject bid : chronologicalBids) {
            step++;
            String label = "#" + step + " " + formatChartTime(bid.get("time").getAsString());
            series.getData().add(new XYChart.Data<>(label, bid.get("amount").getAsLong()));
        }
        return series;
    }

    private void renderPriceChart(AuctionViewModel vm, List<JsonObject> chronologicalBids) {
        XYChart.Series<String, Number> series = buildPriceSeries(vm, chronologicalBids);
        priceChart.getData().setAll(List.of(series));
    }

    /** Returns the number of plotted points on the realtime price curve for automated tests. */
    public int getPriceChartPointCount() {
        if (priceChart == null || priceChart.getData().isEmpty()) {
            return 0;
        }
        return priceChart.getData().get(0).getData().size();
    }

    /** Selects an auction row by ID programmatically (used by UI tests and deep links). */
    public void selectAuctionById(String auctionId) {
        for (AuctionViewModel vm : auctionList) {
            if (auctionId.equals(vm.getId())) {
                table.getSelectionModel().select(vm);
                return;
            }
        }
    }

    private void refreshCountdownLabel() {
        AuctionViewModel vm = table.getSelectionModel().getSelectedItem();
        if (vm == null || vm.getEndTime().isEmpty()) {
            lblCountdown.setText("");
            return;
        }
        try {
            Instant start = Instant.parse(vm.getStartTime());
            Instant end = Instant.parse(vm.getEndTime());
            Instant now = Instant.now();
            if (vm.getStatus() == AuctionStatus.OPEN) {
                long waitSec = Math.max(0L, Duration.between(now, start).getSeconds());
                lblCountdown.setText("Chưa mở • Sẽ bắt đầu sau " + waitSec + " giây");
            } else if (vm.getStatus() == AuctionStatus.RUNNING) {
                long leftSec = Math.max(0L, Duration.between(now, end).getSeconds());
                lblCountdown.setText(
                        "Thời gian còn lại: " + (leftSec / 60) + " phút " + (leftSec % 60) + " giây");
            } else {
                lblCountdown.setText("Trạng thái phiên: " + vm.getStatus());
            }
        } catch (RuntimeException ignored) {
            lblCountdown.setText("");
        }
    }

    private void loadAuctionsFromServer() {
        AuctionConnection conn = ClientSession.connection();
        if (conn == null) {
            return;
        }
        conn.request(MessageType.LIST_AUCTIONS, new JsonObject())
                .whenComplete(
                        (res, error) ->
                                Platform.runLater(
                                        () -> {
                                            if (error != null) {
                                                lblMessage.setText(
                                                        "Lỗi tải danh sách: " + LoginController.extractMessage(error));
                                                return;
                                            }
                                            String keepId =
                                                    table.getSelectionModel().getSelectedItem() != null
                                                            ? table.getSelectionModel().getSelectedItem().getId()
                                                            : null;
                                            JsonArray array = res.getAsJsonArray("auctions");
                                            auctionList.clear();
                                            AuctionViewModel toSelect = null;
                                            for (JsonElement elem : array) {
                                                AuctionViewModel vm = AuctionViewModel.fromJson(elem.getAsJsonObject());
                                                auctionList.add(vm);
                                                if (keepId != null && keepId.equals(vm.getId())) {
                                                    toSelect = vm;
                                                }
                                            }
                                            if (toSelect != null) {
                                                table.getSelectionModel().select(toSelect);
                                            } else if (!auctionList.isEmpty()) {
                                                table.getSelectionModel().selectFirst();
                                            }
                                        }));
    }

    @FXML
    void handleLoadFullHistory(ActionEvent event) {
        AuctionViewModel selected = table.getSelectionModel().getSelectedItem();
        AuctionConnection conn = ClientSession.connection();
        if (selected == null || conn == null) {
            return;
        }
        long expectedVersion = selected.getVersion();
        JsonObject req = new JsonObject();
        req.addProperty("auctionId", selected.getId());
        req.addProperty("offset", 0);
        conn.request(MessageType.GET_HISTORY, req)
                .whenComplete(
                        (res, err) ->
                                Platform.runLater(
                                        () -> {
                                            if (err != null || selected.getVersion() != expectedVersion) {
                                                return;
                                            }
                                            List<JsonObject> all = new ArrayList<>();
                                            for (JsonElement el : res.getAsJsonArray("history")) {
                                                all.add(el.getAsJsonObject());
                                            }
                                            renderPriceChart(selected, all);
                                            List<JsonObject> reversed = new ArrayList<>(all);
                                            Collections.reverse(reversed);
                                            historyRows.setAll(reversed);
                                        }));
    }

    @FXML
    private void handleRefresh(ActionEvent event) {
        loadAuctionsFromServer();
    }

    @FXML
    private void handlePlaceBid(ActionEvent event) {
        AuctionViewModel selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiAlerts.show(Alert.AlertType.WARNING, "Chưa chọn phiên", "Vui lòng chọn một phiên đấu giá!");
            return;
        }
        long amount;
        try {
            amount = Money.parseVnd(txtBidAmount.getText());
        } catch (IllegalArgumentException e) {
            UiAlerts.show(Alert.AlertType.WARNING, "Mức giá không hợp lệ", e.getMessage());
            return;
        }
        AuctionConnection conn = ClientSession.connection();
        if (conn == null) {
            UiAlerts.show(Alert.AlertType.ERROR, "Mất kết nối", "Không có kết nối tới máy chủ!");
            return;
        }

        btnPlaceBid.setDisable(true);
        JsonObject payload = new JsonObject();
        payload.addProperty("auctionId", selected.getId());
        payload.addProperty("amount", amount);
        conn.request(MessageType.PLACE_BID, payload)
                .whenComplete(
                        (res, err) ->
                                Platform.runLater(
                                        () -> {
                                            btnPlaceBid.setDisable(selected.getStatus() != AuctionStatus.RUNNING);
                                            if (err != null) {
                                                UiAlerts.show(
                                                        Alert.AlertType.ERROR,
                                                        "Đặt giá thất bại",
                                                        LoginController.extractMessage(err));
                                                return;
                                            }
                                            txtBidAmount.clear();
                                            if (res.has("auction")) {
                                                mergeSnapshot(res.getAsJsonObject("auction"));
                                            }
                                            lblMessage.setText(
                                                    "Đặt giá thành công: " + AuctionViewModel.formatVnd(amount));
                                        }));
    }

    @FXML
    private void handlePayWinner(ActionEvent event) {
        AuctionViewModel selected = table.getSelectionModel().getSelectedItem();
        AuctionConnection conn = ClientSession.connection();
        if (selected == null || conn == null) {
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("auctionId", selected.getId());
        conn.request(MessageType.PAY_AUCTION, payload)
                .whenComplete(
                        (res, err) ->
                                Platform.runLater(
                                        () -> {
                                            if (err != null) {
                                                UiAlerts.show(
                                                        Alert.AlertType.ERROR,
                                                        "Không thể thanh toán",
                                                        LoginController.extractMessage(err));
                                                return;
                                            }
                                            if (res.has("auction")) {
                                                mergeSnapshot(res.getAsJsonObject("auction"));
                                            }
                                            UiAlerts.show(
                                                    Alert.AlertType.INFORMATION,
                                                    "Thanh toán thành công",
                                                    "Phiên đấu giá đã chuyển sang trạng thái PAID!");
                                        }));
    }

    @FXML
    private void handleOpenRoleScreen(ActionEvent event) {
        stopTimer();
        String fxml = ClientSession.role() == Role.SELLER ? "seller.fxml" : "admin.fxml";
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxml));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 980, 620));
            stage.show();
        } catch (IOException e) {
            UiAlerts.show(Alert.AlertType.ERROR, "Lỗi chuyển màn hình", e.getMessage());
        }
    }

    @FXML
    private void handleLogout(ActionEvent event) {
        stopTimer();
        AuctionConnection conn = ClientSession.connection();
        if (conn != null) {
            conn.request(MessageType.LOGOUT, new JsonObject());
        }
        ClientSession.close();
        try {
            Parent root = FXMLLoader.load(getClass().getResource("login.fxml"));
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setScene(new Scene(root, 440, 380));
            stage.setTitle("Online Auction System - Đăng nhập");
            stage.show();
        } catch (IOException e) {
            UiAlerts.show(Alert.AlertType.ERROR, "Lỗi điều hướng", e.getMessage());
        }
    }

    private void returnToLoginOnSessionLoss(String reason) {
        stopTimer();
        ClientSession.close();
        if (table == null || table.getScene() == null) {
            return;
        }
        Stage stage = (Stage) table.getScene().getWindow();
        if (stage == null) {
            return;
        }
        try {
            Parent root = FXMLLoader.load(getClass().getResource("login.fxml"));
            stage.setScene(new Scene(root, 440, 380));
            stage.setTitle("Online Auction System - Đăng nhập (" + reason + ")");
        } catch (IOException ignored) {
            lblMessage.setText(reason);
        }
    }

    private void stopTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
        }
    }

    private static String formatInstant(String iso) {
        try {
            return TIME_FMT.format(Instant.parse(iso));
        } catch (RuntimeException e) {
            return iso;
        }
    }

    private static String formatChartTime(String iso) {
        try {
            return CHART_TIME_FMT.format(Instant.parse(iso));
        } catch (RuntimeException e) {
            return iso;
        }
    }
}





