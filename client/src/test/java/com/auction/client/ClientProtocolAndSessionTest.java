package com.auction.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auction.client.protocol.JsonLines;
import com.auction.client.protocol.Message;
import com.auction.common.model.AuctionStatus;
import com.auction.common.model.Role;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ClientProtocolAndSessionTest {

    @AfterEach
    void resetSession() {
        ClientSession.close();
    }

    @Test
    void jsonLinesReadsLinesAndHandlesErrors() throws Exception {
        ByteArrayInputStream cleanInput =
                new ByteArrayInputStream("{\"type\":\"PING\"}\n{\"type\":\"PONG\"}\n".getBytes(StandardCharsets.UTF_8));
        assertEquals("{\"type\":\"PING\"}", JsonLines.read(cleanInput));
        assertEquals("{\"type\":\"PONG\"}", JsonLines.read(cleanInput));
        assertNull(JsonLines.read(cleanInput));

        ByteArrayInputStream truncatedInput =
                new ByteArrayInputStream("{\"type\":\"PARTIAL\"".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> JsonLines.read(truncatedInput));

        ByteArrayInputStream oversizedInput =
                new ByteArrayInputStream("abcdef\n".getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> JsonLines.read(oversizedInput, 4));
    }

    @Test
    void clientSessionManagesUserAndConnectionLifecycle() throws Exception {
        assertNull(ClientSession.connection());
        assertNull(ClientSession.user());
        assertEquals("", ClientSession.userId());
        assertEquals("", ClientSession.username());
        assertEquals(Role.BIDDER, ClientSession.role());
        assertFalse(ClientSession.isConnected());

        JsonObject user = new JsonObject();
        user.addProperty("id", "u-10");
        user.addProperty("username", "alice");
        user.addProperty("role", "SELLER");

        try (ServerSocket serverSocket = new ServerSocket(0)) {
            Thread acceptThread =
                    new Thread(
                            () -> {
                                try (Socket client = serverSocket.accept()) {
                                    Thread.sleep(200);
                                } catch (Exception ignored) {
                                    // Server socket closed during test teardown.
                                }
                            });
            acceptThread.setDaemon(true);
            acceptThread.start();

            AuctionConnection conn = new AuctionConnection("127.0.0.1", serverSocket.getLocalPort());
            ClientSession.open(conn, user);
            assertEquals(conn, ClientSession.connection());
            assertEquals("u-10", ClientSession.userId());
            assertEquals("alice", ClientSession.username());
            assertEquals(Role.SELLER, ClientSession.role());
            assertTrue(ClientSession.isConnected());

            ClientSession.close();
            assertNull(ClientSession.connection());
            assertNull(ClientSession.user());
            assertFalse(ClientSession.isConnected());
            acceptThread.join(1000);
        }

        JsonObject invalidRoleUser = new JsonObject();
        invalidRoleUser.addProperty("role", "UNKNOWN_ROLE");
        ClientSession.open(null, invalidRoleUser);
        assertEquals(Role.BIDDER, ClientSession.role());
    }

    @Test
    void auctionConnectionHandlesRequestsEventsAndErrors() throws Exception {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AuctionConnection("127.0.0.1", 1, 0));

        try (ServerSocket serverSocket = new ServerSocket(0)) {
            AtomicReference<String> receivedRequestId = new AtomicReference<>();

            Thread serverThread =
                    new Thread(
                            () -> {
                                try (Socket client = serverSocket.accept();
                                     BufferedReader reader =
                                             new BufferedReader(
                                                     new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                                     BufferedWriter writer =
                                             new BufferedWriter(
                                                     new OutputStreamWriter(
                                                             client.getOutputStream(), StandardCharsets.UTF_8))) {
                                    String reqLine = reader.readLine();
                                    if (reqLine != null) {
                                        Message reqMsg = Message.fromJson(reqLine);
                                        receivedRequestId.set(reqMsg.getRequestId());

                                        JsonObject eventPayload = new JsonObject();
                                        eventPayload.addProperty("info", "hello");
                                        writer.write(new Message("EVENT", null, eventPayload).toJson());
                                        writer.newLine();

                                        JsonObject resPayload = new JsonObject();
                                        resPayload.addProperty("ok", true);
                                        writer.write(new Message("RESULT", reqMsg.getRequestId(), resPayload).toJson());
                                        writer.newLine();
                                        writer.flush();
                                    }
                                } catch (Exception ignored) {
                                    // Socket closed after response.
                                }
                            });
            serverThread.setDaemon(true);
            serverThread.start();

            AtomicReference<Message> eventReceived = new AtomicReference<>();
            try (AuctionConnection conn =
                         new AuctionConnection("127.0.0.1", serverSocket.getLocalPort(), 3000)) {
                conn.onEvent(eventReceived::set);
                JsonObject payload = new JsonObject();
                payload.addProperty("action", "PING");

                CompletableFuture<JsonObject> future = conn.request("PING", payload);
                JsonObject response = future.get(3, TimeUnit.SECONDS);

                assertNotNull(receivedRequestId.get());
                assertTrue(response.get("ok").getAsBoolean());
                assertNotNull(eventReceived.get());
                assertEquals("EVENT", eventReceived.get().getType());

                conn.close();
                assertTrue(conn.isClosed());
                assertThrows(
                        ExecutionException.class,
                        () -> conn.request("PING", payload).get(1, TimeUnit.SECONDS));
            }
            serverThread.join(1000);
        }

        try (ServerSocket slowServer = new ServerSocket(0)) {
            Thread holdThread =
                    new Thread(
                            () -> {
                                try (Socket client = slowServer.accept()) {
                                    Thread.sleep(500);
                                } catch (Exception ignored) {
                                    // Closed on timeout.
                                }
                            });
            holdThread.setDaemon(true);
            holdThread.start();

            try (AuctionConnection slowConn =
                         new AuctionConnection("127.0.0.1", slowServer.getLocalPort(), 50)) {
                ExecutionException ex =
                        assertThrows(
                                ExecutionException.class,
                                () -> slowConn.request("SLOW", new JsonObject()).get(2, TimeUnit.SECONDS));
                assertTrue(ex.getCause() instanceof TimeoutException);
            }
            holdThread.join(1000);
        }
    }

    @Test
    void auctionViewModelParsesJsonAndHandlesInvalidStatus() {
        JsonObject json = new JsonObject();
        json.addProperty("id", "auc-1");
        json.addProperty("version", 2L);
        json.addProperty("name", "Laptop");
        json.addProperty("description", "Gaming");
        json.addProperty("category", "ELECTRONICS");
        json.addProperty("sellerId", "s-1");
        json.addProperty("seller", "Seller One");
        json.addProperty("startingPrice", 10_000_000L);
        json.addProperty("currentPrice", 12_500_000L);
        json.addProperty("status", "RUNNING");
        json.addProperty("leaderId", "b-1");
        json.addProperty("leader", "Bidder One");

        AuctionViewModel vm = AuctionViewModel.fromJson(json);
        assertEquals("auc-1", vm.getId());
        assertEquals(2L, vm.getVersion());
        assertEquals("Laptop", vm.getItemName());
        assertEquals("Laptop", vm.itemNameProperty().get());
        assertEquals(12_500_000.0, vm.getCurrentHighestPrice());
        assertEquals(12_500_000.0, vm.currentHighestPriceProperty().get());
        assertEquals(AuctionStatus.RUNNING, vm.getStatus());
        assertEquals(AuctionStatus.RUNNING, vm.statusProperty().get());
        assertTrue(AuctionViewModel.formatVnd(12_500_000L).contains("VNĐ"));

        JsonObject invalidStatus = new JsonObject();
        invalidStatus.addProperty("status", "INVALID_STATUS");
        vm.applyJson(invalidStatus);
        assertEquals(AuctionStatus.RUNNING, vm.getStatus());
        assertThrows(Exception.class, () -> Message.fromJson("not-json"));
    }
}
