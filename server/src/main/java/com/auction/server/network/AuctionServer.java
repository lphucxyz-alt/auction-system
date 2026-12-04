package com.auction.server.network;

import com.auction.common.exception.*;
import com.auction.common.model.Auction;
import com.auction.common.model.User;
import com.auction.server.ApiException;
import com.auction.server.AuctionApplication;
import com.auction.server.protocol.*;
import com.google.gson.JsonObject;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

public final class AuctionServer implements AutoCloseable {
  private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;
  private static final int MAX_PENDING_OUTPUT_BYTES = 8 * 1024 * 1024;
  private final AuctionApplication app;
  private final ServerSocket server;
  private final ExecutorService workers = Executors.newCachedThreadPool();
  private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor();
  private final Set<Session> sessions = ConcurrentHashMap.newKeySet();
  private volatile boolean closed;
  private final BiConsumer<String, Auction> observer;

  public AuctionServer(AuctionApplication app, String host, int port) throws IOException {
    this.app = app;
    server = new ServerSocket();
    server.setReuseAddress(true);
    server.bind(new InetSocketAddress(host, port));
    observer = (type, auction) -> {
      if (closed) return;
      JsonObject payload = app.envelope(auction);
      for (Session session : sessions) {
        if (type.equals("AUCTION_DELETED")) session.subscriptions.remove(auction.getId());
        if (session.user == null) continue;
        session.send(new Message(type.equals("AUCTION_DELETED") ? type : "AUCTION_UPDATED", null, payload));
        if (!type.equals("AUCTION_UPDATED") && !type.equals("AUCTION_DELETED") && session.subscriptions.contains(auction.getId())) {
          session.send(new Message(type, null, payload));
        }
      }
    };
    app.addObserver(observer);
  }

  public int getPort() { return server.getLocalPort(); }

  public void start() {
    clock.scheduleAtFixedRate(() -> {
      try { app.tick(); } catch (RuntimeException e) { System.err.println("Clock: " + e.getMessage()); }
    }, 0, 100, TimeUnit.MILLISECONDS);

    workers.submit(() -> {
      while (!closed) {
        try {
          Socket socket = server.accept();
          if (sessions.size() >= 64) { socket.close(); continue; }
          socket.setTcpNoDelay(true);
          socket.setSoTimeout(5 * 60 * 1000);
          Session session = new Session(socket);
          sessions.add(session);
          workers.submit(session::run);
        } catch (IOException e) {
          if (!closed) System.err.println("Accept: " + e.getMessage());
        }
      }
    });
  }

  private final class Session {
    private final Socket socket;
    private final BlockingQueue<byte[]> output = new ArrayBlockingQueue<>(256);
    private final AtomicLong pendingOutputBytes = new AtomicLong();
    private final Set<String> subscriptions = ConcurrentHashMap.newKeySet();
    private volatile User user;
    private volatile boolean ended;

    Session(Socket socket) { this.socket = socket; }

    void send(Message message) {
      if (ended) return;
      byte[] frame = (message.toJson() + "\n").getBytes(StandardCharsets.UTF_8);
      if (frame.length > MAX_RESPONSE_BYTES + 1) { disconnect(); return; }
      long retained = pendingOutputBytes.addAndGet(frame.length);
      if (retained > MAX_PENDING_OUTPUT_BYTES || ended || !output.offer(frame)) {
        pendingOutputBytes.addAndGet(-frame.length);
        disconnect();
      }
    }

    void kick(String reason) {
      JsonObject payload = new JsonObject();
      payload.addProperty("message", reason);
      send(new Message(MessageType.KICKED_OUT, null, payload));
      user = null;
      subscriptions.clear();
      workers.submit(() -> {
        try { Thread.sleep(150); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        disconnect();
      });
    }

    void disconnect() {
      ended = true;
      try { socket.close(); } catch (IOException ignored) {}
    }

    void run() {
      Future<?> writer = workers.submit(() -> {
        try {
          OutputStream out = new BufferedOutputStream(socket.getOutputStream());
          while (!ended) {
            byte[] frame = output.take();
            try { out.write(frame); out.flush(); } finally { pendingOutputBytes.addAndGet(-frame.length); }
          }
        } catch (IOException | InterruptedException e) { disconnect(); }
      });

      try (InputStream input = new BufferedInputStream(socket.getInputStream())) {
        String line;
        while (!ended && (line = JsonLines.read(input)) != null) {
          Message request = null;
          try {
            request = Message.fromJson(line);
            if (request.getRequestId() == null || request.getRequestId().length() > 100) {
              throw new ApiException("BAD_REQUEST", "Cần requestId dài tối đa 100 ký tự");
            }
            JsonObject result = dispatch(request);
            send(Message.result(request.getRequestId(), result));
          } catch (ApiException e) { error(request, e.getCode(), e.getMessage());
          } catch (AuthenticationException e) { error(request, "AUTH_FAILED", e.getMessage());
          } catch (Exception e) { error(request, "INTERNAL", "Lỗi xử lý yêu cầu"); }
        }
      } catch (IOException ignored) {
      } finally {
        disconnect();
        subscriptions.clear();
        sessions.remove(this);
        writer.cancel(true);
      }
    }

    JsonObject dispatch(Message request) {
      String type = request.getType();
      JsonObject p = request.getPayload();
      return switch (type) {
        case "LOGIN" -> {
          if (user != null) throw new ApiException("CONFLICT", "Đã đăng nhập");
          String uname = AuctionApplication.text(p, "username");
          String pass = AuctionApplication.text(p, "password");
          User authenticated = app.login(uname, pass);
          for (Session other : sessions) {
            if (other != this && other.user != null && other.user.getId().equals(authenticated.getId())) {
              other.kick("Tài khoản vừa được đăng nhập từ thiết bị khác.");
            }
          }
          user = authenticated;
          JsonObject out = new JsonObject();
          out.add("user", AuctionApplication.userView(user));
          yield out;
        }
        case "LOGOUT" -> {
          user = null;
          subscriptions.clear();
          yield new JsonObject();
        }
        case "SUBSCRIBE" -> {
          synchronized (app) {
            JsonObject out = app.execute(user, type, p);
            if (subscriptions.size() >= 100 && !subscriptions.contains(AuctionApplication.text(p, "auctionId"))) {
              throw new ApiException("CONFLICT", "Tối đa 100 subscriptions");
            }
            subscriptions.add(AuctionApplication.text(p, "auctionId"));
            yield out;
          }
        }
        case "UNSUBSCRIBE" -> {
          subscriptions.remove(AuctionApplication.text(p, "auctionId"));
          yield new JsonObject();
        }
        default -> app.execute(user, type, p);
      };
    }

    void error(Message request, String code, String text) {
      send(Message.error(request == null ? null : request.getRequestId(), code, text));
    }
  }

  @Override
  public void close() throws IOException {
    if (closed) return;
    closed = true;
    app.removeObserver(observer);
    server.close();
    clock.shutdownNow();
    sessions.forEach(Session::disconnect);
    workers.shutdownNow();
  }
}
