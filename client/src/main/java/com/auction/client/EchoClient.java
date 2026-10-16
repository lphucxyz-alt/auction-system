package com.auction.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * Echo Client - Gửi tin nhắn đến server và nhận phản hồi.
 */
public class EchoClient {

    private static final String HOST = "localhost";
    private static final int PORT = 4444;

    public static void main(String[] args) {
        System.out.println("[CLIENT] Đang kết nối đến " + HOST + ":" + PORT + "...");

        try (
            // Kết nối đến server
            Socket socket = new Socket(HOST, PORT);
            // "Ống" gửi dữ liệu đến server
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            // "Ống" đọc dữ liệu từ server trả về
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            // "Ống" đọc dữ liệu bạn gõ vào từ bàn phím
            BufferedReader stdIn = new BufferedReader(new InputStreamReader(System.in))
        ) {
            System.out.println("[CLIENT] ✅ Đã kết nối!");
            System.out.println("[CLIENT] 💬 Gõ tin nhắn rồi Enter (gõ 'bye' để thoát):");
            System.out.println("─────────────────────────────────────");

            String userInput;
            while ((userInput = stdIn.readLine()) != null) {
                // Thoát nếu gõ "bye"
                if ("bye".equalsIgnoreCase(userInput.trim())) {
                    System.out.println("[CLIENT] 👋 Tạm biệt!");
                    break;
                }

                // Gửi tin nhắn đến server
                out.println(userInput);

                // Đọc phản hồi từ server và in ra
                String response = in.readLine();
                System.out.println("[CLIENT] 🔊 Server trả lời: " + response);
            }
        } catch (IOException e) {
            System.err.println("[CLIENT] ❌ Lỗi: " + e.getMessage());
            System.err.println("[CLIENT] Kiểm tra xem EchoServer đã chạy chưa?");
        }
    }
}