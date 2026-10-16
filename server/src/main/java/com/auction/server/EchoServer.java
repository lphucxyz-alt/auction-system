package com.auction.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Echo Server - Nhận tin nhắn từ client và gửi trả lại y hệt.
 * Hỗ trợ NHIỀU client kết nối cùng lúc bằng ExecutorService (thread pool).
 */
public class EchoServer {

    private static final int PORT = 4444;

    public static void main(String[] args) {
        // Thread pool: mỗi client được xử lý trên 1 thread riêng
        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("[SERVER] ✅ Đang chạy trên cổng " + PORT);
            System.out.println("[SERVER] Chờ client kết nối...");

            // Vòng lặp vô hạn: chấp nhận từng client một
            while (true) {
                Socket clientSocket = serverSocket.accept();
                String clientId = clientSocket.getInetAddress() + ":" + clientSocket.getPort();
                System.out.println("[SERVER] 🎉 Client mới kết nối: " + clientId);

                // Giao việc xử lý client này cho 1 thread trong pool
                pool.submit(() -> handleClient(clientSocket, clientId));
            }
        } catch (IOException e) {
            System.err.println("[SERVER] ❌ Lỗi: " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }

    /**
     * Xử lý 1 client: đọc từng dòng, gửi trả lại dòng đó.
     */
    private static void handleClient(Socket socket, String clientId) {
        try (
            // "Ống" để gửi dữ liệu đến client
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            // "Ống" để đọc dữ liệu từ client
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()))
        ) {
            String line;
            // Đọc từng dòng cho đến khi client ngắt kết nối
            while ((line = in.readLine()) != null) {
                System.out.println("[SERVER] 📩 Nhận từ " + clientId + ": " + line);
                out.println("ECHO: " + line);
            }
        } catch (IOException e) {
            System.err.println("[SERVER] ❌ Lỗi với client " + clientId + ": " + e.getMessage());
        } finally {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            System.out.println("[SERVER] 👋 Client " + clientId + " đã ngắt kết nối");
        }
    }
}