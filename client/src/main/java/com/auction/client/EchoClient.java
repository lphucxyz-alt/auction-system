package com.auction.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class EchoClient {
    public static void main(String[] args) throws IOException {
        try (Socket socket = new Socket("localhost", 5000)) { // tao ket noi socket

            BufferedReader in = new BufferedReader( // cong cu doc tin nhan Server gui ve
                    new InputStreamReader(socket.getInputStream())
            );

            PrintWriter out = new PrintWriter( // gui tin nhan den server
                    socket.getOutputStream(), true
            );

            Scanner scanner = new Scanner(System.in);

            System.out.println("Nhap tin nhan (go 'exit' de thoat):");
            while (true) { // gui nhieu dong tren cung 1 ket noi
                String message = scanner.nextLine();
                if (message.equalsIgnoreCase("exit")) {
                    break; // thoat khoi vong lap -> try-with-resources tu dong dong socket
                }
                out.println(message);
                String response = in.readLine(); // cho server tra loi
                System.out.println("Server tra loi: " + response);
            }
        }
    }
}