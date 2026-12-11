package com.auction.server;

import com.auction.server.network.AuctionServer;
import com.auction.server.protocol.Message;
import com.auction.server.protocol.JsonLines;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Week13IntegrationTest {
    private AuctionApplication app;
    private AuctionServer server;
    private Peer peer1;
    private Peer peer2;

    @BeforeEach
    void setup() throws Exception {
        app = new AuctionApplication();
        app.register(object("username", "alice", "password", "123456", "role", "BIDDER"));
        server = new AuctionServer(app, "127.0.0.1", 0);
        server.start();
    }

    @AfterEach
    void cleanup() throws Exception {
        if (peer1 != null) peer1.close();
        if (peer2 != null) peer2.close();
        server.close();
    }

    @Test
    void testKickOutSingleActiveSession() throws Exception {
        // 1. Client 1 đăng nhập
        peer1 = new Peer(server.getPort());
        peer1.ok("LOGIN", object("username", "alice", "password", "123456"));

        // 2. Client 2 đăng nhập CÙNG tài khoản alice
        peer2 = new Peer(server.getPort());
        peer2.ok("LOGIN", object("username", "alice", "password", "123456"));

        // 3. Client 1 phải nhận được thông điệp KICKED_OUT từ Server
        Message kickedMsg = peer1.read();
        assertEquals("KICKED_OUT", kickedMsg.getType());
        assertTrue(kickedMsg.getPayload().get("message").getAsString().contains("thiết bị"));
    }

    private static JsonObject object(String... strings) {
        JsonObject p = new JsonObject();
        for (int i = 0; i < strings.length; i += 2) {
            p.addProperty(strings[i], strings[i + 1]);
        }
        return p;
    }

    static final class Peer implements AutoCloseable {
        final Socket socket;
        final BufferedWriter out;
        final InputStream in;

        Peer(int port) throws Exception {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(5000);
            in = new BufferedInputStream(socket.getInputStream());
            out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        }

        Message read() throws IOException {
            String line = JsonLines.read(in, 4 * 1024 * 1024);
            if (line == null) {
                throw new EOFException();
            }
            return Message.fromJson(line);
        }

        Message call(String type, JsonObject payload) throws Exception {
            String id = UUID.randomUUID().toString();
            out.write(new Message(type, id, payload).toJson());
            out.newLine();
            out.flush();
            while (true) {
                Message response = read();
                if (id.equals(response.getRequestId())) {
                    return response;
                }
            }
        }

        JsonObject ok(String type, JsonObject payload) throws Exception {
            Message response = call(type, payload);
            assertEquals("RESULT", response.getType(), response.toJson());
            return response.getPayload();
        }

        @Override
        public void close() throws IOException {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        }
    }
}