package com.example.snooker.model;

import android.graphics.Color;
import android.util.Log;

import com.example.snooker.util.Utility;

import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.World;

import java.util.Set;

public class CueBall extends Ball{
    public CueBall(World world, float positionX, float positionY) {
        super(world, positionX, positionY);
        paint.setColor(Color.WHITE);
    }

    public void CueAction(Vec2 initialVelocity) {
        body.setLinearVelocity(new Vec2(initialVelocity));
        body.setAngularVelocity(0);
    }

    public void PlaceInDArea(Vec2 position, Set<Ball> allBalls) {
        SetPosition(GetValidPositionInDArea(position, allBalls));
    }

    public static Vec2 GetValidPositionInDArea(Vec2 originalPosition, Set<Ball> allBalls) {
        float x = originalPosition.x;
        float y = originalPosition.y;
        if (y > Table.D_AREA_CENTER.y) {
            y = Table.D_AREA_CENTER.y;
        }

        float dx = x - Table.D_AREA_CENTER.x;
        float dy = y - Table.D_AREA_CENTER.y;
        float distance = Utility.Length(dx, dy);
        if (distance > Table.D_AREA_RADIUS) {
            float ratio = Table.D_AREA_RADIUS / distance;
            dx *= ratio;
            dy *= ratio;
            x = Table.D_AREA_CENTER.x + dx;
            y = Table.D_AREA_CENTER.y + dy;
        }

        Vec2 validPosition = new Vec2(x, y);
        for (Ball ball : allBalls) {
            if (ball instanceof CueBall) continue;
            if (ball.IsPotted()) continue;
            if (ball.CheckCoincide(validPosition)) {
                validPosition.y -= (Ball.RADIUS * 2);
            }
        }
        
        return validPosition;
    }
}
