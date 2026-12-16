package com.gathin.tvhome;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RecentAppsTest {
    @Test
    public void newestFirstAndDeduplicated() {
        List<String> current = Arrays.asList("a", "b", "c");
        assertEquals(Arrays.asList("b", "a", "c"), RecentApps.add(current, "b", 8));
        assertEquals(Arrays.asList("d", "a", "b", "c"), RecentApps.add(current, "d", 8));
    }

    @Test
    public void capsAtMax() {
        List<String> current = Arrays.asList("a", "b", "c");
        assertEquals(Arrays.asList("x", "a", "b"), RecentApps.add(current, "x", 3));
        List<String> full = Arrays.asList("1", "2", "3", "4", "5", "6", "7", "8", "9");
        List<String> capped = RecentApps.add(full, "x", RecentApps.MAX);
        assertEquals(RecentApps.MAX, capped.size());
        assertEquals("x", capped.get(0));
        assertEquals("7", capped.get(RecentApps.MAX - 1));
    }

    @Test
    public void parsesStoredList() {
        assertEquals(Arrays.asList("a", "b", "c"), RecentApps.parse("a\nb\nc\n"));
        assertEquals(Arrays.asList("a", "b"), RecentApps.parse("a\n\nb\na"));
        assertTrue(RecentApps.parse(null).isEmpty());
        assertTrue(RecentApps.parse("").isEmpty());
    }

    @Test
    public void ignoresEmptyPackage() {
        assertTrue(RecentApps.add(Arrays.asList("a"), "", 8).isEmpty());
        assertTrue(RecentApps.add(Arrays.asList("a"), null, 8).isEmpty());
    }
}
