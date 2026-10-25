package com.auction.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerMain {
    public static void main(String[] args) throws IOException {
        ServerSocket server = new ServerSocket(5000); // tao server socket
        // ExecutorService thay cho new Thread(...) — co san pool quan ly luong (task #1)
        ExecutorService pool = Executors.newFixedThreadPool(10);
        System.out.println("server dang chay");

        while (true) { // lap lai quy trinh nhan ket noi moi
            Socket client = server.accept(); // cho den khi co client ket noi
            System.out.println("co client ket noi");
            // giao client cho pool xu ly — pool se chay ClientHandler.run() tren 1 luong trong pool
            pool.submit(new ClientHandler(client));
        }
    }
}