package com.auction.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientHandler implements Runnable {
    private final Socket client; // moi handler giu 1 socket cua 1 client

    public ClientHandler(Socket client) {
        this.client = client;
    }

    @Override
    public void run() {
        try (Socket socket = client) {
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()) // nhan tin nhan
            );
            PrintWriter out = new PrintWriter(
                    socket.getOutputStream(), true // cong cu gui phan hoi
            );

            // vong lap doc nhieu dong tren cung 1 ket noi (task #2)
            // khi client dong ket noi thi readLine() tra ve null -> thoat vong
            String line;
            while ((line = in.readLine()) != null) {
                System.out.println("Nhan: " + line);
                out.println(EchoServer.echo(line)); // echo lai cho client
            }
        } catch (IOException e) {
            System.out.println("Loi ket noi");
        }
    }
}