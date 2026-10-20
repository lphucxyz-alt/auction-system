package com.auction.server;

import java.io.*;//reader, inputstream..
import java.net.*;//socket,inetAdress..
import java.util.Scanner;

public class EchoServer{
    public static void main(String[] args) throws IOException {
        ServerSocket server = new ServerSocket(5000);//tao server socket
        System.out.println("server dang chay");
        while(true){ // lap lai quy trinh nhan ket noi moi
            Socket client  = server.accept();// cho den khi co client ket noi
            System.out.println("co client ket noi");
            new Thread(() -> handleClient(client)).start();//tạo luồng mới, thực hiện xử lý client đó
        }


    }
    private static void handleClient(Socket client){//ham xu ly client
        try(Socket socket = client){
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream())//nhan tin nhan
            );
            PrintWriter out = new PrintWriter(
                    socket.getOutputStream(),true// cong cu gui phan hoi

            );
            String message = in.readLine();
            if(message != null){
                System.out.println("Nhan:"+message);
                out.println(message);

            }
        } catch (IOException e){
            System.out.println("Loi ket noi");
        }
    }
}