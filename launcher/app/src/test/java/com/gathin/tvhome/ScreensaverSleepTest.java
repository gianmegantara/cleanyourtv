package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ScreensaverSleepTest {
    @Test
    public void cyclesThroughOfferedDelays() {
        assertEquals(5, ScreensaverSleep.next(0));
        assertEquals(10, ScreensaverSleep.next(5));
        assertEquals(15, ScreensaverSleep.next(10));
        assertEquals(30, ScreensaverSleep.next(15));
        assertEquals(0, ScreensaverSleep.next(30));
        assertEquals(0, ScreensaverSleep.next(99));
    }

    @Test
    public void choicesStartWithOff() {
        assertEquals(0, ScreensaverSleep.CHOICES[0]);
        assertEquals(5, ScreensaverSleep.CHOICES.length);
    }
}
