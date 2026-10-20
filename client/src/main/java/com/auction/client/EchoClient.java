package com.auction.client;
import java.io.*;// reader, wirter, inputstream...
import java.net.*;//cong cu mang:socket, server socket, inetAdress...
import java.util.Scanner;//doc input

public class EchoClient {
    public static void main(String[] args) throws IOException {
        try (Socket socket = new Socket("localhost", 5000)) { //try:tự động đóng socket,tao kết nối socket

            BufferedReader in = new BufferedReader( // công cụ đọc tin nhắn Server gửi về
                    new InputStreamReader(socket.getInputStream())
            );

            PrintWriter out = new PrintWriter( // gui tin nhan den server
                    socket.getOutputStream(), true
            );

            Scanner scanner = new Scanner(System.in);

            System.out.println("nhap tin nhan");
            String message = scanner.nextLine();

            out.println(message);

            String response = in.readLine();
            System.out.println("Server tra loi:" + response);
        }
    }
}
