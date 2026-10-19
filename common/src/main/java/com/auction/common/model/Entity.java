
package com.auction.common.model;

import java.io.Serializable;
import java.util.UUID;

public abstract class Entity implements Serializable {
    private final String id;

    protected Entity() {
        this.id = UUID.randomUUID().toString();
    }

    public String getId() {
        return id;
    }
}

