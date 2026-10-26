package com.auction.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientHandler implements Runnable {
    private final Socket client;

    public ClientHandler(Socket client) {
        this.client = client;
    }

    @Override
    public void run() {
        try (Socket socket = client) {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream())
            );
            PrintWriter out = new PrintWriter(
                    socket.getOutputStream(), true
            );

            String line;
            while ((line = in.readLine()) != null) {
                System.out.println("Nhan: " + line);
                out.println(EchoServer.echo(line));
            }
        } catch (IOException e) {
            System.out.println("Loi ket noi");
        }
    }
}