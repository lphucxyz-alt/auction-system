package com.auction.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class EchoClient {
    public static void main(String[] args) throws IOException {
        try (Socket socket = new Socket("localhost", 5000)) {

            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream())
            );

            PrintWriter out = new PrintWriter(
                    socket.getOutputStream(), true
            );

            Scanner scanner = new Scanner(System.in);

            System.out.println("Nhap tin nhan (go 'exit' de thoat):");

            // ===== VÒNG LẶP =====
            while (true) {
                String message = scanner.nextLine();

                if (message.equalsIgnoreCase("exit")) {
                    break; // thoat vong lap -> try-with-resources dong socket
                }

                out.println(message);
                String response = in.readLine();
                System.out.println("Server tra loi: " + response);
            }
            // ======================================
        }
    }
}