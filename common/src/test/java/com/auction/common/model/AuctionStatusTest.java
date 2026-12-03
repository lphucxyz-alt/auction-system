package com.auction.common.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionStatusTest {

    @Test
    void shouldAllowValidTransitions() {
        assertTrue(AuctionStatus.OPEN.canTransitionTo(AuctionStatus.RUNNING));
        assertTrue(AuctionStatus.OPEN.canTransitionTo(AuctionStatus.CANCELED));

        assertTrue(AuctionStatus.RUNNING.canTransitionTo(AuctionStatus.FINISHED));
        assertTrue(AuctionStatus.RUNNING.canTransitionTo(AuctionStatus.CANCELED));

        assertTrue(AuctionStatus.FINISHED.canTransitionTo(AuctionStatus.PAID));
        assertTrue(AuctionStatus.FINISHED.canTransitionTo(AuctionStatus.CANCELED));
    }

    @Test
    void shouldRejectInvalidTransitions() {
        assertFalse(AuctionStatus.OPEN.canTransitionTo(AuctionStatus.FINISHED));
        assertFalse(AuctionStatus.OPEN.canTransitionTo(AuctionStatus.PAID));

        assertFalse(AuctionStatus.RUNNING.canTransitionTo(AuctionStatus.OPEN));
        assertFalse(AuctionStatus.RUNNING.canTransitionTo(AuctionStatus.PAID));

        assertFalse(AuctionStatus.FINISHED.canTransitionTo(AuctionStatus.OPEN));
        assertFalse(AuctionStatus.FINISHED.canTransitionTo(AuctionStatus.RUNNING));
    }

    @Test
    void paidAndCanceledShouldBeTerminalStates() {
        for (AuctionStatus status : AuctionStatus.values()) {
            assertFalse(AuctionStatus.PAID.canTransitionTo(status));
            assertFalse(AuctionStatus.CANCELED.canTransitionTo(status));
        }
    }

    @Test
    void shouldRejectNullStatus() {
        for (AuctionStatus status : AuctionStatus.values()) {
            assertFalse(status.canTransitionTo(null));
        }
    }
}