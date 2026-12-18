package com.example.snooker.util;

import org.jbox2d.common.Vec2;

// Common helper methods shared across the whole project.
public class Utility {
    private Utility() {
    }

    // Euclidean distance between two points.
    public static float Distance(Vec2 a, Vec2 b) {
        return Length(a.x - b.x, a.y - b.y);
    }

    // Length of the vector (dx, dy).
    public static float Length(float dx, float dy) {
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
