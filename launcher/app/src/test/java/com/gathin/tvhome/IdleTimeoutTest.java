package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class IdleTimeoutTest {
    @Test
    public void minutesFromMilliseconds() {
        assertEquals(5, IdleTimeout.minutes(300000));
        assertEquals(10, IdleTimeout.minutes(600000));
        assertEquals(1, IdleTimeout.minutes(60000));
        assertEquals(-1, IdleTimeout.minutes(Integer.MAX_VALUE));
    }

    @Test
    public void nextWrapsThroughChoices() {
        assertEquals(2, IdleTimeout.next(1));
        assertEquals(5, IdleTimeout.next(2));
        assertEquals(10, IdleTimeout.next(5));
        assertEquals(15, IdleTimeout.next(10));
        assertEquals(30, IdleTimeout.next(15));
        assertEquals(1, IdleTimeout.next(30));
        assertEquals(5, IdleTimeout.next(3));
    }
}
