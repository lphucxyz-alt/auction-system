package com.auction.server.network;

import com.auction.common.exception.AuthenticationException;
import com.auction.common.exception.InvalidArgumentException;
import com.auction.common.model.Auction;
import com.auction.common.model.AuctionException;
import com.auction.common.model.User;
import com.auction.server.ApiException;
import com.auction.server.AuctionApplication;
import com.auction.server.protocol.ErrorCode;
import com.auction.server.protocol.JsonLines;
import com.auction.server.protocol.Message;
import com.auction.server.protocol.MessageType;
import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

/** Multi-client TCP socket controller with bounded per-session queues and realtime event push. */
public final class AuctionServer implements AutoCloseable {
  private static final int MAX_SESSIONS = 64;
  private static final int MAX_SUBSCRIPTIONS = 100;
  private static final int MAX_REQUEST_ID_LENGTH = 100;
  private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;
  private static final int MAX_PENDING_OUTPUT_BYTES = 8 * 1024 * 1024;
  private static final int SOCKET_TIMEOUT_MILLIS = 5 * 60 * 1000;

  private final AuctionApplication app;
  private final ServerSocket server;
  private final ExecutorService workers = Executors.newCachedThreadPool();
  private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor();
  private final Set<Session> sessions = ConcurrentHashMap.newKeySet();
  private volatile boolean closed;
  private final BiConsumer<String, Auction> observer;

  /** Binds the TCP socket server and registers its realtime observer with {@code app}. */
  public AuctionServer(AuctionApplication app, String host, int port) throws IOException {
    this.app = app;
    server = new ServerSocket();
    try {
      server.setReuseAddress(true);
      server.bind(new InetSocketAddress(host, port));
    } catch (IOException | RuntimeException bindError) {
      try {
        server.close();
      } catch (IOException cleanupError) {
        bindError.addSuppressed(cleanupError);
      }
      throw bindError;
    }
    observer =
        (type, auction) -> {
          if (closed) {
            return;
          }
          JsonObject payload = app.envelope(auction);
          for (Session session : sessions) {
            if (MessageType.AUCTION_DELETED.equals(type)) {
              session.subscriptions.remove(auction.getId());
            }
            if (session.user == null) {
              continue;
            }
            session.send(
                new Message(
                    MessageType.AUCTION_DELETED.equals(type) ? type : MessageType.AUCTION_UPDATED,
                    null,
                    payload));
            if (!MessageType.AUCTION_UPDATED.equals(type)
                && !MessageType.AUCTION_DELETED.equals(type)
                && session.subscriptions.contains(auction.getId())) {
              session.send(new Message(type, null, payload));
            }
          }
        };
    app.addObserver(observer);
  }

  public int getPort() {
    return server.getLocalPort();
  }

  /** Starts the scheduled auction lifecycle clock and asynchronous client accept loop. */
  public void start() {
    clock.scheduleAtFixedRate(
        () -> {
          try {
            app.tick();
          } catch (RuntimeException e) {
            System.err.println("Clock: " + e.getMessage());
          }
        },
        0,
        100,
        TimeUnit.MILLISECONDS);
    workers.submit(
        () -> {
          while (!closed) {
            try {
              Socket socket = server.accept();
              if (sessions.size() >= MAX_SESSIONS) {
                socket.close();
                continue;
              }
              socket.setTcpNoDelay(true);
              socket.setSoTimeout(SOCKET_TIMEOUT_MILLIS);
              Session session = new Session(socket);
              sessions.add(session);
              workers.submit(session::run);
            } catch (IOException e) {
              if (!closed) {
                System.err.println("Accept: " + e.getMessage());
              }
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
    private volatile boolean kicked;

    Session(Socket socket) {
      this.socket = socket;
    }

    void send(Message message) {
      if (ended) {
        return;
      }
      byte[] frame = (message.toJson() + "\n").getBytes(StandardCharsets.UTF_8);
      if (frame.length > MAX_RESPONSE_BYTES + 1) {
        disconnect();
        return;
      }
      long retained = pendingOutputBytes.addAndGet(frame.length);
      if (retained > MAX_PENDING_OUTPUT_BYTES || ended || !output.offer(frame)) {
        pendingOutputBytes.addAndGet(-frame.length);
        disconnect();
      }
    }

    void kick(String reason) {
      JsonObject payload = new JsonObject();
      payload.addProperty("message", reason);
      kicked = true;
      user = null;
      subscriptions.clear();
      send(new Message(MessageType.KICKED_OUT, null, payload));
      workers.submit(
          () -> {
            try {
              Thread.sleep(150);
            } catch (InterruptedException ignored) {
              Thread.currentThread().interrupt();
            }
            disconnect();
          });
    }

    void disconnect() {
      ended = true;
      try {
        socket.close();
      } catch (IOException ignored) {
        // The socket has already been closed.
      }
    }

    void run() {
      Future<?> writer =
          workers.submit(
              () -> {
                try {
                  OutputStream out = new BufferedOutputStream(socket.getOutputStream());
                  while (!ended) {
                    byte[] frame = output.take();
                    try {
                      out.write(frame);
                      out.flush();
                    } finally {
                      pendingOutputBytes.addAndGet(-frame.length);
                    }
                  }
                } catch (IOException | InterruptedException e) {
                  disconnect();
                }
              });
      try (InputStream input = new BufferedInputStream(socket.getInputStream())) {
        String line;
        while (!ended && (line = JsonLines.read(input)) != null) {
          Message request = null;
          try {
            request = Message.fromJson(line);
            if (request.getRequestId() == null
                || request.getRequestId().isEmpty()
                || request.getRequestId().length() > MAX_REQUEST_ID_LENGTH) {
              throw new ApiException(
                  ErrorCode.BAD_REQUEST, "Cần requestId dài tối đa 100 ký tự");
            }
            synchronized (app) {
              if (kicked) {
                throw new ApiException(ErrorCode.NOT_LOGGED_IN, "Phiên đăng nhập đã kết thúc");
              }
              JsonObject result = dispatch(request);
              send(Message.result(request.getRequestId(), result));
            }
          } catch (ApiException e) {
            error(request, e.getCode(), e.getMessage());
          } catch (AuthenticationException e) {
            error(request, ErrorCode.AUTH_FAILED, e.getMessage());
          } catch (AuctionException e) {
            error(request, ErrorCode.CONFLICT, e.getMessage());
          } catch (InvalidArgumentException
              | IllegalArgumentException
              | IllegalStateException e) {
            error(request, ErrorCode.BAD_REQUEST, "Dữ liệu không hợp lệ: " + e.getMessage());
          } catch (RuntimeException e) {
            error(request, ErrorCode.INTERNAL, "Lỗi xử lý yêu cầu");
          }
        }
      } catch (IOException ignored) {
        // EOF, oversized frames, timeouts, and disconnects release resources in finally.
      } finally {
        disconnect();
        subscriptions.clear();
        sessions.remove(this);
        writer.cancel(true);
      }
    }

    private void setReadTimeout(int millis) {
      try {
        socket.setSoTimeout(millis);
      } catch (java.net.SocketException ex) {
        throw new IllegalStateException("Kết nối đã đóng", ex);
      }
    }

    JsonObject dispatch(Message request) {
      String type = request.getType();
      JsonObject p = request.getPayload();
      return switch (type) {
        case MessageType.REGISTER -> {
          JsonObject out = new JsonObject();
          out.add("user", AuctionApplication.userView(app.register(p)));
          yield out;
        }
        case MessageType.LOGIN -> {
          if (user != null) {
            throw new ApiException(ErrorCode.CONFLICT, "Đã đăng nhập; hãy đăng xuất trước");
          }
          String uname = AuctionApplication.text(p, "username");
          String pass = AuctionApplication.text(p, "password");
          User authenticated = app.login(uname, pass);
          for (Session other : sessions) {
            if (other != this
                && !other.ended
                && other.user != null
                && other.user.getId().equals(authenticated.getId())) {
              other.kick("Tài khoản vừa được đăng nhập từ một thiết bị/terminal khác.");
            }
          }
          setReadTimeout(0);
          user = authenticated;
          JsonObject out = new JsonObject();
          out.add("user", AuctionApplication.userView(user));
          yield out;
        }
        case MessageType.LOGOUT -> {
          setReadTimeout(SOCKET_TIMEOUT_MILLIS);
          user = null;
          subscriptions.clear();
          yield new JsonObject();
        }
        case MessageType.SUBSCRIBE -> {
          JsonObject out = app.execute(user, type, p);
          String auctionId = AuctionApplication.text(p, "auctionId");
          if (subscriptions.size() >= MAX_SUBSCRIPTIONS && !subscriptions.contains(auctionId)) {
            throw new ApiException(ErrorCode.CONFLICT, "Tối đa 100 subscriptions");
          }
          subscriptions.add(auctionId);
          yield out;
        }
        case MessageType.UNSUBSCRIBE -> {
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
    if (closed) {
      return;
    }
    closed = true;
    app.removeObserver(observer);
    server.close();
    clock.shutdownNow();
    sessions.forEach(Session::disconnect);
    workers.shutdownNow();
    try {
      clock.awaitTermination(5, TimeUnit.SECONDS);
      workers.awaitTermination(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
