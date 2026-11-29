package com.auction.server;

import com.auction.server.network.AuctionServer;
import java.io.IOException;
import java.nio.file.Path;

public class ServerMain {
    public static void main(String[] args) throws Exception {
        // Khởi tạo kho dữ liệu (từ Tuần 9)
        com.auction.server.dao.FileStore store = new com.auction.server.dao.FileStore(Path.of("data"));
        
        // Khởi tạo Application (Mock)
        AuctionApplication app = new AuctionApplication();
        
        // Khởi động Server (từ Tuần 10)
        AuctionServer server = new AuctionServer(app, "127.0.0.1", 5000);
        server.start();
        
        System.out.println("Auction Server đang chạy tại cổng " + server.getPort());
        
        // Giữ cho luồng chính chạy mãi mãi
        Thread.currentThread().join();
    }
}