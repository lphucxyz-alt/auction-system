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

public class Auction extends Entity implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final long MAX_AMOUNT = 1_000_000_000_000_000L;

    private Item item;
    private final String sellerId;
    private Instant startTime;
    private Instant endTime;
    private boolean antiSniping;
    private final transient ReentrantLock lock = new ReentrantLock();

    private transient List<BidListener> listeners = new
            CopyOnWriteArrayList<>();
    private transient List<AuctionObserver> observers = new
            CopyOnWriteArrayList<>();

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

    private static final ScheduledExecutorService autoCloseScheduler =
            Executors.newScheduledThreadPool(
                    Math.max(2,
                            Runtime.getRuntime().availableProcessors()),
                    r -> {
                        Thread t = new Thread(r,
                                "auction-auto-close");
                        t.setDaemon(true);
                        return t;
                    });

    private record AutoBid(String bidderId, long maxBid, long
    increment, long sequence)
            implements Serializable {}

    public Auction(Item item, String sellerId, Instant endTime) {
        this(item, sellerId, Instant.now(), endTime, false);
    }

    public Auction(
            Item item, String sellerId, Instant startTime, Instant
                    endTime, boolean antiSniping) {
        super();
        if (item == null
                || sellerId == null
                || sellerId.isBlank()
                || startTime == null
                || endTime == null
                || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thông tin/thời gian phiên không hợp lệ");
        }
        this.item = item;
        this.sellerId = sellerId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.antiSniping = antiSniping;
        this.currentPrice = (long) item.getStartingPrice();
    }

    public Auction(Item item, LocalDateTime startTime, LocalDateTime
            endTime) {
        this(
                item,
                "seller-default",
                startTime != null ?
                        startTime.atZone(ZoneId.systemDefault()).toInstant() :
                        null,
                endTime != null ?
                        endTime.atZone(ZoneId.systemDefault()).toInstant() :
                        null,
                false);
    }

    private void readObject(ObjectInputStream input) throws
            IOException, ClassNotFoundException {
        input.defaultReadObject();
        listeners = new CopyOnWriteArrayList<>();
        observers = new CopyOnWriteArrayList<>();
    }

    public void addListener(BidListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(BidListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    public void addObserver(AuctionObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void removeObserver(AuctionObserver observer) {
        if (observer != null) {
            observers.remove(observer);
        }
    }

    public void start() {
        lock.lock();
        try {
            if (this.status != AuctionStatus.OPEN) {
                throw new IllegalStateException(
                        "Chỉ có thể chuyển sang RUNNING từ trạng thái OPEN. Trạng thái hiện tại: " + this.status);
            }
            this.status = AuctionStatus.RUNNING;
            scheduleAutoCloseLocked();
        } finally {
            lock.unlock();
        }
    }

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
    }

    public void markPaid() {
        lock.lock();
        try {
            if (this.status != AuctionStatus.FINISHED) {
                throw new IllegalStateException("Chỉ có thể chuyển sang PAID từ trạng thái FINISHED");
            }
            if (this.winnerId == null && this.winner == null) {
                throw new AuctionException("Không thể thanh toán phiên không có người thắng");
            }
            this.status = AuctionStatus.PAID;
        } finally {
            lock.unlock();
        }
    }

    public void cancel() {
        lock.lock();
        try {
            if (this.status == AuctionStatus.PAID) {
                throw new IllegalStateException("Không thể hủy phiên đã thanh toán");
            }
            this.status = AuctionStatus.CANCELED;
        } finally {
            lock.unlock();
        }
    }

    public void changeStatus(AuctionStatus newStatus) {
        lock.lock();
        try {
            if (newStatus == null) throw new
                    IllegalArgumentException("Status không được null");
            if (this.status == newStatus) return;

            switch (newStatus) {
                case RUNNING -> {
                    if (this.status != AuctionStatus.OPEN) {
                        throw new AuctionException("Không thể sang RUNNING từ " + this.status);
                    }
                    start();
                }
                case FINISHED -> {
                    if (this.status != AuctionStatus.RUNNING) {
                        throw new AuctionException("Không thể sang FINISHED từ " + this.status);
                    }
                    finish();
                }
                case PAID -> markPaid();
                case CANCELED -> cancel();
                default -> throw new AuctionException("Không thể chuyển về trạng thái: " + newStatus);
            }
        } finally {
            lock.unlock();
        }
    }

    public void placeBid(Bidder bidder, double amount)
            throws AuctionClosedException, InvalidBidException {
        if (bidder == null) {
            throw new IllegalArgumentException("Bidder không được null");
        }
        if (!Double.isFinite(amount)) {
            throw new InvalidBidException("Giá đặt không hợp lệ");
        }
        placeBidInternal(bidder, bidder.getUsername(), (long) amount,
                Instant.now());
    }

    public void placeBid(String bidderId, long amount, Instant now)
            throws AuctionClosedException, InvalidBidException {
        placeBidInternal(null, bidderId, amount, now);
    }

    public void placeBid(String bidderId, long amount)
            throws AuctionClosedException, InvalidBidException {
        placeBid(bidderId, amount, Instant.now());
    }

    private void placeBidInternal(Bidder bidderObj, String bidderId,
                                  long amount, Instant now)
            throws AuctionClosedException, InvalidBidException {
        List<BidTransaction> accepted = new ArrayList<>();
        double previousPrice;
        long bidVer;

        lock.lock();
        try {
            validateBiddable(now);
            if (bidderId == null || bidderId.isBlank() ||
                    bidderId.equals(sellerId)) {
                throw new InvalidBidException("Bidder không hợp lệ hoặc người bán không được tự đấu giá");
            }
            if (amount <= currentPrice || amount > MAX_AMOUNT) {
                throw new InvalidBidException(
                        "Giá đặt (" + amount + ") phải lớn hơn giá hiện tại (" + currentPrice + ")");
            }

            previousPrice = (double) currentPrice;
            acceptInternal(bidderObj, bidderId, amount, now,
                    accepted);
            resolveAutoBids(now, accepted);
            bidVer = ++this.bidVersion;
        } finally {
            lock.unlock();
        }

        notifyAllObservers(accepted, previousPrice, bidVer);
    }

    public void registerAutoBid(String bidderId, long maxBid, long
            increment)
            throws AuctionClosedException, InvalidBidException {
        configureAutoBid(bidderId, maxBid, increment, Instant.now());
    }

    public void configureAutoBid(String bidderId, long maxBid, long
            increment, Instant now)
            throws AuctionClosedException, InvalidBidException {
        List<BidTransaction> accepted = new ArrayList<>();
        double previousPrice;
        long bidVer;

        lock.lock();
        try {
            validateBiddable(now);
            if (bidderId == null || bidderId.isBlank() ||
                    bidderId.equals(sellerId)) {
                throw new InvalidBidException("Bidder không hợp lệ");
            }
            if (increment <= 0) {
                throw new InvalidBidException("Bước giá phải > 0");
            }
            if (maxBid <= currentPrice || maxBid > MAX_AMOUNT) {
                throw new InvalidBidException("Giá tối đa phải lớn hơn giá hiện tại");
            }

            previousPrice = (double) currentPrice;
            autoBids.put(bidderId, new AutoBid(bidderId, maxBid,
                    increment, ++registrationSequence));
            resolveAutoBids(now, accepted);
            bidVer = ++this.bidVersion;
        } finally {
            lock.unlock();
        }

        notifyAllObservers(accepted, previousPrice, bidVer);
    }

    public void removeAutoBid(String bidderId) {
        lock.lock();
        try {
            autoBids.remove(bidderId);
        } finally {
            lock.unlock();
        }
    }

    private void validateBiddable(Instant now) throws
            AuctionClosedException {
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

    private void resolveAutoBids(Instant now, List<BidTransaction>
            accepted) {
        PriorityQueue<AutoBid> queue =
                new PriorityQueue<>(
                        Comparator.comparingLong(AutoBid::maxBid)
                                .reversed()
                                .thenComparingLong(AutoBid::sequence))
                ;

        for (AutoBid bid : autoBids.values()) {
            if (bid.maxBid() >= currentPrice) {
                queue.add(bid);
            }
        }
        if (leaderId != null
                && (!autoBids.containsKey(leaderId) ||
                autoBids.get(leaderId).maxBid() < currentPrice)) {
            queue.add(new AutoBid(leaderId, currentPrice, 1,
                    Long.MIN_VALUE));
        }

        AutoBid winnerBid = queue.poll();
        if (winnerBid == null) return;

        AutoBid runnerBid = queue.poll();
        long price = currentPrice;
        if (runnerBid != null) {
            price = Math.min(winnerBid.maxBid(), runnerBid.maxBid() +
                    winnerBid.increment());
        }
        if (!winnerBid.bidderId().equals(leaderId)) {
            price = Math.max(price, Math.min(winnerBid.maxBid(),
                    currentPrice + winnerBid.increment()));
        }
        if (price > currentPrice && price <= winnerBid.maxBid()) {
            acceptInternal(null, winnerBid.bidderId(), price, now,
                    accepted);
        }
    }

    private void acceptInternal(
            Bidder bidderObj, String bidderId, long amount, Instant
                    now, List<BidTransaction> accepted) {
        this.currentPrice = amount;
        this.leaderId = bidderId;
        this.currentLeader = bidderObj != null ? bidderObj : new
                Bidder(bidderId, "");

        BidTransaction bid =
                bidderObj != null
                        ? new BidTransaction(bidderObj, (double)
                        amount,
                        now.atZone(ZoneId.systemDefault()).toLocalDateTime())
                        : new BidTransaction(bidderId, amount, now);

        history.add(bid);
        accepted.add(bid);

        if (antiSniping && Duration.between(now,
                endTime).compareTo(Duration.ofSeconds(10)) <= 0) {
            endTime = now.plusSeconds(30);
        }
        version++;
    }

    private void scheduleAutoCloseLocked() {
        long delayMillis = Duration.between(Instant.now(),
                endTime).toMillis();
        if (delayMillis <= 0) {
            finishInternal();
        } else {
            autoCloseScheduler.schedule(this::finish, delayMillis,
                    TimeUnit.MILLISECONDS);
        }
    }

    private void notifyAllObservers(List<BidTransaction> accepted,
                                    double previousPrice, long bidVer) {
        for (BidTransaction bid : accepted) {
            for (BidListener listener : listeners) {
                try {
                    listener.onNewBid(getId(), bid);
                } catch (RuntimeException ignored) {
                }
            }
            for (AuctionObserver observer : observers) {
                try {
                    BidEvent event =
                            new BidEvent(
                                    this,
                                    bid.getBidder(),
                                    (double) bid.getAmount(),
                                    previousPrice,
                                    bid.getBidTime(),
                                    bidVer);
                    observer.onBidPlaced(event);
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    public long getCurrentPrice() {
        lock.lock();
        try {
            return currentPrice;
        } finally {
            lock.unlock();
        }
    }

    public double getCurrentHighestPrice() {
        return (double) getCurrentPrice();
    }

    public double getStartingPrice() {
        return (double) item.getStartingPrice();
    }

    public String getLeaderId() {
        lock.lock();
        try {
            return leaderId;
        } finally {
            lock.unlock();
        }
    }

    public Bidder getCurrentLeader() {
        lock.lock();
        try {
            return currentLeader != null ? currentLeader : (leaderId
                    != null ? new Bidder(leaderId, "") : null);
        } finally {
            lock.unlock();
        }
    }

    public String getWinnerId() {
        lock.lock();
        try {
            return winnerId;
        } finally {
            lock.unlock();
        }
    }

    public Bidder getWinner() {
        lock.lock();
        try {
            return winner != null ? winner : (winnerId != null ? new
                    Bidder(winnerId, "") : null);
        } finally {
            lock.unlock();
        }
    }

    public AuctionStatus getStatus() {
        lock.lock();
        try {
            return status;
        } finally {
            lock.unlock();
        }
    }

    public List<BidTransaction> getHistory() {
        lock.lock();
        try {
            return List.copyOf(history);
        } finally {
            lock.unlock();
        }
    }

    public List<BidTransaction> getBidHistory() {
        lock.lock();
        try {
            return Collections.unmodifiableList(new
                    ArrayList<>(history));
        } finally {
            lock.unlock();
        }
    }

    public Instant getStartTime() {
        lock.lock();
        try {
            return startTime;
        } finally {
            lock.unlock();
        }
    }

    public Instant getEndTime() {
        lock.lock();
        try {
            return endTime;
        } finally {
            lock.unlock();
        }
    }

    public long getVersion() {
        lock.lock();
        try {
            return version;
        } finally {
            lock.unlock();
        }
    }

    public boolean isAntiSniping() {
        lock.lock();
        try {
            return antiSniping;
        } finally {
            lock.unlock();
        }
    }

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

    public void update(Item item, Instant newStart, Instant newEnd,
                       boolean antiSniping) {
        lock.lock();
        try {
            if (status != AuctionStatus.OPEN) {
                throw new AuctionException("Chỉ cập nhật được khi OPEN");
            }
            if (item == null || newStart == null || newEnd == null ||
                    !newEnd.isAfter(newStart)) {
                throw new IllegalArgumentException("Thông tin cập nhật không hợp lệ");
            }
            this.item = item;
            this.startTime = newStart;
            this.endTime = newEnd;
            this.antiSniping = antiSniping;
            this.currentPrice = (long) item.getStartingPrice();
        } finally {
            lock.unlock();
        }
    }

    public void startNow(Instant now) {
        lock.lock();
        try {
            if (status != AuctionStatus.OPEN) {
                throw new AuctionException("Chỉ startNow() được khi OPEN");
            }
            if (!now.isAfter(startTime)) {
                throw new AuctionException("now phải sau startTime hiện tại");
            }
            Duration d = Duration.between(startTime, endTime);
            this.startTime = now;
            this.endTime = now.plus(d);
            this.status = AuctionStatus.RUNNING;
            scheduleAutoCloseLocked();
        } finally {
            lock.unlock();
        }
    }

    public String printInfo() {
        return "Phiên " + item.getName() + " | giá " +
                getCurrentPrice() + " | " + getStatus();
    }
}