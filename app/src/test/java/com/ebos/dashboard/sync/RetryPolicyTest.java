package com.ebos.dashboard.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class RetryPolicyTest {

    @Test
    public void delayDoublesAndIsCapped() {
        RetryPolicy p = new RetryPolicy(1000, 8000, 10, 0, new Random(1));
        assertEquals(1000, p.nextDelayMs(1, 0));
        assertEquals(2000, p.nextDelayMs(2, 0));
        assertEquals(4000, p.nextDelayMs(3, 0));
        assertEquals(8000, p.nextDelayMs(4, 0));
        assertEquals(8000, p.nextDelayMs(40, 0));
    }

    @Test
    public void retryAfterFromServerIsHonoured() {
        RetryPolicy p = new RetryPolicy(1000, 8000, 10, 0, new Random(1));
        assertEquals(120_000, p.nextDelayMs(1, 120));
    }

    @Test
    public void jitterStaysWithinBounds() {
        RetryPolicy p = new RetryPolicy(10_000, 1_000_000, 10, 0.2, new Random(7));
        for (int i = 0; i < 200; i++) {
            long d = p.nextDelayMs(1, 0);
            assertTrue(d >= 8000 && d <= 12_000);
        }
    }

    @Test
    public void exhaustion() {
        RetryPolicy p = new RetryPolicy(1000, 8000, 3, 0, new Random(1));
        assertFalse(p.isExhausted(2));
        assertTrue(p.isExhausted(3));
    }
}
