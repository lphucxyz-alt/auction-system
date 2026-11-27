package com.auction.server;

import com.auction.common.model.Auction;
import com.auction.common.model.User;
import com.auction.server.protocol.Message;
import com.google.gson.JsonObject;
import java.util.function.BiConsumer;

// LƯU Ý: Đây là bản Mock (giả lập) để Vai C có thể chạy được Server.
// Khi bạn A/B hoàn thiện class AuctionApplication thật, hãy xóa file này đi.
public class AuctionApplication {
    public User register(JsonObject p) { return null; }
    public User login(String username, String password) { return null; }
    public JsonObject execute(User user, String type, JsonObject payload) { return new JsonObject(); }
    public void addObserver(BiConsumer<String, Auction> observer) {}
    public void removeObserver(BiConsumer<String, Auction> observer) {}
    public JsonObject envelope(Auction auction) { return new JsonObject(); }
    public void tick() {}
    public static JsonObject userView(User user) { return new JsonObject(); }
    public static String text(JsonObject p, String key) { return p.has(key) ? p.get(key).getAsString() : ""; }
}
