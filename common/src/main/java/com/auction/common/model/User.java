package com.auction.common.model;

public abstract class User {
    private String id;
    private String username;
    private String passwordHash; // Mật khẩu đã băm, KHÔNG lưu mật khẩu thô
    private Role role;

    public User(String id, String username, String passwordHash, Role role) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    // Các hàm getter để lấy dữ liệu
    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
}