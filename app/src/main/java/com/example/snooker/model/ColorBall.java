package com.example.snooker.model;

import android.graphics.Color;

import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.World;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

// Color balls can be regarded as special red balls with the ability to replace
public class ColorBall extends RedBall{

    // Default positions of all color balls, ordered from black to yellow.
    // When a color ball's own spot is occupied, we scan this list in order.
    private static final List<Vec2> DEFAULT_POSITIONS = Collections.unmodifiableList(Arrays.asList(
            new Vec2(Table.WIDTH / 2, Table.LENGTH / 11 * 10),  // Black (7)
            new Vec2(Table.WIDTH / 2, Table.LENGTH / 4 * 3),    // Pink (6)
            new Vec2(Table.WIDTH / 2, Table.LENGTH / 2),        // Blue (5)
            new Vec2(Table.WIDTH / 2, Table.LENGTH / 5),        // Brown (4)
            new Vec2(Table.WIDTH / 3 * 2, Table.LENGTH / 5),    // Green (3)
            new Vec2(Table.WIDTH / 3, Table.LENGTH / 5)         // Yellow (2)
    ));

    public ColorBall(World world, int score) {
        super(world, DEFAULT_POSITIONS.get(7 - score).x, DEFAULT_POSITIONS.get(7 - score).y);
        this.score = score;
        switch (score) {
            case 2:
                paint.setColor(Color.YELLOW);
                break;
            case 3:
                paint.setColor(Color.rgb(5, 71, 5));
                break;
            case 4:
                paint.setColor(Color.rgb(110, 74, 21));
                break;
            case 5:
                paint.setColor(Color.BLUE);
                break;
            case 6:
                paint.setColor(Color.rgb(250, 132, 217));
                break;
            case 7:
                paint.setColor(Color.BLACK);
            default:
                break;
        }
    }

    public void Replace(Set<Ball> allRemainingBalls) {
        // TODO: Consider if the default position has been placed
        // 1. Check if the default position has been occupied
        if (isPlaceable(defaultPosition, allRemainingBalls)) {
            ResetToDefaultPlace();
            return;
        }

        // 2. From black to yellow, check if their default position is place-able
        for (Vec2 position : DEFAULT_POSITIONS) {
            if (isPlaceable(position, allRemainingBalls)) {
                SetPosition(new Vec2(position));
                return;
            }
        }

        // 3. Every spot is taken: move straight down from its own default spot
        //    and stop at the closest free position that is still on the table.
        Vec2 position = new Vec2(defaultPosition);
        do {
            position.y += Ball.RADIUS;
        } while (!isPlaceable(position, allRemainingBalls));
        SetPosition(position);
    }

    private boolean isPlaceable(final Vec2 position, Set<Ball> allRemainingBalls) {
        for (Ball ball : allRemainingBalls) {
            if (ball.CheckCoincide(position)) {
                return false;
            }
        }
        return true;
    }
}
