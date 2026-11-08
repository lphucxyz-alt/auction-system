package com.auction.common.model;

public class Seller extends User {
    public Seller(String username, String email, String passwordHash) {
        super(username, email, passwordHash, Role.SELLER);
    }
<<<<<<< HEAD

=======
>>>>>>> origin/feature/domain-model
    public Seller(String username, String passwordHash) {
        this(username, username + "@auction.local", passwordHash);
    }
}
