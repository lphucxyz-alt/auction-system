
package com.auction.common.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {

    @Test
    void shouldReturnSameInstance() {
        AppConfig config1 = AppConfig.getInstance();
        AppConfig config2 = AppConfig.getInstance();

        assertSame(config1, config2);
    }

    @Test
    void shouldReturnApplicationName() {
        AppConfig config = AppConfig.getInstance();

        assertEquals("Online Auction", config.getApplicationName());
    }
}
