package com.auction.client;

import com.auction.client.protocol.Message;
import com.auction.client.protocol.MessageType;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.Role;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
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
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;

/** Controller for Seller auction CRUD, scheduling, and realtime status updates over Socket. */
public class SellerController {
  public static final int MAX_NAME_LENGTH = 120;
  public static final int MAX_DESCRIPTION_LENGTH = 4000;
  public static final long MAX_STARTING_PRICE = 999_999_999_999_999L;
  public static final double MAX_VND_PRICE = 1_000_000_000_000_000.0;
  public static final long MAX_EXTRA2 = 10_000_000L;
  public static final long MAX_SCHEDULE_SECONDS = 604_800L;

  private static BiPredicate<Window, String> confirmer = UiAlerts::confirm;

  @FXML private Label lblUserBadge;
  @FXML private TextField txtItemName;
  @FXML private TextArea txtDescription;
  @FXML private ComboBox<String> cbItemType;
  @FXML private TextField txtStartingPrice;
  @FXML private TextField txtExtra1;
  @FXML private TextField txtExtra2;
  @FXML private TextField txtDelay;
  @FXML private TextField txtDuration;
  @FXML private CheckBox chkAntiSniping;
  @FXML private Button btnCreate;
  @FXML private Button btnUpdate;
  @FXML private Button btnClear;
  @FXML private Button btnRefresh;
  @FXML private Button btnStart;
  @FXML private Button btnCancel;
  @FXML private Button btnDelete;
  @FXML private TableView<AuctionViewModel> sellerTable;
  @FXML private TableColumn<AuctionViewModel, String> colName;
  @FXML private TableColumn<AuctionViewModel, String> colCategory;
  @FXML private TableColumn<AuctionViewModel, String> colPrice;
  @FXML private TableColumn<AuctionViewModel, AuctionStatus> colStatus;
  @FXML private Label lblStatus;

  private final ObservableList<AuctionViewModel> sellerItems = FXCollections.observableArrayList();
  private Long originalDelay;
  private Long originalDuration;
  private boolean disconnected;

  static void setConfirmer(BiPredicate<Window, String> customConfirmer) {
    confirmer = customConfirmer != null ? customConfirmer : UiAlerts::confirm;
  }

  /** Initializes category hints, table columns, and live Socket synchronization. */
  @FXML
  public void initialize() {
    cbItemType.setItems(FXCollections.observableArrayList("ELECTRONICS", "ART", "VEHICLE"));
    cbItemType.setValue("ELECTRONICS");
    cbItemType.setConverter(
        new StringConverter<>() {
          @Override
          public String toString(String value) {
            return switch (value == null ? "" : value) {
              case "ART" -> "Nghệ thuật";
              case "VEHICLE" -> "Phương tiện";
              default -> "Điện tử";
            };
          }

          @Override
          public String fromString(String value) {
            return value;
          }
        });
    cbItemType.valueProperty().addListener((obs, oldVal, newVal) -> updateCategoryHints());
    updateCategoryHints();
    resetScheduleDefaults();

    colName.setCellValueFactory(new PropertyValueFactory<>("itemName"));
    colCategory.setCellValueFactory(
        cell -> new ReadOnlyStringWrapper(formatCategory(cell.getValue().getCategory())));
    colPrice.setCellValueFactory(
        cell -> new ReadOnlyStringWrapper(cell.getValue().getFormattedPrice()));
    colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
    sellerTable.setItems(sellerItems);
    sellerTable
        .getSelectionModel()
        .selectedItemProperty()
        .addListener((obs, oldSel, newSel) -> configureFromSelection(newSel));

    if (!ClientSession.username().isEmpty()) {
      lblUserBadge.setText(ClientSession.username() + " [" + ClientSession.role() + "]");
    }

    AuctionConnection conn = ClientSession.connection();
    if (conn != null) {
      conn.onEvent(msg -> Platform.runLater(() -> handleServerEvent(msg)));
      conn.onDisconnect(err -> Platform.runLater(() -> handleDisconnect(err)));
      loadAuctionsFromServer();
    } else {
      setStatus("Chưa kết nối máy chủ Socket.", false);
    }
    updateActionButtons();
  }

  /**
   * Validates product name and integer VND starting price.
   *
   * @param name product display name
   * @param priceText integer VND price string
   * @throws IllegalArgumentException if either input is blank, non-integer, or out of range
   */
  public static void validateInput(String name, String priceText) {
    if (name == null || name.trim().isEmpty()) {
      throw new IllegalArgumentException("Tên sản phẩm không được để trống!");
    }
    if (name.trim().length() > MAX_NAME_LENGTH) {
      throw new IllegalArgumentException(
          "Tên sản phẩm không được vượt quá " + MAX_NAME_LENGTH + " ký tự!");
    }
    if (priceText == null || priceText.trim().isEmpty()) {
      throw new IllegalArgumentException("Giá khởi điểm không được để trống!");
    }
    try {
      long price = Long.parseLong(priceText.trim());
      if (price < 1L || price > MAX_STARTING_PRICE) {
        throw new IllegalArgumentException(
            "Giá khởi điểm phải là số nguyên từ 1 đến 999.999.999.999.999 VNĐ!");
      }
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Giá khởi điểm phải là một số nguyên hợp lệ!");
    }
  }

  /**
   * Validates optional product description length.
   *
   * @param description product description text
   * @throws IllegalArgumentException if description exceeds 4000 characters
   */
  public static void validateDescription(String description) {
    if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
      throw new IllegalArgumentException(
          "Mô tả sản phẩm không được vượt quá " + MAX_DESCRIPTION_LENGTH + " ký tự!");
    }
  }

  /**
   * Validates the current form fields and builds the Socket JSON payload.
   *
   * @param forUpdate true for {@code UPDATE_AUCTION}, false for {@code CREATE_AUCTION}
   * @return protocol-compliant JSON payload
   */
  public JsonObject buildPayload(boolean forUpdate) {
    String name = safeText(txtItemName);
    String priceText = safeText(txtStartingPrice);
    String description = txtDescription.getText() != null ? txtDescription.getText() : "";
    validateInput(name, priceText);
    validateDescription(description);

    final long startingPrice = Long.parseLong(priceText.trim());
    final long extra2Val = parseIntegerField(txtExtra2, 0L, MAX_EXTRA2);
    final long delaySeconds = parseIntegerField(txtDelay, 0L, MAX_SCHEDULE_SECONDS);
    final long durationSeconds = parseIntegerField(txtDuration, 1L, MAX_SCHEDULE_SECONDS);

    JsonObject payload = new JsonObject();
    if (forUpdate) {
      AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
      if (selected == null || selected.getId().isEmpty()) {
        throw new IllegalArgumentException("Vui lòng chọn một phiên ở trạng thái OPEN để sửa!");
      }
      payload.addProperty("auctionId", selected.getId());
      payload.addProperty("version", selected.getVersion());
    }

    payload.addProperty("name", name.trim());
    payload.addProperty("description", description);
    String category = cbItemType.getValue() != null ? cbItemType.getValue() : "ELECTRONICS";
    payload.addProperty("category", category);
    payload.addProperty("extra1", safeText(txtExtra1).trim());
    payload.addProperty("extra2", extra2Val);
    payload.addProperty("startingPrice", startingPrice);
    payload.addProperty("antiSniping", chkAntiSniping != null && chkAntiSniping.isSelected());

    if (!forUpdate || originalDelay == null || delaySeconds != originalDelay) {
      payload.addProperty("startDelaySeconds", delaySeconds);
    }
    if (!forUpdate || originalDuration == null || durationSeconds != originalDuration) {
      payload.addProperty("durationSeconds", durationSeconds);
    }
    return payload;
  }

  /** Populates the edit form from the selected auction snapshot. */
  void configureFromSelection(AuctionViewModel row) {
    if (row == null) {
      originalDelay = null;
      originalDuration = null;
      updateActionButtons();
      return;
    }
    txtItemName.setText(row.getItemName());
    txtDescription.setText(row.getDescription());
    txtStartingPrice.setText(Long.toString(row.getStartingPriceVnd()));
    String category = row.getCategory().isEmpty() ? "ELECTRONICS" : row.getCategory();
    cbItemType.setValue(category);

    JsonObject raw = row.getRawJson();
    txtExtra1.setText(readString(raw, "extra1"));
    String extra2Text = readString(raw, "extra2");
    txtExtra2.setText(extra2Text.isEmpty() ? "0" : extra2Text);
    if (chkAntiSniping != null) {
      boolean antiSniping =
          raw != null
              && raw.has("antiSniping")
              && !raw.get("antiSniping").isJsonNull()
              && raw.get("antiSniping").getAsBoolean();
      chkAntiSniping.setSelected(antiSniping);
    }

    originalDelay = null;
    originalDuration = null;
    if (!row.getStartTime().isEmpty() && !row.getEndTime().isEmpty()) {
      try {
        Instant start = Instant.parse(row.getStartTime());
        Instant end = Instant.parse(row.getEndTime());
        originalDelay = Math.max(0L, Duration.between(Instant.now(), start).toSeconds());
        originalDuration = Math.max(1L, Duration.between(start, end).toSeconds());
        txtDelay.setText(originalDelay.toString());
        txtDuration.setText(originalDuration.toString());
      } catch (RuntimeException ignored) {
        resetScheduleDefaults();
      }
    } else {
      resetScheduleDefaults();
    }
    updateActionButtons();
  }

  @FXML
  private void handleCreateAuction(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    JsonObject payload;
    try {
      payload = buildPayload(false);
    } catch (IllegalArgumentException e) {
      setStatus(e.getMessage(), true);
      return;
    }

    setBusy(true);
    conn.request(MessageType.CREATE_AUCTION, payload)
        .whenComplete(
            (res, err) ->
                Platform.runLater(
                    () -> {
                      setBusy(false);
                      if (err != null) {
                        setStatus("Tạo phiên thất bại: " + LoginController.extractMessage(err),
                            true);
                        return;
                      }
                      if (res != null && res.has("auction")) {
                        mergeSnapshot(res.getAsJsonObject("auction"), false);
                      }
                      sellerTable.getSelectionModel().clearSelection();
                      clearFormFields();
                      updateActionButtons();
                      setStatus("Đã tạo phiên đấu giá thành công!", false);
                    }));
  }

  @FXML
  private void handleUpdateAuction(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
    if (selected == null) {
      setStatus("Vui lòng chọn một phiên ở trạng thái OPEN để cập nhật!", true);
      return;
    }
    if (selected.getStatus() != AuctionStatus.OPEN) {
      setStatus("Chỉ được sửa phiên khi đang ở trạng thái OPEN!", true);
      return;
    }

    JsonObject payload;
    try {
      payload = buildPayload(true);
    } catch (IllegalArgumentException e) {
      setStatus(e.getMessage(), true);
      return;
    }

    setBusy(true);
    conn.request(MessageType.UPDATE_AUCTION, payload)
        .whenComplete(
            (res, err) ->
                Platform.runLater(
                    () -> {
                      setBusy(false);
                      if (err != null) {
                        setStatus(
                            "Cập nhật thất bại: " + LoginController.extractMessage(err), true);
                        return;
                      }
                      if (res != null && res.has("auction")) {
                        AuctionViewModel updated =
                            mergeSnapshot(res.getAsJsonObject("auction"), true);
                        if (updated != null) {
                          configureFromSelection(updated);
                        }
                      }
                      setStatus("Đã cập nhật thông tin phiên nháp!", false);
                    }));
  }

  @FXML
  private void handleStartAuction(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
    if (selected == null || selected.getId().isEmpty()) {
      setStatus("Vui lòng chọn phiên để bắt đầu!", true);
      return;
    }
    if (selected.getStatus() != AuctionStatus.OPEN) {
      setStatus("Chỉ có thể bắt đầu ngay phiên ở trạng thái OPEN!", true);
      return;
    }

    JsonObject payload = new JsonObject();
    payload.addProperty("auctionId", selected.getId());
    setBusy(true);
    conn.request(MessageType.START_AUCTION, payload)
        .whenComplete(
            (res, err) ->
                Platform.runLater(
                    () -> {
                      setBusy(false);
                      if (err != null) {
                        setStatus(
                            "Không thể bắt đầu phiên: " + LoginController.extractMessage(err),
                            true);
                        return;
                      }
                      if (res != null && res.has("auction")) {
                        mergeSnapshot(res.getAsJsonObject("auction"), true);
                      }
                      updateActionButtons();
                      setStatus("Phiên đấu giá đã được bắt đầu ngay!", false);
                    }));
  }

  @FXML
  private void handleCancelAuction(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
    if (selected == null || selected.getId().isEmpty()) {
      setStatus("Vui lòng chọn phiên cần hủy!", true);
      return;
    }

    Window owner = resolveWindow(event);
    if (!confirmer.test(
        owner, "Bạn có chắc chắn muốn hủy phiên '" + selected.getItemName() + "'?")) {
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
                        setStatus("Hủy phiên thất bại: " + LoginController.extractMessage(err),
                            true);
                        return;
                      }
                      if (res != null && res.has("auction")) {
                        mergeSnapshot(res.getAsJsonObject("auction"), true);
                      }
                      updateActionButtons();
                      setStatus("Đã hủy phiên đấu giá thành công!", false);
                    }));
  }

  @FXML
  private void handleRemoveItem(ActionEvent event) {
    AuctionConnection conn = requireConnection();
    if (conn == null) {
      return;
    }
    AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
    if (selected == null || selected.getId().isEmpty()) {
      setStatus("Vui lòng chọn một phiên trong bảng để xóa!", true);
      return;
    }

    Window owner = resolveWindow(event);
    if (!confirmer.test(
        owner, "Bạn có chắc chắn muốn xóa phiên '" + selected.getItemName() + "'?")) {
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
                        setStatus("Xóa phiên thất bại: " + LoginController.extractMessage(err),
                            true);
                        return;
                      }
                      sellerItems.removeIf(vm -> targetId.equals(vm.getId()));
                      sellerTable.getSelectionModel().clearSelection();
                      clearFormFields();
                      updateActionButtons();
                      setStatus("Đã xóa phiên đấu giá thành công!", false);
                    }));
  }

  @FXML
  private void handleRefresh(ActionEvent event) {
    loadAuctionsFromServer();
  }

  @FXML
  private void handleClearForm(ActionEvent event) {
    sellerTable.getSelectionModel().clearSelection();
    clearFormFields();
    updateActionButtons();
    setStatus("Đã làm trống biểu mẫu để tạo phiên mới.", false);
  }

  @FXML
  private void handleBackToMain(ActionEvent event) {
    try {
      Parent root = FXMLLoader.load(getClass().getResource("main.fxml"));
      Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
      stage.setScene(new Scene(root, 960, 600));
      stage.setTitle("Online Auction System - Danh sách đấu giá");
      stage.show();
    } catch (IOException e) {
      setStatus("Không thể quay lại màn hình chính: " + e.getMessage(), true);
    }
  }

  @FXML
  private void handleLogout(ActionEvent event) {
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
    AuctionConnection conn = ClientSession.connection();
    if (conn == null) {
      setStatus("Chưa kết nối máy chủ Socket.", true);
      return;
    }
    String keepId =
        sellerTable.getSelectionModel().getSelectedItem() != null
            ? sellerTable.getSelectionModel().getSelectedItem().getId()
            : null;
    loadAuctionPage(conn, null, new ArrayList<>(), keepId);
  }

  private void loadAuctionPage(
      AuctionConnection conn,
      String afterId,
      List<AuctionViewModel> accumulator,
      String keepId) {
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
                            "Lỗi tải danh sách: " + LoginController.extractMessage(err), true));
                return;
              }
              if (res != null && res.has("auctions") && res.get("auctions").isJsonArray()) {
                JsonArray array = res.getAsJsonArray("auctions");
                for (JsonElement elem : array) {
                  JsonObject obj = elem.getAsJsonObject();
                  AuctionViewModel vm = AuctionViewModel.fromJson(obj);
                  if (matchesCurrentScope(vm)) {
                    accumulator.add(vm);
                  }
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
    sellerItems.setAll(loaded);
    AuctionViewModel toSelect = null;
    if (keepId != null) {
      for (AuctionViewModel vm : sellerItems) {
        if (keepId.equals(vm.getId())) {
          toSelect = vm;
          break;
        }
      }
    }
    if (toSelect != null) {
      sellerTable.getSelectionModel().select(toSelect);
      configureFromSelection(toSelect);
    }
    updateActionButtons();
    setStatus("Đã tải " + sellerItems.size() + " phiên đấu giá từ máy chủ.", false);
  }

  private void handleServerEvent(Message msg) {
    JsonObject payload = msg.getPayload();
    switch (msg.getType()) {
      case MessageType.AUCTION_UPDATED, MessageType.NEW_BID, MessageType.AUCTION_FINISHED -> {
        if (payload != null && payload.has("auction")) {
          mergeSnapshot(payload.getAsJsonObject("auction"), false);
          updateActionButtons();
        }
      }
      case MessageType.AUCTION_DELETED -> {
        String deletedId = readDeletedId(payload);
        if (!deletedId.isEmpty()) {
          AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
          sellerItems.removeIf(vm -> deletedId.equals(vm.getId()));
          if (selected != null && deletedId.equals(selected.getId())) {
            clearFormFields();
          }
          updateActionButtons();
        }
      }
      case MessageType.KICKED_OUT -> {
        disconnected = true;
        String reason = readString(payload, "message");
        setStatus(
            reason.isEmpty()
                ? "Phiên đăng nhập đã bị thay thế từ thiết bị khác."
                : reason,
            true);
        updateActionButtons();
      }
      default -> {
        // Unrelated event types are ignored on Seller screen.
      }
    }
  }

  private void handleDisconnect(Throwable error) {
    disconnected = true;
    setStatus("Mất kết nối máy chủ: " + LoginController.extractMessage(error), true);
    updateActionButtons();
  }

  private AuctionViewModel mergeSnapshot(JsonObject snapshot, boolean selectIfNew) {
    if (snapshot == null || !snapshot.has("id")) {
      return null;
    }
    AuctionViewModel incoming = AuctionViewModel.fromJson(snapshot);
    if (!matchesCurrentScope(incoming)) {
      return null;
    }
    AuctionViewModel existing = null;
    for (AuctionViewModel vm : sellerItems) {
      if (incoming.getId().equals(vm.getId())) {
        existing = vm;
        break;
      }
    }
    if (existing == null) {
      sellerItems.add(incoming);
      if (selectIfNew) {
        sellerTable.getSelectionModel().select(incoming);
      }
      return incoming;
    }
    if (incoming.getVersion() < existing.getVersion()) {
      return existing;
    }
    existing.applyJson(snapshot);
    sellerTable.refresh();
    AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
    if (selected != null && existing.getId().equals(selected.getId())) {
      updateActionButtons();
    }
    return existing;
  }

  private boolean matchesCurrentScope(AuctionViewModel vm) {
    if (ClientSession.role() == Role.ADMIN) {
      return true;
    }
    String userId = ClientSession.userId();
    if (!userId.isEmpty() && !vm.getSellerId().isEmpty()) {
      return userId.equals(vm.getSellerId());
    }
    String username = ClientSession.username();
    if (!username.isEmpty() && !vm.getSellerName().isEmpty()) {
      return username.equals(vm.getSellerName());
    }
    return true;
  }

  private void updateCategoryHints() {
    String value = cbItemType.getValue() != null ? cbItemType.getValue() : "ELECTRONICS";
    txtExtra1.setPromptText("ART".equals(value) ? "Tác giả" : "Hãng sản xuất");
    txtExtra2.setPromptText(
        switch (value) {
          case "ART" -> "Năm sáng tác";
          case "VEHICLE" -> "Số km đã đi";
          default -> "Số tháng bảo hành";
        });
  }

  private void resetScheduleDefaults() {
    txtExtra2.setText("0");
    txtDelay.setText("300");
    txtDuration.setText("180");
    originalDelay = null;
    originalDuration = null;
  }

  private void clearFormFields() {
    txtItemName.clear();
    txtDescription.clear();
    txtStartingPrice.clear();
    txtExtra1.clear();
    cbItemType.setValue("ELECTRONICS");
    if (chkAntiSniping != null) {
      chkAntiSniping.setSelected(false);
    }
    resetScheduleDefaults();
  }

  private void updateActionButtons() {
    boolean online = !disconnected && ClientSession.isConnected();
    AuctionViewModel selected = sellerTable.getSelectionModel().getSelectedItem();
    boolean hasSelection = selected != null && !selected.getId().isEmpty();
    boolean isOpen = hasSelection && selected.getStatus() == AuctionStatus.OPEN;
    boolean isCanceled = hasSelection && selected.getStatus() == AuctionStatus.CANCELED;
    boolean hasBids = hasSelection && hasBids(selected);
    boolean isAdmin = ClientSession.role() == Role.ADMIN;

    final boolean canCancel =
        hasSelection
            && (selected.getStatus() == AuctionStatus.OPEN
                || selected.getStatus() == AuctionStatus.RUNNING
                || selected.getStatus() == AuctionStatus.FINISHED)
            && (isAdmin || !hasBids);
    final boolean canDelete = hasSelection && (isOpen || isCanceled) && !hasBids;

    btnCreate.setDisable(!online);
    btnRefresh.setDisable(!online);
    btnUpdate.setDisable(!online || !isOpen);
    btnStart.setDisable(!online || !isOpen);
    btnCancel.setDisable(!online || !canCancel);
    btnDelete.setDisable(!online || !canDelete);
  }

  private void setBusy(boolean busy) {
    if (busy) {
      btnCreate.setDisable(true);
      btnUpdate.setDisable(true);
      btnStart.setDisable(true);
      btnCancel.setDisable(true);
      btnDelete.setDisable(true);
      btnRefresh.setDisable(true);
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

  static boolean hasBids(AuctionViewModel vm) {
    JsonObject raw = vm.getRawJson();
    if (raw != null) {
      if (raw.has("historyCount") && !raw.get("historyCount").isJsonNull()
          && raw.get("historyCount").getAsInt() > 0) {
        return true;
      }
      if (raw.has("history") && raw.get("history").isJsonArray()
          && !raw.getAsJsonArray("history").isEmpty()) {
        return true;
      }
    }
    return !vm.getLeaderId().isEmpty()
        || !vm.getLeaderName().isEmpty()
        || vm.getCurrentPriceVnd() > vm.getStartingPriceVnd();
  }

  private static long parseIntegerField(TextField field, long min, long max) {
    String raw = safeText(field).trim();
    try {
      long value = Long.parseLong(raw);
      if (value < min || value > max) {
        throw new NumberFormatException();
      }
      return value;
    } catch (NumberFormatException e) {
      String label = field.getPromptText() != null ? field.getPromptText() : "giá trị";
      throw new IllegalArgumentException(
          "Nhập số nguyên trong khoảng " + min + "–" + max + ": " + label);
    }
  }

  private static String safeText(TextField field) {
    return field != null && field.getText() != null ? field.getText() : "";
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

  private static String formatCategory(String category) {
    return switch (category == null ? "" : category) {
      case "ART" -> "Nghệ thuật";
      case "VEHICLE" -> "Phương tiện";
      case "ELECTRONICS" -> "Điện tử";
      default -> category;
    };
  }

  /** Returns the observable list of Seller auctions currently shown in the table. */
  public ObservableList<AuctionViewModel> getSellerItems() {
    return sellerItems;
  }
}
