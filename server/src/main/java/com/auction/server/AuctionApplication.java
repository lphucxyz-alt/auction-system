package com.auction.server;

import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Art;
import com.auction.common.model.Auction;
import com.auction.common.model.AuctionClosedException;
import com.auction.common.model.AuctionException;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.BidTransaction;
import com.auction.common.model.Electronics;
import com.auction.common.model.InvalidBidException;
import com.auction.common.model.Item;
import com.auction.common.model.ItemFactory;
import com.auction.common.model.Role;
import com.auction.common.model.User;
import com.auction.common.model.Vehicle;
import com.auction.common.view.ItemView;
import com.auction.common.view.UserView;
import com.auction.server.dao.FileStore;
import com.auction.server.dao.InMemoryAuctionDao;
import com.auction.server.dao.InMemoryItemDao;
import com.auction.server.dao.InMemoryUserDao;
import com.auction.server.protocol.ErrorCode;
import com.auction.server.service.UserService;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * Server-side application facade coordinating domain auctions, authorization, persistence, and
 * realtime observer dispatch.
 */
public final class AuctionApplication {
  private static final int PAGE_SIZE = 50;
  private static final int HISTORY_PAGE_SIZE = 100;
  private static final long MAX_SCHEDULE_SECONDS = 604_800L;
  private static final long MAX_EXTRA2 = 10_000_000L;

  private final FileStore store;
  private final InMemoryUserDao userDao = new InMemoryUserDao();
  private final InMemoryItemDao itemDao = new InMemoryItemDao();
  private final InMemoryAuctionDao auctionDao = new InMemoryAuctionDao();
  private final UserService userService = new UserService(userDao);
  private final Map<String, Auction> auctions = new LinkedHashMap<>();
  private final List<BiConsumer<String, Auction>> observers = new CopyOnWriteArrayList<>();
  private final Set<String> observedBids = new HashSet<>();
  private boolean storageFailed;

  /** Creates an in-memory application instance without disk persistence. */
  public AuctionApplication() {
    this.store = null;
  }

  /**
   * Creates a durable application instance backed by {@link FileStore} and restores saved state.
   *
   * @param store initialized server file store
   * @throws IOException if loading an existing snapshot fails
   */
  public AuctionApplication(FileStore store) throws IOException {
    if (store == null) {
      throw new IllegalArgumentException("FileStore không được null");
    }
    this.store = store;
    FileStore.State state = store.load();
    for (User savedUser : state.users()) {
      userDao.save(savedUser);
    }
    for (Auction auction : state.auctions()) {
      registerManagedAuction(auction);
    }
  }

  /** Registers an observer receiving realtime server event types and updated auction snapshots. */
  public void addObserver(BiConsumer<String, Auction> observer) {
    if (observer != null) {
      observers.add(observer);
    }
  }

  /** Unregisters a previously added realtime server observer. */
  public void removeObserver(BiConsumer<String, Auction> observer) {
    if (observer != null) {
      observers.remove(observer);
    }
  }

  private void registerManagedAuction(Auction auction) {
    auction.setServerManagedClock(true);
    auction.addListener((id, bid) -> observedBids.add(id));
    auctions.put(auction.getId(), auction);
    auctionDao.save(auction);
    itemDao.save(auction.getItem());
  }

  /** Authenticates an existing account through {@link UserService}. */
  public synchronized User login(String username, String password) {
    return userService.login(username, password);
  }

  /** Validates and registers a public BIDDER or SELLER account, persisting state atomically. */
  public synchronized User register(JsonObject payload) {
    writable();
    String username = text(payload, "username").trim();
    String password = text(payload, "password");
    String roleText = text(payload, "role").trim().toUpperCase(Locale.ROOT);
    if (!username.matches("[A-Za-z0-9_]{2,32}")) {
      fail(ErrorCode.BAD_REQUEST, "Tên đăng nhập phải dài 2-32 ký tự (chữ, số, _)");
    }
    if (password.length() < 6 || password.length() > 128) {
      fail(ErrorCode.BAD_REQUEST, "Mật khẩu phải dài từ 6 đến 128 ký tự");
    }
    if (!Set.of("BIDDER", "SELLER").contains(roleText)) {
      fail("FORBIDDEN", "Chỉ cho phép đăng ký vai trò BIDDER hoặc SELLER");
    }
    try {
      User created = userService.register(username, password, Role.valueOf(roleText));
      persist();
      return created;
    } catch (InvalidArgumentException e) {
      throw new ApiException("CONFLICT", e.getMessage());
    }
  }

  /** Bootstraps an initial ADMIN account only if no administrator exists yet. */
  public synchronized void bootstrap(String username, String password) {
    boolean hasAdmin = userDao.findAll().stream().anyMatch(u -> u.getRole() == Role.ADMIN);
    if (hasAdmin) {
      return;
    }
    writable();
    try {
      userService.register(username, password, Role.ADMIN);
      persist();
    } catch (InvalidArgumentException e) {
      throw new ApiException("CONFLICT", e.getMessage());
    }
  }

  /** Seeds demo accounts and sample lots only when the user store is empty. */
  public synchronized void seedDemo() {
    if (!userDao.findAll().isEmpty()) {
      return;
    }
    writable();
    userService.register("admin", "DemoAdmin123!", Role.ADMIN);
    User seller = userService.register("seller", "DemoSeller123!", Role.SELLER);
    userService.register("bidder1", "DemoBidder123!", Role.BIDDER);
    userService.register("bidder2", "DemoBidder123!", Role.BIDDER);

    Instant now = Instant.now();
    Item electronics =
        ItemFactory.createItem(
            "electronics",
            "Máy ảnh Fujifilm X100",
            "Sản phẩm demo — kiểm tra mô tả và trạng thái trước khi đặt giá.",
            8_000_000L,
            "",
            0L,
            12);
    Item art =
        ItemFactory.createItem(
            "art",
            "Tranh sơn dầu • Nắng Hà Nội",
            "Sản phẩm demo — kiểm tra mô tả và trạng thái trước khi đặt giá.",
            2_000_000L,
            "Họa sĩ Demo",
            0L,
            0);
    Item vehicle =
        ItemFactory.createItem(
            "vehicle",
            "Vespa Primavera 2023",
            "Sản phẩm demo — kiểm tra mô tả và trạng thái trước khi đặt giá.",
            35_000_000L,
            "",
            1200L,
            0);

    for (Item item : List.of(electronics, art, vehicle)) {
      Auction auction =
          new Auction(item, seller.getId(), now.plusSeconds(300), now.plusSeconds(900), true);
      registerManagedAuction(auction);
    }
    persist();
  }

  /** Projects public account fields using {@link UserView}, excluding password hashes. */
  public static JsonObject userView(User user) {
    UserView view = UserView.from(user);
    JsonObject out = new JsonObject();
    out.addProperty("id", view.getId());
    out.addProperty("username", view.getUsername());
    out.addProperty("role", view.getRole().name());
    return out;
  }

  /**
   * Authorizes and executes a protocol command, keeping state mutation, persistence, and observer
   * notification ordered.
   */
  public synchronized JsonObject execute(User user, String type, JsonObject payload) {
    if (user == null) {
      fail(ErrorCode.NOT_LOGGED_IN, "Vui lòng đăng nhập");
    }
    JsonObject params = payload == null ? new JsonObject() : payload;
    writable();
    tick();

    if ("LIST_AUCTIONS".equals(type)) {
      return listAuctions(params);
    }
    if ("LIST_USERS".equals(type)) {
      requireRole(user, Role.ADMIN);
      JsonArray list = new JsonArray();
      userDao.findAll().forEach(u -> list.add(userView(u)));
      JsonObject out = new JsonObject();
      out.add("users", list);
      return out;
    }
    if ("CREATE_AUCTION".equals(type)) {
      requireRole(user, Role.SELLER, Role.ADMIN);
      Instant start =
          Instant.now().plusSeconds(number(params, "startDelaySeconds", 0L, MAX_SCHEDULE_SECONDS));
      Instant end =
          start.plusSeconds(number(params, "durationSeconds", 1L, MAX_SCHEDULE_SECONDS));
      Auction created =
          new Auction(buildItem(params), user.getId(), start, end, bool(params, "antiSniping"));
      registerManagedAuction(created);
      changed("AUCTION_UPDATED", created);
      return envelope(created);
    }

    Auction auction = findAuction(text(params, "auctionId"));
    switch (type) {
      case "GET_AUCTION", "SUBSCRIBE" -> {
        return envelope(auction);
      }
      case "GET_HISTORY" -> {
        return historyPage(auction, params);
      }
      case "UPDATE_AUCTION" -> {
        requireOwnerOrAdmin(user, auction);
        if (params.has("version") && !params.get("version").isJsonNull()) {
          long expectedVersion = number(params, "version", 0L, Long.MAX_VALUE);
          if (auction.getVersion() != expectedVersion) {
            fail("CONFLICT", "Phiên đã thay đổi bởi thao tác khác; hãy tải lại");
          }
        }
        Duration currentDuration = Duration.between(auction.getStartTime(), auction.getEndTime());
        Instant newStart =
            params.has("startDelaySeconds") && !params.get("startDelaySeconds").isJsonNull()
                ? Instant.now()
                    .plusSeconds(number(params, "startDelaySeconds", 0L, MAX_SCHEDULE_SECONDS))
                : auction.getStartTime();
        long durationSeconds =
            params.has("durationSeconds") && !params.get("durationSeconds").isJsonNull()
                ? number(params, "durationSeconds", 1L, MAX_SCHEDULE_SECONDS)
                : Math.max(1L, currentDuration.getSeconds());
        boolean antiSniping =
            params.has("antiSniping") && !params.get("antiSniping").isJsonNull()
                ? bool(params, "antiSniping")
                : auction.isAntiSniping();
        try {
          Item replacement = buildItem(params);
          auction.update(replacement, newStart, newStart.plusSeconds(durationSeconds), antiSniping);
          itemDao.save(replacement);
        } catch (AuctionException e) {
          throw new ApiException("CONFLICT", e.getMessage());
        }
      }
      case "DELETE_AUCTION" -> {
        requireOwnerOrAdmin(user, auction);
        if ((auction.getStatus() != AuctionStatus.OPEN
                && auction.getStatus() != AuctionStatus.CANCELED)
            || !auction.getHistory().isEmpty()) {
          fail("CONFLICT", "Chỉ xóa phiên nháp hoặc đã hủy chưa có lượt đặt giá");
        }
        auctions.remove(auction.getId());
        persist();
        emit("AUCTION_DELETED", auction);
        JsonObject out = new JsonObject();
        out.addProperty("deletedId", auction.getId());
        out.addProperty("auctionId", auction.getId());
        return out;
      }
      case "START_AUCTION" -> {
        requireOwnerOrAdmin(user, auction);
        try {
          auction.startNow(Instant.now());
        } catch (AuctionException e) {
          throw new ApiException("CONFLICT", e.getMessage());
        }
      }
      case "CANCEL_AUCTION" -> {
        requireOwnerOrAdmin(user, auction);
        try {
          auction.changeStatus(AuctionStatus.CANCELED);
        } catch (AuctionException e) {
          throw new ApiException("CONFLICT", e.getMessage());
        }
      }
      case "PAY_AUCTION" -> {
        if (!user.getId().equals(auction.getLeaderId())) {
          fail("FORBIDDEN", "Chỉ người thắng cuộc mới có thể xác nhận thanh toán");
        }
        try {
          auction.changeStatus(AuctionStatus.PAID);
        } catch (AuctionException e) {
          throw new ApiException("CONFLICT", e.getMessage());
        }
      }
      case "PLACE_BID" -> {
        requireRole(user, Role.BIDDER);
        long amount = number(params, "amount", 1L, Auction.MAX_AMOUNT);
        try {
          auction.placeBid(user.getId(), amount, Instant.now());
        } catch (InvalidBidException e) {
          throw new ApiException(ErrorCode.INVALID_BID, e.getMessage());
        } catch (AuctionClosedException e) {
          throw new ApiException(ErrorCode.AUCTION_CLOSED, e.getMessage());
        }
        changed("NEW_BID", auction);
        return envelope(auction);
      }
      case "AUTO_BID" -> {
        requireRole(user, Role.BIDDER);
        long maxBid = number(params, "maxBid", 1L, Auction.MAX_AMOUNT);
        long increment = number(params, "increment", 1L, Auction.MAX_AMOUNT);
        try {
          auction.configureAutoBid(user.getId(), maxBid, increment, Instant.now());
        } catch (InvalidBidException e) {
          throw new ApiException(ErrorCode.INVALID_BID, e.getMessage());
        } catch (AuctionClosedException e) {
          throw new ApiException(ErrorCode.AUCTION_CLOSED, e.getMessage());
        }
        changed("NEW_BID", auction);
        return envelope(auction);
      }
      case "REMOVE_AUTO_BID" -> {
        requireRole(user, Role.BIDDER);
        auction.removeAutoBid(user.getId());
      }
      default -> fail(ErrorCode.BAD_REQUEST, "Loại yêu cầu không được hỗ trợ: " + type);
    }

    changed("AUCTION_UPDATED", auction);
    return envelope(auction);
  }

  /**
   * Opens scheduled {@code OPEN} auctions and closes expired {@code RUNNING} ones on server time.
   */
  public synchronized void tick() {
    if (storageFailed) {
      return;
    }
    Instant now = Instant.now();
    for (Auction auction : auctions.values()) {
      if (auction.getStatus() == AuctionStatus.OPEN && !now.isBefore(auction.getStartTime())) {
        auction.changeStatus(AuctionStatus.RUNNING);
        changed("AUCTION_UPDATED", auction);
      }
      if (auction.closeIfExpired(now)) {
        changed("AUCTION_FINISHED", auction);
      }
    }
  }

  private JsonObject listAuctions(JsonObject params) {
    int offset =
        params.has("offset") && !params.get("offset").isJsonNull()
            ? (int) number(params, "offset", 0L, Integer.MAX_VALUE)
            : 0;
    List<Auction> all =
        auctions.values().stream().sorted(Comparator.comparing(Auction::getId)).toList();
    if (params.has("afterId") && !params.get("afterId").isJsonNull()) {
      String afterId = text(params, "afterId");
      offset = 0;
      while (offset < all.size() && all.get(offset).getId().compareTo(afterId) <= 0) {
        offset++;
      }
    }
    int end = (int) Math.min(all.size(), (long) offset + PAGE_SIZE);
    JsonArray list = new JsonArray();
    for (int i = offset; i < end; i++) {
      list.add(view(all.get(i)));
    }
    JsonObject out = new JsonObject();
    out.add("auctions", list);
    out.addProperty("nextOffset", end < all.size() ? end : -1);
    if (end < all.size()) {
      out.addProperty("nextAfterId", all.get(end - 1).getId());
    } else {
      out.add("nextAfterId", com.google.gson.JsonNull.INSTANCE);
    }
    out.addProperty("total", all.size());
    return out;
  }

  private JsonObject historyPage(Auction auction, JsonObject params) {
    List<BidTransaction> all = auction.getHistory();
    int offset =
        params.has("offset") && !params.get("offset").isJsonNull()
            ? (int) number(params, "offset", 0L, Integer.MAX_VALUE)
            : 0;
    int end = (int) Math.min(all.size(), (long) offset + HISTORY_PAGE_SIZE);
    JsonArray bids = new JsonArray();
    for (int i = offset; i < end; i++) {
      bids.add(bidView(all.get(i)));
    }
    JsonObject out = new JsonObject();
    out.add("history", bids);
    out.addProperty("nextOffset", end < all.size() ? end : -1);
    out.addProperty("total", all.size());
    return out;
  }

  private Item buildItem(JsonObject params) {
    String category = text(params, "category").trim().toUpperCase(Locale.ROOT);
    String name = text(params, "name").trim();
    String description = text(params, "description");
    long startingPrice = number(params, "startingPrice", 1L, Auction.MAX_AMOUNT);
    String extra1 =
        params.has("extra1") && !params.get("extra1").isJsonNull()
            ? text(params, "extra1").trim()
            : "";
    long extra2 =
        params.has("extra2") && !params.get("extra2").isJsonNull()
            ? number(params, "extra2", 0L, MAX_EXTRA2)
            : 0L;

    try {
      return switch (category) {
        case "ELECTRONICS" ->
            ItemFactory.createItem(
                "electronics", name, description, startingPrice, "", 0L, (int) extra2);
        case "ART" ->
            ItemFactory.createItem(
                "art",
                name,
                description,
                startingPrice,
                extra1.isEmpty() ? "Khuyết danh" : extra1,
                0L,
                0);
        case "VEHICLE" ->
            ItemFactory.createItem("vehicle", name, description, startingPrice, "", extra2, 0);
        default -> throw new ApiException(ErrorCode.BAD_REQUEST, "Loại sản phẩm không hợp lệ");
      };
    } catch (IllegalArgumentException e) {
      throw new ApiException(ErrorCode.BAD_REQUEST, e.getMessage());
    }
  }

  private Auction findAuction(String id) {
    Auction auction = auctions.get(id);
    if (auction == null) {
      fail("NOT_FOUND", "Không tìm thấy phiên đấu giá");
    }
    return auction;
  }

  private void requireOwnerOrAdmin(User user, Auction auction) {
    requireRole(user, Role.SELLER, Role.ADMIN);
    if (user.getRole() != Role.ADMIN && !user.getId().equals(auction.getSellerId())) {
      fail("FORBIDDEN", "Phiên đấu giá thuộc người bán khác");
    }
  }

  private void requireRole(User user, Role... allowed) {
    if (!Arrays.asList(allowed).contains(user.getRole())) {
      fail("FORBIDDEN", "Vai trò không có quyền thực hiện thao tác này");
    }
  }

  private void writable() {
    if (storageFailed) {
      fail("STORAGE_ERROR", "Lưu dữ liệu lỗi; dừng ghi, cần khởi động lại server");
    }
  }

  private void persist() {
    if (store == null) {
      return;
    }
    try {
      store.save(new FileStore.State(userDao.findAll(), new ArrayList<>(auctions.values())));
    } catch (IOException e) {
      storageFailed = true;
      throw new ApiException("STORAGE_ERROR", "Không lưu được dữ liệu; không xác nhận thao tác");
    }
  }

  private void changed(String type, Auction auction) {
    persist();
    boolean hasBids = observedBids.remove(auction.getId());
    emit(hasBids ? "NEW_BID" : type, auction);
  }

  private void emit(String type, Auction auction) {
    for (BiConsumer<String, Auction> observer : observers) {
      try {
        observer.accept(type, auction);
      } catch (RuntimeException error) {
        System.err.println("Observer lỗi: " + error.getClass().getSimpleName());
      }
    }
  }

  /** Wraps an auction snapshot in the standard protocol response payload. */
  public synchronized JsonObject envelope(Auction auction) {
    JsonObject out = new JsonObject();
    out.add("auction", view(auction));
    out.addProperty("auctionId", auction.getId());
    return out;
  }

  /** Builds a public, versioned JSON snapshot of an auction without private auto-bid caps. */
  public synchronized JsonObject view(Auction auction) {
    Item item = auction.getItem();
    ItemView itemView = ItemView.from(item);
    String category = itemView.getItemType().toUpperCase(Locale.ROOT);
    JsonObject out = new JsonObject();
    out.addProperty("id", auction.getId());
    out.addProperty("version", auction.getVersion());
    out.addProperty("sellerId", auction.getSellerId());
    out.addProperty("seller", usernameOf(auction.getSellerId()));
    out.addProperty("name", itemView.getName());
    out.addProperty("description", itemView.getDescription());
    out.addProperty("category", category);
    out.addProperty("itemInfo", describeItem(item, category));

    if (item instanceof Electronics electronics) {
      out.addProperty("extra1", "");
      out.addProperty("extra2", electronics.getWarrantyMonths());
    } else if (item instanceof Art art) {
      out.addProperty("extra1", art.getArtist());
      out.addProperty("extra2", 0);
    } else if (item instanceof Vehicle vehicle) {
      out.addProperty("extra1", "");
      out.addProperty("extra2", vehicle.getMileage());
    } else {
      out.addProperty("extra1", "");
      out.addProperty("extra2", 0);
    }

    out.addProperty("startingPrice", itemView.getStartingPrice());
    out.addProperty("currentPrice", auction.getCurrentPrice());
    out.addProperty("status", auction.getStatus().name());
    String leaderId = auction.getLeaderId();
    String leaderName = usernameOf(leaderId);
    out.addProperty("leaderId", leaderId == null ? "" : leaderId);
    out.addProperty("leader", leaderName);
    if (auction.getStatus() == AuctionStatus.FINISHED
        || auction.getStatus() == AuctionStatus.PAID) {
      out.addProperty("winnerId", leaderId == null ? "" : leaderId);
      out.addProperty("winner", leaderName);
    } else {
      out.addProperty("winnerId", "");
      out.addProperty("winner", "");
    }
    out.addProperty("startTime", auction.getStartTime().toString());
    out.addProperty("endTime", auction.getEndTime().toString());
    out.addProperty("antiSniping", auction.isAntiSniping());

    List<BidTransaction> allBids = auction.getHistory();
    out.addProperty("historyCount", allBids.size());
    JsonArray history = new JsonArray();
    int from = Math.max(0, allBids.size() - HISTORY_PAGE_SIZE);
    for (BidTransaction bid : allBids.subList(from, allBids.size())) {
      history.add(bidView(bid));
    }
    out.add("history", history);
    return out;
  }

  private String describeItem(Item item, String category) {
    String base = "[" + category + "] " + item.getName() + " - khởi điểm "
        + item.getStartingPrice() + " VND";
    if (item instanceof Electronics electronics) {
      return base + " | bảo hành " + electronics.getWarrantyMonths() + " tháng";
    }
    if (item instanceof Art art) {
      return base + " | họa sĩ " + art.getArtist();
    }
    if (item instanceof Vehicle vehicle) {
      return base + " | đã đi " + vehicle.getMileage() + " km";
    }
    return base;
  }

  private JsonObject bidView(BidTransaction bid) {
    JsonObject out = new JsonObject();
    out.addProperty("bidderId", bid.getBidderId());
    out.addProperty("bidder", usernameOf(bid.getBidderId()));
    out.addProperty("amount", bid.getAmount());
    out.addProperty("time", bid.getTime().toString());
    return out;
  }

  private String usernameOf(String userId) {
    if (userId == null || userId.isBlank()) {
      return "";
    }
    return userDao.findAll().stream()
        .filter(u -> userId.equals(u.getId()))
        .map(User::getUsername)
        .findFirst()
        .orElse(userId);
  }

  /** Requires a bounded JSON string field from the request payload. */
  public static String text(JsonObject payload, String key) {
    JsonElement element = payload == null ? null : payload.get(key);
    if (element == null
        || !element.isJsonPrimitive()
        || !element.getAsJsonPrimitive().isString()
        || element.getAsString().length() > 4096) {
      throw new ApiException(ErrorCode.BAD_REQUEST, "Trường không hợp lệ: " + key);
    }
    return element.getAsString();
  }

  /** Requires an exact integer within {@code [min, max]}, rejecting decimals or strings. */
  public static long number(JsonObject payload, String key, long min, long max) {
    JsonElement element = payload == null ? null : payload.get(key);
    if (element == null
        || !element.isJsonPrimitive()
        || !element.getAsJsonPrimitive().isNumber()) {
      throw new ApiException(ErrorCode.BAD_REQUEST, "Cần số nguyên: " + key);
    }
    try {
      long value = element.getAsBigDecimal().longValueExact();
      if (value < min || value > max) {
        throw new ArithmeticException();
      }
      return value;
    } catch (ArithmeticException | NumberFormatException ex) {
      throw new ApiException(ErrorCode.BAD_REQUEST, "Số ngoài phạm vi: " + key);
    }
  }

  private static boolean bool(JsonObject payload, String key) {
    JsonElement element = payload == null ? null : payload.get(key);
    if (element == null || element.isJsonNull()) {
      return false;
    }
    if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
      throw new ApiException(ErrorCode.BAD_REQUEST, "Cần giá trị boolean: " + key);
    }
    return element.getAsBoolean();
  }

  private static void fail(String code, String message) {
    throw new ApiException(code, message);
  }
}
