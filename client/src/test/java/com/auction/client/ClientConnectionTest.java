package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.client.protocol.JsonLines;
import com.auction.client.protocol.Message;
import com.auction.client.protocol.MessageType;
import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;

class ClientConnectionTest {
    @Test
    void correlatesOutOfOrderResponsesAndPropagatesRemoteErrors() throws Exception {
        try (ServerSocket fakeServer = new ServerSocket(0)) {
            Thread peer =
                    new Thread(
                            () -> {
                                try (Socket client = fakeServer.accept();
                                     InputStream in = new BufferedInputStream(client.getInputStream());
                                     BufferedWriter out =
                                             new BufferedWriter(
                                                     new OutputStreamWriter(
                                                             client.getOutputStream(), StandardCharsets.UTF_8))) {
                                    Message first = Message.fromJson(JsonLines.read(in));
                                    Message second = Message.fromJson(JsonLines.read(in));

                                    // Reply to SECOND request first, then FIRST request as ERROR
                                    JsonObject okPayload = new JsonObject();
                                    okPayload.addProperty("step", "second");
                                    out.write(Message.result(second.getRequestId(), okPayload).toJson() + "\n");
                                    out.write(
                                            Message.error(first.getRequestId(), "INVALID_BID", "Giá quá thấp").toJson()
                                                    + "\n");
                                    out.flush();
                                } catch (Exception ignored) {
                                    // Closed on exit.
                                }
                            });
            peer.setDaemon(true);
            peer.start();

            try (AuctionConnection conn = new AuctionConnection("127.0.0.1", fakeServer.getLocalPort())) {
                CompletableFuture<JsonObject> f1 = conn.request(MessageType.PLACE_BID, new JsonObject());
                CompletableFuture<JsonObject> f2 =
                        conn.request(MessageType.LIST_AUCTIONS, new JsonObject());

                assertEquals("second", f2.get(3, TimeUnit.SECONDS).get("step").getAsString());
                ExecutionException ex =
                        assertThrows(ExecutionException.class, () -> f1.get(3, TimeUnit.SECONDS));
                AuctionConnection.RemoteException remote =
                        assertInstanceOf(AuctionConnection.RemoteException.class, ex.getCause());
                assertEquals("INVALID_BID", remote.getCode());
            }
        }
    }

    @Test
    void notifiesDisconnectCallbackAndFailsPendingFutureOnTimeoutOrDrop() throws Exception {
        try (ServerSocket silentServer = new ServerSocket(0)) {
            Thread peer =
                    new Thread(
                            () -> {
                                try (Socket accepted = silentServer.accept()) {
                                    Thread.sleep(500);
                                } catch (Exception ignored) {
                                    // Closed.
                                }
                            });
            peer.setDaemon(true);
            peer.start();

            CountDownLatch disconnectLatch = new CountDownLatch(1);
            try (AuctionConnection conn =
                         new AuctionConnection("127.0.0.1", silentServer.getLocalPort(), 150)) {
                conn.onDisconnect(err -> disconnectLatch.countDown());
                CompletableFuture<JsonObject> pending =
                        conn.request(MessageType.LIST_AUCTIONS, new JsonObject());

                ExecutionException ex =
                        assertThrows(ExecutionException.class, () -> pending.get(3, TimeUnit.SECONDS));
                assertInstanceOf(TimeoutException.class, ex.getCause());
                assertTrue(disconnectLatch.await(3, TimeUnit.SECONDS));
            }
        }
    }
}
