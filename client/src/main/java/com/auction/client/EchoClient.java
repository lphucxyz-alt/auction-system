package com.auction.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** Simple console client for testing echo messages against a local server. */
public final class EchoClient {
  private EchoClient() {}

  /**
   * Starts the interactive console echo client loop.
   *
   * @param args command-line arguments
   * @throws IOException if a socket or I/O error occurs
   */
  public static void main(String[] args) throws IOException {
    try (Socket socket = new Socket("localhost", 5000);
         BufferedReader in =
             new BufferedReader(
                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
         PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
         Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
      System.out.println("Nhập tin nhắn (gõ 'exit' để thoát):");
      while (scanner.hasNextLine()) {
        String message = scanner.nextLine();
        if (message.equalsIgnoreCase("exit")) {
          break;
        }
        out.println(message);
        System.out.println("Server trả lời: " + in.readLine());
      }
    }
  }
}
