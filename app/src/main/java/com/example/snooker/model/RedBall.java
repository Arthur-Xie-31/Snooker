package com.example.snooker.model;

import android.graphics.Color;

import com.example.snooker.util.Utility;

import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.World;

import java.util.Set;

public class RedBall extends Ball{

    protected int score = 1;

    public RedBall (World world, float positionX, float positionY) {
        super(world, positionX, positionY);
        paint.setColor(Color.RED);
    }

    public int GetScore () {
        return score;
    }

    /**
     * A ball is completely visible when no other ball on the table overlaps its
     * outline as seen from the cue ball (i.e. the cue ball can see both edges).
     */
    public boolean IsCompletelyVisible(CueBall cueBall, final Set<RedBall> obstacleBalls) {
        Vec2 cuePosition = cueBall.GetPosition();
        Vec2 targetPosition = GetPosition();
        float targetDistance = Utility.Distance(cuePosition, targetPosition);
        // Already touching / overlapping the cue ball.
        if (targetDistance < (Ball.RADIUS * 2 + 0.1f)) {
            return true;
        }

        // Half of the angle this ball occupies as seen from the cue ball.
        float targetAngle = (float) Math.asin((Ball.RADIUS * 2) / targetDistance);
        float directionX = (targetPosition.x - cuePosition.x) / targetDistance;
        float directionY = (targetPosition.y - cuePosition.y) / targetDistance;

        for (RedBall obstacle : obstacleBalls) {
            if (obstacle == this) continue;
            Vec2 otherPosition = obstacle.GetPosition();
            float otherDistance = Utility.Distance(cuePosition, otherPosition);

            // Obstacle is too close to cue ball or too far away from cue ball
            if ((otherDistance <= (Ball.RADIUS * 2)) || (otherDistance >= targetDistance)) {
                continue;
            }

            float cosAngle = ((otherPosition.x - cuePosition.x) * directionX
                    + (otherPosition.y - cuePosition.y) * directionY) / otherDistance;
            cosAngle = Math.max(-1f, Math.min(1f, cosAngle));
            float angleToOther = (float) Math.acos(cosAngle);
            float otherHalfAngle = (float) Math.asin(Ball.RADIUS / otherDistance);

            // Their angular silhouettes overlap, so part of this ball is hidden.
            if (angleToOther < targetAngle + otherHalfAngle) {
                return false;
            }
        }

        return true;
    }
}
