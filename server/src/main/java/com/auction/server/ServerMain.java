package com.auction.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerMain {
    public static void main(String[] args) throws IOException {
        ServerSocket server = new ServerSocket(5000);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        System.out.println("server dang chay");

        while (true) {
            Socket client = server.accept();
            System.out.println("co client ket noi");
            pool.submit(new ClientHandler(client));
        }
    }
}