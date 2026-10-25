package com.auction.server.dao;
import com.auction.common.model.User;
import java.util.List;

public interface UserDao {
    void save(User user); // Thêm hoặc cập nhật
    User findByUsername(String username); // Tìm theo tên
    List<User> findAll(); // Lấy tất cả
    boolean existsByUsername(String username); // Kiểm tra tên đã có chưa
}