package com.example.snooker.util;

import static org.junit.Assert.assertEquals;

import org.jbox2d.common.Vec2;
import org.junit.Test;

public class UtilityTest {

    @Test
    public void lengthComputesEuclideanLength() {
        assertEquals(5f, Utility.Length(3f, 4f), 0.0001f);
        assertEquals(0f, Utility.Length(0f, 0f), 0.0001f);
        assertEquals(5f, Utility.Length(-3f, -4f), 0.0001f);
    }

    @Test
    public void distanceComputesDistanceBetweenPoints() {
        assertEquals(5f, Utility.Distance(new Vec2(0f, 0f), new Vec2(3f, 4f)), 0.0001f);
        assertEquals(10f, Utility.Distance(new Vec2(10f, 10f), new Vec2(10f, 20f)), 0.0001f);
        assertEquals(0f, Utility.Distance(new Vec2(2f, 3f), new Vec2(2f, 3f)), 0.0001f);
    }
}
