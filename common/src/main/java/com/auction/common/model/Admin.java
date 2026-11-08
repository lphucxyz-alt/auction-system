
package com.auction.common.model;

public class Admin extends User {

    public Admin(String username, String email, String passwordHash) {
        super(username, email, passwordHash, Role.ADMIN);
    }

    public Admin(String username, String passwordHash) {
        this(username, username + "@auction.local", passwordHash);
    }
}
