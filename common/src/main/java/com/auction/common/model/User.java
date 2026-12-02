
package com.auction.common.model;

public abstract class User extends Entity {

    private static final long serialVersionUID = 1L;

    private final String username;
    private String email;
    private String passwordHash;
    private final Role role;

    protected User(String username, String email,
                   String passwordHash, Role role) {
        super();
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setPassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Role getRole() {
        return role;
    }
}
