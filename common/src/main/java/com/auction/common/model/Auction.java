package com.auction.common.model;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Aggregate root managing auction lifecycle, thread-safe bidding, auto-bidding, anti-sniping, and
 * observer notifications under a per-auction {@link ReentrantLock}.
 */
public class Auction extends Entity implements Serializable {
  private static final long serialVersionUID = 1L;
  public static final long MAX_AMOUNT = 1_000_000_000_000_000L;
  private static final long ANTI_SNIPING_WINDOW_SECONDS = 10L;
  private static final long ANTI_SNIPING_EXTENSION_SECONDS = 30L;

  private static final ScheduledExecutorService autoCloseScheduler =
      Executors.newScheduledThreadPool(
          Math.max(2, Runtime.getRuntime().availableProcessors()),
          r -> {
            Thread t = new Thread(r, "auction-auto-close");
            t.setDaemon(true);
            return t;
          });

  private Item item;
  private final String sellerId;
  private Instant startTime;
  private Instant endTime;
  private boolean antiSniping;
  private transient ReentrantLock lock = new ReentrantLock();

  private transient List<BidListener> listeners = new CopyOnWriteArrayList<>();
  private transient List<AuctionObserver> observers = new CopyOnWriteArrayList<>();
  private transient boolean serverManagedClock;

  private final List<BidTransaction> history = new ArrayList<>();
  private final Map<String, AutoBid> autoBids = new HashMap<>();
  private long registrationSequence;
  private long version;
  private long bidVersion;
  private AuctionStatus status = AuctionStatus.OPEN;
  private long currentPrice;
  private String leaderId;
  private Bidder currentLeader;
  private String winnerId;
  private Bidder winner;

  private record AutoBid(String bidderId, long maxBid, long increment, long sequence)
      implements Serializable {}

  /**
   * Creates an auction starting immediately and ending at {@code endTime}.
   *
   * @param item item being auctioned
   * @param sellerId seller identifier
   * @param endTime auction closing time
   */
  public Auction(Item item, String sellerId, Instant endTime) {
    this(item, sellerId, Instant.now(), endTime, false);
  }

  /**
   * Creates an auction with explicit start and end times and anti-sniping disabled.
   *
   * @param item item being auctioned
   * @param sellerId seller identifier
   * @param startTime scheduled opening time
   * @param endTime scheduled closing time
   */
  public Auction(Item item, String sellerId, Instant startTime, Instant endTime) {
    this(item, sellerId, startTime, endTime, false);
  }

  /**
   * Creates an auction with validated details and scheduling options.
   *
   * @param item item being auctioned
   * @param sellerId seller identifier
   * @param startTime scheduled opening time
   * @param endTime scheduled closing time
   * @param antiSniping whether late bids extend the closing time
   */
  public Auction(
      Item item, String sellerId, Instant startTime, Instant endTime, boolean antiSniping) {
    super();
    validateAuctionArgs(item, startTime, endTime);
    if (sellerId == null || sellerId.isBlank()) {
      throw new IllegalArgumentException("Thông tin/thời gian phiên không hợp lệ");
    }
    this.item = item;
    this.sellerId = sellerId;
    this.startTime = startTime;
    this.endTime = endTime;
    this.antiSniping = antiSniping;
    this.currentPrice = (long) item.getStartingPrice();
  }

  /**
   * Creates an auction using local date-times and a default seller identifier.
   *
   * @param item item being auctioned
   * @param startTime scheduled opening time
   * @param endTime scheduled closing time
   */
  public Auction(Item item, LocalDateTime startTime, LocalDateTime endTime) {
    this(
        item,
        "seller-default",
        startTime != null ? startTime.atZone(ZoneId.systemDefault()).toInstant() : null,
        endTime != null ? endTime.atZone(ZoneId.systemDefault()).toInstant() : null,
        false);
  }

  private static void validateAuctionArgs(Item item, Instant startTime, Instant endTime) {
    if (item == null
        || startTime == null
        || endTime == null
        || !endTime.isAfter(startTime)
        || !Double.isFinite(item.getStartingPrice())
        || item.getStartingPrice() < 0
        || item.getStartingPrice() > MAX_AMOUNT) {
      throw new IllegalArgumentException("Thông tin/thời gian phiên không hợp lệ");
    }
  }

  private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
    input.defaultReadObject();
    // Reinitialize transient synchronization and observer collections after deserialization.
    this.lock = new ReentrantLock();
    this.listeners = new CopyOnWriteArrayList<>();
    this.observers = new CopyOnWriteArrayList<>();
  }

  /** Registers a {@link BidListener} for accepted bids. */
  public void addListener(BidListener listener) {
    if (listener != null) {
      listeners.add(listener);
    }
  }

  /** Unregisters a previously added {@link BidListener}. */
  public void removeListener(BidListener listener) {
    if (listener != null) {
      listeners.remove(listener);
    }
  }

  /** Registers an {@link AuctionObserver} if not already present. */
  public void addObserver(AuctionObserver observer) {
    if (observer != null && !observers.contains(observer)) {
      observers.add(observer);
    }
  }

  /** Unregisters a previously added {@link AuctionObserver}. */
  public void removeObserver(AuctionObserver observer) {
    if (observer != null) {
      observers.remove(observer);
    }
  }

  /**
   * Controls whether lifecycle opening/closing is driven by the server's {@code tick()} clock
   * instead of the model's internal timer.
   */
  public void setServerManagedClock(boolean serverManagedClock) {
    lock.lock();
    try {
      this.serverManagedClock = serverManagedClock;
    } finally {
      lock.unlock();
    }
  }

  /**
   * Closes this auction if it is {@code RUNNING} and {@code now} has reached or passed {@code
   * endTime}.
   *
   * @param now server evaluation timestamp
   * @return {@code true} if this call transitioned the auction to {@code FINISHED}
   */
  public boolean closeIfExpired(Instant now) {
    if (now == null) {
      throw new IllegalArgumentException("Thời điểm kiểm tra không được null");
    }
    lock.lock();
    try {
      if (this.status == AuctionStatus.RUNNING && !now.isBefore(this.endTime)) {
        finishInternal();
        return true;
      }
      return false;
    } finally {
      lock.unlock();
    }
  }

  /** Transitions an {@code OPEN} auction to {@code RUNNING} and schedules automatic closing. */
  public void start() {
    lock.lock();
    try {
      if (!this.status.canTransitionTo(AuctionStatus.RUNNING)) {
        throw new IllegalStateException(
            "Chỉ có thể chuyển sang RUNNING từ trạng thái OPEN. Trạng thái hiện tại: "
                + this.status);
      }
      this.status = AuctionStatus.RUNNING;
      this.version++;
      scheduleAutoCloseLocked();
    } finally {
      lock.unlock();
    }
  }

  /** Closes the auction if it has not already finished, been paid, or been canceled. */
  public void finish() {
    lock.lock();
    try {
      finishInternal();
    } finally {
      lock.unlock();
    }
  }

  private void finishInternal() {
    if (this.status == AuctionStatus.FINISHED
        || this.status == AuctionStatus.PAID
        || this.status == AuctionStatus.CANCELED) {
      return;
    }
    this.status = AuctionStatus.FINISHED;
    this.winnerId = this.leaderId;
    this.winner = this.currentLeader;
    this.version++;
  }

  /** Marks a finished auction that has a winner as {@code PAID}. */
  public void markPaid() {
    lock.lock();
    try {
      if (!this.status.canTransitionTo(AuctionStatus.PAID)) {
        throw new IllegalStateException("Chỉ có thể chuyển sang PAID từ trạng thái FINISHED");
      }
      if (!hasWinnerLocked()) {
        throw new AuctionException("Không thể thanh toán phiên không có người thắng");
      }
      this.status = AuctionStatus.PAID;
      this.version++;
    } finally {
      lock.unlock();
    }
  }

  /** Cancels an auction unless it has already been paid. */
  public void cancel() {
    lock.lock();
    try {
      if (this.status == AuctionStatus.CANCELED) {
        return;
      }
      if (!this.status.canTransitionTo(AuctionStatus.CANCELED)) {
        throw new IllegalStateException("Không thể hủy phiên đã thanh toán");
      }
      this.status = AuctionStatus.CANCELED;
      this.version++;
    } finally {
      lock.unlock();
    }
  }

  /**
   * Validates and applies a state machine transition under the auction lock.
   *
   * @param newStatus target status
   */
  public void changeStatus(AuctionStatus newStatus) {
    lock.lock();
    try {
      if (!this.status.canTransitionTo(newStatus)) {
        throw new AuctionException("Không thể chuyển " + this.status + " -> " + newStatus);
      }
      if (newStatus == AuctionStatus.PAID && !hasWinnerLocked()) {
        throw new AuctionException("Phiên không có người thắng");
      }
      if (newStatus == AuctionStatus.FINISHED) {
        this.winnerId = this.leaderId;
        this.winner = this.currentLeader;
      }
      this.status = newStatus;
      this.version++;
      if (newStatus == AuctionStatus.RUNNING && this.endTime.isAfter(Instant.now())) {
        scheduleAutoCloseLocked();
      }
    } finally {
      lock.unlock();
    }
  }

  private boolean hasWinnerLocked() {
    return this.winnerId != null || this.winner != null || this.leaderId != null;
  }

  /**
   * Places a bid on behalf of a {@link Bidder} at the current time.
   *
   * @param bidder bidder placing the bid
   * @param amount bid amount in VND (must be a finite whole integer)
   * @throws AuctionClosedException if the auction is not running or has expired
   * @throws InvalidBidException if the bidder or amount is invalid
   */
  public void placeBid(Bidder bidder, double amount)
      throws AuctionClosedException, InvalidBidException {
    if (bidder == null) {
      throw new IllegalArgumentException("Bidder không được null");
    }
    if (!Double.isFinite(amount)) {
      throw new InvalidBidException("Giá đặt không hợp lệ");
    }
    long sanitizedAmount =
        (amount > 0 && amount <= MAX_AMOUNT && amount == Math.rint(amount))
            ? (long) amount
            : -1L;
    placeBidInternal(bidder, bidder.getUsername(), sanitizedAmount, Instant.now());
  }

  /**
   * Places a bid at a specified instant and returns the committed transaction.
   *
   * @param bidderId bidder identifier
   * @param amount bid amount in VND
   * @param now evaluation timestamp
   * @return committed manual bid transaction
   * @throws AuctionClosedException if the auction is not running or has expired
   * @throws InvalidBidException if the bidder or amount is invalid
   */
  public BidTransaction placeBid(String bidderId, long amount, Instant now)
      throws AuctionClosedException, InvalidBidException {
    return placeBidInternal(null, bidderId, amount, now);
  }

  /**
   * Places a bid at the current time and returns the committed transaction.
   *
   * @param bidderId bidder identifier
   * @param amount bid amount in VND
   * @return committed manual bid transaction
   * @throws AuctionClosedException if the auction is not running or has expired
   * @throws InvalidBidException if the bidder or amount is invalid
   */
  public BidTransaction placeBid(String bidderId, long amount)
      throws AuctionClosedException, InvalidBidException {
    return placeBid(bidderId, amount, Instant.now());
  }

  private BidTransaction placeBidInternal(
      Bidder bidderObj, String bidderId, long amount, Instant now)
      throws AuctionClosedException, InvalidBidException {
    if (now == null) {
      throw new IllegalArgumentException("Thời điểm đặt giá không được null");
    }
    List<BidTransaction> accepted = new ArrayList<>();
    double initialPreviousPrice;
    long bidVer;

    lock.lock();
    try {
      validateBiddable(now);
      validateBidderId(bidderId);
      if (amount <= currentPrice || amount > MAX_AMOUNT) {
        throw new InvalidBidException(
            "Giá đặt (" + amount + ") phải lớn hơn giá hiện tại (" + currentPrice + ")");
      }

      initialPreviousPrice = (double) currentPrice;
      acceptInternal(bidderObj, bidderId, amount, now, accepted);
      resolveAutoBids(now, accepted);
      bidVer = ++this.bidVersion;
    } finally {
      lock.unlock();
    }

    notifyAllObservers(accepted, initialPreviousPrice, bidVer);
    return accepted.getFirst();
  }

  /**
   * Registers or updates an automatic proxy bid at the current time.
   *
   * @param bidderId bidder identifier
   * @param maxBid maximum acceptable amount in VND
   * @param increment step increment in VND
   * @throws AuctionClosedException if the auction is not running or has expired
   * @throws InvalidBidException if parameters violate bidding limits
   */
  public void registerAutoBid(String bidderId, long maxBid, long increment)
      throws AuctionClosedException, InvalidBidException {
    configureAutoBid(bidderId, maxBid, increment, Instant.now());
  }

  /**
   * Registers or updates an automatic proxy bid at a given instant, preserving priority for
   * existing auto-bidders.
   *
   * @param bidderId bidder identifier
   * @param maxBid maximum acceptable amount in VND
   * @param increment step increment in VND
   * @param now evaluation timestamp
   * @throws AuctionClosedException if the auction is not running or has expired
   * @throws InvalidBidException if parameters violate bidding limits
   */
  public void configureAutoBid(String bidderId, long maxBid, long increment, Instant now)
      throws AuctionClosedException, InvalidBidException {
    if (now == null) {
      throw new IllegalArgumentException("Thời điểm cấu hình auto-bid không được null");
    }
    List<BidTransaction> accepted = new ArrayList<>();
    double initialPreviousPrice;
    long bidVer = 0L;

    lock.lock();
    try {
      validateBiddable(now);
      validateBidderId(bidderId);
      if (increment <= 0 || increment > MAX_AMOUNT) {
        throw new InvalidBidException("Bước giá phải > 0 và ≤ " + MAX_AMOUNT);
      }
      if (maxBid <= currentPrice || maxBid > MAX_AMOUNT) {
        throw new InvalidBidException(
            "Giá tối đa phải lớn hơn giá hiện tại và ≤ " + MAX_AMOUNT);
      }

      initialPreviousPrice = (double) currentPrice;
      AutoBid previous = autoBids.get(bidderId);
      long sequence = previous == null ? registrationSequence++ : previous.sequence();
      autoBids.put(bidderId, new AutoBid(bidderId, maxBid, increment, sequence));
      version++;
      resolveAutoBids(now, accepted);
      if (!accepted.isEmpty()) {
        bidVer = ++this.bidVersion;
      }
    } finally {
      lock.unlock();
    }

    notifyAllObservers(accepted, initialPreviousPrice, bidVer);
  }

  /**
   * Removes an auto-bid configuration for the given bidder.
   *
   * @param bidderId bidder identifier
   */
  public void removeAutoBid(String bidderId) {
    lock.lock();
    try {
      if (bidderId != null && autoBids.remove(bidderId) != null) {
        version++;
      }
    } finally {
      lock.unlock();
    }
  }

  private void validateBidderId(String bidderId) throws InvalidBidException {
    if (bidderId == null || bidderId.isBlank() || bidderId.equals(sellerId)) {
      throw new InvalidBidException(
          "Bidder không hợp lệ hoặc người bán không được tự đấu giá");
    }
  }

  private void validateBiddable(Instant now) throws AuctionClosedException {
    if (status != AuctionStatus.RUNNING) {
      throw new AuctionClosedException(
          "Phiên đấu giá hiện không ở trạng thái RUNNING. Trạng thái hiện tại: " + status);
    }
    if (now.isBefore(startTime)) {
      throw new AuctionClosedException("Phiên đấu giá chưa bắt đầu: " + startTime);
    }
    if (!now.isBefore(endTime)) {
      finishInternal();
      throw new AuctionClosedException("Phiên đấu giá đã kết thúc lúc " + endTime);
    }
  }

  private void resolveAutoBids(Instant now, List<BidTransaction> accepted) {
    PriorityQueue<AutoBid> queue =
        new PriorityQueue<>(
            Comparator.comparingLong(AutoBid::maxBid)
                .reversed()
                .thenComparingLong(AutoBid::sequence));

    for (AutoBid bid : autoBids.values()) {
      if (bid.maxBid() >= currentPrice) {
        queue.add(bid);
      }
    }
    if (leaderId != null
        && (!autoBids.containsKey(leaderId) || autoBids.get(leaderId).maxBid() < currentPrice)) {
      queue.add(new AutoBid(leaderId, currentPrice, 1, Long.MIN_VALUE));
    }

    AutoBid winnerBid = queue.poll();
    if (winnerBid == null) {
      return;
    }

    AutoBid runnerBid = queue.poll();
    // Caps and increments are <= MAX_AMOUNT (10^15), so sums safely fit in signed 64-bit long.
    long price = currentPrice;
    if (runnerBid != null) {
      price = Math.min(winnerBid.maxBid(), runnerBid.maxBid() + winnerBid.increment());
    }
    if (!winnerBid.bidderId().equals(leaderId)) {
      price = Math.max(price, Math.min(winnerBid.maxBid(), currentPrice + winnerBid.increment()));
    }
    if (price > currentPrice && price <= winnerBid.maxBid()) {
      acceptInternal(null, winnerBid.bidderId(), price, now, accepted);
    }
  }

  private void acceptInternal(
      Bidder bidderObj,
      String bidderId,
      long amount,
      Instant now,
      List<BidTransaction> accepted) {
    this.currentPrice = amount;
    this.leaderId = bidderId;
    this.currentLeader = bidderObj != null ? bidderObj : new Bidder(bidderId, "");

    BidTransaction bid =
        bidderObj != null
            ? new BidTransaction(
                bidderObj, (double) amount, now.atZone(ZoneId.systemDefault()).toLocalDateTime())
            : new BidTransaction(bidderId, amount, now);

    history.add(bid);
    accepted.add(bid);

    if (antiSniping
        && Duration.between(now, endTime)
                .compareTo(Duration.ofSeconds(ANTI_SNIPING_WINDOW_SECONDS))
            <= 0) {
      endTime = now.plusSeconds(ANTI_SNIPING_EXTENSION_SECONDS);
    }
    version++;
  }

  private void scheduleAutoCloseLocked() {
    if (serverManagedClock) {
      return;
    }
    long delayMillis = Duration.between(Instant.now(), endTime).toMillis();
    if (delayMillis <= 0) {
      finishInternal();
    } else {
      autoCloseScheduler.schedule(this::runAutoCloseCheck, delayMillis, TimeUnit.MILLISECONDS);
    }
  }

  private void runAutoCloseCheck() {
    lock.lock();
    try {
      if (serverManagedClock || this.status != AuctionStatus.RUNNING) {
        return;
      }
      Instant now = Instant.now();
      if (!now.isBefore(this.endTime)) {
        finishInternal();
      } else {
        // Re-schedule when anti-sniping or draft restart extended endTime past the previous task.
        scheduleAutoCloseLocked();
      }
    } finally {
      lock.unlock();
    }
  }

  private void notifyAllObservers(
      List<BidTransaction> accepted, double initialPreviousPrice, long bidVer) {
    double prevPrice = initialPreviousPrice;
    for (BidTransaction bid : accepted) {
      for (BidListener listener : listeners) {
        try {
          listener.onNewBid(getId(), bid);
        } catch (RuntimeException ignored) {
          /* Failing observers must never roll back or reject a committed bid. */
        }
      }
      for (AuctionObserver observer : observers) {
        try {
          BidEvent event =
              new BidEvent(
                  this,
                  bid.getBidder(),
                  (double) bid.getAmount(),
                  prevPrice,
                  bid.getBidTime(),
                  bidVer);
          observer.onBidPlaced(event);
        } catch (RuntimeException ignored) {
          /* Failing observers must never roll back or reject a committed bid. */
        }
      }
      prevPrice = (double) bid.getAmount();
    }
  }

  /** Returns the current highest price in VND. */
  public long getCurrentPrice() {
    lock.lock();
    try {
      return currentPrice;
    } finally {
      lock.unlock();
    }
  }

  /** Returns the current highest price as a double for legacy callers. */
  public double getCurrentHighestPrice() {
    return (double) getCurrentPrice();
  }

  /** Returns the item's starting price. */
  public double getStartingPrice() {
    lock.lock();
    try {
      return item.getStartingPrice();
    } finally {
      lock.unlock();
    }
  }

  /** Returns the identifier of the current leading bidder, or null if none. */
  public String getLeaderId() {
    lock.lock();
    try {
      return leaderId;
    } finally {
      lock.unlock();
    }
  }

  /** Returns the current leading {@link Bidder}, or null if no bids have been placed. */
  public Bidder getCurrentLeader() {
    lock.lock();
    try {
      return currentLeader != null
          ? currentLeader
          : (leaderId != null ? new Bidder(leaderId, "") : null);
    } finally {
      lock.unlock();
    }
  }

  /** Returns the winning bidder identifier once the auction finishes, or null. */
  public String getWinnerId() {
    lock.lock();
    try {
      return winnerId;
    } finally {
      lock.unlock();
    }
  }

  /** Returns the winning {@link Bidder} once the auction finishes, or null. */
  public Bidder getWinner() {
    lock.lock();
    try {
      return winner != null ? winner : (winnerId != null ? new Bidder(winnerId, "") : null);
    } finally {
      lock.unlock();
    }
  }

  /** Returns the current lifecycle status of this auction. */
  public AuctionStatus getStatus() {
    lock.lock();
    try {
      return status;
    } finally {
      lock.unlock();
    }
  }

  /** Returns an immutable snapshot of accepted bids in commit order. */
  public List<BidTransaction> getHistory() {
    lock.lock();
    try {
      return List.copyOf(history);
    } finally {
      lock.unlock();
    }
  }

  /** Returns an unmodifiable snapshot of accepted bids in commit order. */
  public List<BidTransaction> getBidHistory() {
    lock.lock();
    try {
      return Collections.unmodifiableList(new ArrayList<>(history));
    } finally {
      lock.unlock();
    }
  }

  /** Returns the scheduled or actual auction start time. */
  public Instant getStartTime() {
    lock.lock();
    try {
      return startTime;
    } finally {
      lock.unlock();
    }
  }

  /** Returns the scheduled or extended auction end time. */
  public Instant getEndTime() {
    lock.lock();
    try {
      return endTime;
    } finally {
      lock.unlock();
    }
  }

  /** Returns the monotonically increasing state version. */
  public long getVersion() {
    lock.lock();
    try {
      return version;
    } finally {
      lock.unlock();
    }
  }

  /** Returns whether anti-sniping deadline extensions are enabled. */
  public boolean isAntiSniping() {
    lock.lock();
    try {
      return antiSniping;
    } finally {
      lock.unlock();
    }
  }

  /** Returns the item being auctioned. */
  public Item getItem() {
    lock.lock();
    try {
      return item;
    } finally {
      lock.unlock();
    }
  }

  public String getSellerId() {
    return sellerId;
  }

  /**
   * Updates draft auction metadata while the auction is still {@code OPEN}, keeping existing
   * anti-sniping setting.
   *
   * @param item replacement item
   * @param newStart new start time
   * @param newEnd new end time
   */
  public void update(Item item, Instant newStart, Instant newEnd) {
    lock.lock();
    try {
      updateInternal(item, newStart, newEnd, this.antiSniping);
    } finally {
      lock.unlock();
    }
  }

  /**
   * Updates draft auction metadata while the auction is still {@code OPEN}.
   *
   * @param item replacement item
   * @param newStart new start time
   * @param newEnd new end time
   * @param antiSniping updated anti-sniping setting
   */
  public void update(Item item, Instant newStart, Instant newEnd, boolean antiSniping) {
    lock.lock();
    try {
      updateInternal(item, newStart, newEnd, antiSniping);
    } finally {
      lock.unlock();
    }
  }

  private void updateInternal(
      Item replacement, Instant newStart, Instant newEnd, boolean antiSniping) {
    if (status != AuctionStatus.OPEN) {
      throw new AuctionException("Chỉ cập nhật được khi OPEN");
    }
    validateAuctionArgs(replacement, newStart, newEnd);
    this.item = replacement;
    this.startTime = newStart;
    this.endTime = newEnd;
    this.antiSniping = antiSniping;
    this.currentPrice = (long) replacement.getStartingPrice();
    this.version++;
  }

  /**
   * Starts an {@code OPEN} draft auction immediately at {@code now} while preserving its configured
   * duration.
   *
   * @param now actual start timestamp
   */
  public void startNow(Instant now) {
    lock.lock();
    try {
      if (now == null) {
        throw new IllegalArgumentException("Thời điểm bắt đầu không được null");
      }
      if (status != AuctionStatus.OPEN) {
        throw new AuctionException("Chỉ startNow() được khi OPEN");
      }
      Duration duration = Duration.between(startTime, endTime);
      this.startTime = now;
      this.endTime = now.plus(duration);
      this.status = AuctionStatus.RUNNING;
      this.version++;
      if (this.endTime.isAfter(Instant.now())) {
        scheduleAutoCloseLocked();
      }
    } finally {
      lock.unlock();
    }
  }

  /** Returns a concise human-readable summary of this auction's current state. */
  public String printInfo() {
    lock.lock();
    try {
      return "Phiên " + item.getName() + " | giá " + currentPrice + " | " + status;
    } finally {
      lock.unlock();
    }
  }
}
