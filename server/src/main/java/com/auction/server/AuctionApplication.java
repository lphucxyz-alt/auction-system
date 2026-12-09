package com.auction.server;

import com.auction.common.model.Auction;
import com.auction.common.model.Bidder;
import com.auction.common.model.User;
import com.auction.server.dao.FileStore;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public class AuctionApplication {
    // Dùng Map để lưu User, đảm bảo cùng 1 username thì luôn trả về cùng 1 ID
    private final Map<String, User> users = new ConcurrentHashMap<>();

    public AuctionApplication(FileStore store) {}
    public AuctionApplication() {}
    public void seedDemo() {}
    public void bootstrap(String adminName, String adminPassword) {}

    public User register(JsonObject p) { 
        String uname = text(p, "username");
        return users.computeIfAbsent(uname, k -> new Bidder(k, "dummy_hash"));
    }

    public User login(String username, String password) { 
        // Trả về user cũ nếu đã đăng nhập, hoặc tạo mới nếu chưa có (ID sẽ cố định)
        return users.computeIfAbsent(username, k -> new Bidder(k, "dummy_hash"));
    }

    public JsonObject execute(User user, String type, JsonObject payload) { 
        if ("AUTO_BID".equals(type)) {
            JsonObject res = new JsonObject();
            JsonObject auction = new JsonObject();
            if (payload.has("auctionId")) {
                auction.addProperty("id", payload.get("auctionId").getAsString());
            }
            auction.addProperty("name", "Camera Giả Lập");
            auction.addProperty("currentPrice", 100);
            res.add("auction", auction);
            return res;
        }
        return new JsonObject(); 
    }
    
    public void addObserver(BiConsumer<String, Auction> observer) {}
    public void removeObserver(BiConsumer<String, Auction> observer) {}
    public JsonObject envelope(Auction auction) { return new JsonObject(); }
    public void tick() {}
    
    public static JsonObject userView(User user) { 
        JsonObject u = new JsonObject();
        if (user != null) {
            u.addProperty("id", user.getId());
            u.addProperty("username", user.getUsername());
            u.addProperty("role", user.getRole().name());
        }
        return u; 
    }
    
    public static String text(JsonObject p, String key) { 
        return p.has(key) ? p.get(key).getAsString() : ""; 
    }
}