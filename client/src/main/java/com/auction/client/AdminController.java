package com.auction.client;

import com.auction.client.protocol.Message;
import com.auction.client.protocol.MessageType;
import com.auction.common.model.AuctionStatus;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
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
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import javafx.stage.Window;

/** Controller for the Admin dashboard managing all auctions and public user directory over TCP. */
public class AdminController {
  /** Public user summary row containing only id, username, and role (no sensitive fields). */
  public record UserRow(String id, String username, String role) {}

  private static BiPredicate<Window, String> confirmer = UiAlerts::confirm;

  @FXML private Label lblAdminStatus;
  @FXML private TableView<AuctionViewModel> adminTable;
  @FXML private TableColumn<AuctionViewModel, String> colItemName;
  @FXML private TableColumn<AuctionViewModel, String> colCategory;
  @FXML private TableColumn<AuctionViewModel, String> colSeller;
  @FXML private TableColumn<AuctionViewModel, String> colCurrentPrice;
  @FXML private TableColumn<AuctionViewModel, AuctionStatus> colStatus;
  @FXML private TableColumn<AuctionViewModel, String> colLeader;
  @FXML private Button btnRefresh;
  @FXML private Button btnCancelAuction;
  @FXML private Button btnDeleteAuction;

  @FXML private TableView<UserRow> usersTable;
  @FXML private TableColumn<UserRow, String> colUserId;
  @FXML private TableColumn<UserRow, String> colUsername;
  @FXML private TableColumn<UserRow, String> colUserRole;
  @FXML private Button btnRefreshUsers;
  @FXML private Label lblUserCount;
  @FXML private Label lblStatus;

  private final ObservableList<AuctionViewModel> allAuctions = FXCollections.observableArrayList();
  private final ObservableList<UserRow> users = FXCollections.observableArrayList();
  private boolean disconnected;

  static void setConfirmer(BiPredicate<Window, String> customConfirmer) {
    confirmer = customConfirmer != null ? customConfirmer : UiAlerts::confirm;
  }

  /** Initializes auction and user tables and loads live data from the Socket session. */
  @FXML
  public void initialize() {
    colItemName.setCellValueFactory(new PropertyValueFactory<>("itemName"));
    colCategory.setCellValueFactory(
        cell -> new ReadOnlyStringWrapper(formatCategory(cell.getValue().getCategory())));
    colSeller.setCellValueFactory(
        cell -> {
          String seller = cell.getValue().getSellerName();
          return new ReadOnlyStringWrapper(seller.isEmpty() ? "—" : seller);
        });
    colCurrentPrice.setCellValueFactory(
        cell -> new ReadOnlyStringWrapper(cell.getValue().getFormattedPrice()));
    colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
    colLeader.setCellValueFactory(
        cell -> new ReadOnlyStringWrapper(resolveLeaderOrWinner(cell.getValue())));
    adminTable.setItems(allAuctions);
    adminTable
        .getSelectionModel()
        .selectedItemProperty()
        .addListener((obs, oldSel, newSel) -> updateActionButtons());

    colUserId.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().id()));
    colUsername.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().username()));
    colUserRole.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().role()));
    usersTable.setItems(users);

    if (!ClientSession.username().isEmpty()) {
      lblAdminStatus.setText(
          "Quản trị viên: " + ClientSession.username() + " [" + ClientSession.role() + "]");
    }

    AuctionConnection conn = ClientSession.connection();
    if (conn != null) {
      conn.onEvent(msg -> Platform.runLater(() -> handleServerEvent(msg)));
      conn.onDisconnect(err -> Platform.runLater(() -> handleDisconnect(err)));
      loadAuctionsFromServer();
      loadUsersFromServer();
    } else {
      setStatus("Chưa kết nối máy chủ Socket.", false);
    }
    updateActionButtons();
  }

  @FXML
  private void handleRefresh(ActionEvent event) {
    loadAuctionsFromServer();
  }

  @FXML
  private void handleRefreshUsers(ActionEvent event) {
    loadUsersFromServer();
  }

  @FXML
  private void handleCancelAuction(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    AuctionViewModel selected = adminTable.getSelectionModel().getSelectedItem();
    if (selected == null || selected.getId().isEmpty()) {
      setStatus("Vui lòng chọn một phiên đấu giá trong bảng để hủy!", true);
      return;
    }

    Window owner = resolveWindow(event);
    if (!confirmer.test(
        owner, "Bạn có chắc chắn muốn hủy phiên: " + selected.getItemName() + "?")) {
      return;
    }

    JsonObject payload = new JsonObject();
    payload.addProperty("auctionId", selected.getId());
    setBusy(true);
    conn.request(MessageType.CANCEL_AUCTION, payload)
        .whenComplete(
            (res, err) ->
                Platform.runLater(
                    () -> {
                      setBusy(false);
                      if (err != null) {
                        setStatus(
                            "Hủy phiên thất bại: " + LoginController.extractMessage(err), true);
                        return;
                      }
                      if (res != null && res.has("auction")) {
                        mergeSnapshot(res.getAsJsonObject("auction"));
                      }
                      updateActionButtons();
                      setStatus("Đã hủy phiên đấu giá thành công.", false);
                    }));
  }

  @FXML
  private void handleDeleteAuction(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    AuctionViewModel selected = adminTable.getSelectionModel().getSelectedItem();
    if (selected == null || selected.getId().isEmpty()) {
      setStatus("Vui lòng chọn một phiên chưa có bid (OPEN/CANCELED) để xóa!", true);
      return;
    }

    Window owner = resolveWindow(event);
    if (!confirmer.test(
        owner, "Bạn có chắc chắn muốn xóa vĩnh viễn phiên: " + selected.getItemName() + "?")) {
      return;
    }

    String targetId = selected.getId();
    JsonObject payload = new JsonObject();
    payload.addProperty("auctionId", targetId);
    setBusy(true);
    conn.request(MessageType.DELETE_AUCTION, payload)
        .whenComplete(
            (res, err) ->
                Platform.runLater(
                    () -> {
                      setBusy(false);
                      if (err != null) {
                        setStatus(
                            "Xóa phiên thất bại: " + LoginController.extractMessage(err), true);
                        return;
                      }
                      allAuctions.removeIf(vm -> targetId.equals(vm.getId()));
                      updateActionButtons();
                      setStatus("Đã xóa phiên đấu giá thành công.", false);
                    }));
  }

  @FXML
  private void handleOpenMain(ActionEvent event) {
    if (!ClientSession.isConnected()) {
      handleBack(event);
      return;
    }
    try {
      Parent root = FXMLLoader.load(getClass().getResource("main.fxml"));
      Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
      stage.setScene(new Scene(root, 1040, 660));
      stage.setTitle("Online Auction System - Sàn đấu giá");
      stage.show();
    } catch (IOException e) {
      setStatus("Không thể mở màn hình sàn đấu giá: " + e.getMessage(), true);
    }
  }

  @FXML
  private void handleBack(ActionEvent event) {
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
      setStatus("Không thể quay lại màn hình đăng nhập: " + e.getMessage(), true);
    }
  }

  private void loadAuctionsFromServer() {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    String keepId =
        adminTable.getSelectionModel().getSelectedItem() != null
            ? adminTable.getSelectionModel().getSelectedItem().getId()
            : null;
    loadAuctionPage(conn, null, new ArrayList<>(), keepId);
  }

  private void loadAuctionPage(
      AuctionConnection conn, String afterId, List<AuctionViewModel> accumulator, String keepId) {
    JsonObject payload = new JsonObject();
    if (afterId != null && !afterId.isEmpty()) {
      payload.addProperty("afterId", afterId);
    }
    conn.request(MessageType.LIST_AUCTIONS, payload)
        .whenComplete(
            (res, err) -> {
              if (err != null) {
                Platform.runLater(
                    () ->
                        setStatus(
                            "Lỗi tải danh sách phiên: " + LoginController.extractMessage(err),
                            true));
                return;
              }
              if (res != null && res.has("auctions") && res.get("auctions").isJsonArray()) {
                JsonArray array = res.getAsJsonArray("auctions");
                for (JsonElement elem : array) {
                  accumulator.add(AuctionViewModel.fromJson(elem.getAsJsonObject()));
                }
              }
              String nextAfterId = readString(res, "nextAfterId");
              if (!nextAfterId.isEmpty() && !nextAfterId.equals(afterId)) {
                loadAuctionPage(conn, nextAfterId, accumulator, keepId);
                return;
              }
              Platform.runLater(() -> applyLoadedAuctions(accumulator, keepId));
            });
  }

  private void applyLoadedAuctions(List<AuctionViewModel> loaded, String keepId) {
    allAuctions.setAll(loaded);
    if (keepId != null) {
      for (AuctionViewModel vm : allAuctions) {
        if (keepId.equals(vm.getId())) {
          adminTable.getSelectionModel().select(vm);
          break;
        }
      }
    }
    updateActionButtons();
    setStatus("Đã cập nhật " + allAuctions.size() + " phiên đấu giá từ máy chủ.", false);
  }

  private void loadUsersFromServer() {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    conn.request(MessageType.LIST_USERS, new JsonObject())
        .whenComplete(
            (res, err) ->
                Platform.runLater(
                    () -> {
                      if (err != null) {
                        setStatus(
                            "Lỗi tải danh sách tài khoản: " + LoginController.extractMessage(err),
                            true);
                        return;
                      }
                      List<UserRow> rows = new ArrayList<>();
                      if (res != null && res.has("users") && res.get("users").isJsonArray()) {
                        for (JsonElement elem : res.getAsJsonArray("users")) {
                          JsonObject obj = elem.getAsJsonObject();
                          rows.add(
                              new UserRow(
                                  readString(obj, "id"),
                                  readString(obj, "username"),
                                  readString(obj, "role")));
                        }
                      }
                      users.setAll(rows);
                      lblUserCount.setText("Tổng số tài khoản: " + users.size());
                    }));
  }

  private void handleServerEvent(Message msg) {
    JsonObject payload = msg.getPayload();
    switch (msg.getType()) {
      case MessageType.AUCTION_UPDATED, MessageType.NEW_BID, MessageType.AUCTION_FINISHED -> {
        if (payload != null && payload.has("auction")) {
          mergeSnapshot(payload.getAsJsonObject("auction"));
          updateActionButtons();
        }
      }
      case MessageType.AUCTION_DELETED -> {
        String deletedId = readDeletedId(payload);
        if (!deletedId.isEmpty()) {
          allAuctions.removeIf(vm -> deletedId.equals(vm.getId()));
          updateActionButtons();
        }
      }
      case MessageType.KICKED_OUT -> {
        disconnected = true;
        String reason = readString(payload, "message");
        setStatus(reason.isEmpty() ? "Phiên quản trị đã bị thay thế từ nơi khác." : reason, true);
        updateActionButtons();
      }
      default -> {
        // Other events do not affect Admin dashboard.
      }
    }
  }

  private void handleDisconnect(Throwable error) {
    disconnected = true;
    setStatus("Mất kết nối máy chủ: " + LoginController.extractMessage(error), true);
    updateActionButtons();
  }

  private void mergeSnapshot(JsonObject snapshot) {
    if (snapshot == null || !snapshot.has("id")) {
      return;
    }
    AuctionViewModel incoming = AuctionViewModel.fromJson(snapshot);
    for (AuctionViewModel existing : allAuctions) {
      if (incoming.getId().equals(existing.getId())) {
        if (incoming.getVersion() >= existing.getVersion()) {
          existing.applyJson(snapshot);
          adminTable.refresh();
        }
        return;
      }
    }
    allAuctions.add(incoming);
  }

  private void updateActionButtons() {
    boolean online = !disconnected && ClientSession.isConnected();
    AuctionViewModel selected = adminTable.getSelectionModel().getSelectedItem();
    boolean hasSelection = selected != null && !selected.getId().isEmpty();
    boolean canCancel =
        hasSelection
            && (selected.getStatus() == AuctionStatus.OPEN
                || selected.getStatus() == AuctionStatus.RUNNING
                || selected.getStatus() == AuctionStatus.FINISHED);
    final boolean canDelete =
        hasSelection
            && (selected.getStatus() == AuctionStatus.OPEN
                || selected.getStatus() == AuctionStatus.CANCELED)
            && !SellerController.hasBids(selected);

    btnRefresh.setDisable(!online);
    btnRefreshUsers.setDisable(!online);
    btnCancelAuction.setDisable(!online || !canCancel);
    btnDeleteAuction.setDisable(!online || !canDelete);
  }

  private void setBusy(boolean busy) {
    if (busy) {
      btnRefresh.setDisable(true);
      btnRefreshUsers.setDisable(true);
      btnCancelAuction.setDisable(true);
      btnDeleteAuction.setDisable(true);
    } else {
      updateActionButtons();
    }
  }

  private AuctionConnection requireConnection() {
    AuctionConnection conn = ClientSession.connection();
    if (conn == null || conn.isClosed() || disconnected) {
      setStatus("Không có kết nối tới máy chủ Socket!", true);
      return null;
    }
    return conn;
  }

  private void setStatus(String message, boolean isError) {
    lblStatus.setStyle(isError ? "-fx-text-fill: #d32f2f;" : "-fx-text-fill: #2e7d32;");
    lblStatus.setText(message);
  }

  private static String resolveLeaderOrWinner(AuctionViewModel vm) {
    if (vm.getStatus() == AuctionStatus.FINISHED || vm.getStatus() == AuctionStatus.PAID) {
      return vm.getWinnerName().isEmpty() ? "—" : vm.getWinnerName();
    }
    return vm.getLeaderName().isEmpty() ? "—" : vm.getLeaderName();
  }

  private static String formatCategory(String category) {
    return switch (category == null ? "" : category) {
      case "ART" -> "Nghệ thuật";
      case "VEHICLE" -> "Phương tiện";
      case "ELECTRONICS" -> "Điện tử";
      default -> category;
    };
  }

  private static String readString(JsonObject json, String key) {
    return json != null && json.has(key) && !json.get(key).isJsonNull()
        ? json.get(key).getAsString()
        : "";
  }

  private static String readDeletedId(JsonObject payload) {
    String id = readString(payload, "deletedId");
    return !id.isEmpty() ? id : readString(payload, "auctionId");
  }

  private static Window resolveWindow(ActionEvent event) {
    if (event != null && event.getSource() instanceof Node node && node.getScene() != null) {
      return node.getScene().getWindow();
    }
    return null;
  }

  /** Returns the observable list of auctions managed on the Admin dashboard. */
  public ObservableList<AuctionViewModel> getAllAuctions() {
    return allAuctions;
  }

  /** Returns the observable list of public user records shown in the Admin user directory. */
  public ObservableList<UserRow> getUsers() {
    return users;
  }
}
