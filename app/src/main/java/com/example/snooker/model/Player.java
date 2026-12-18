package com.example.snooker.model;

import static com.example.snooker.GameView.GetScale;
import static com.example.snooker.GameView.WORLD_SCALE;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import androidx.annotation.NonNull;

import com.example.snooker.GameView;

import org.jbox2d.collision.shapes.CircleShape;
import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.Body;
import org.jbox2d.dynamics.BodyDef;
import org.jbox2d.dynamics.BodyType;
import org.jbox2d.dynamics.FixtureDef;
import org.jbox2d.dynamics.World;

import java.util.Set;

// This class include aiming line, cue and cue power indicator
public class Player {

    private static final float MAX_POWER = 100f;
    private static final float MIN_POWER = 1.0f;
    private static final float CUE_LENGTH = 145f * WORLD_SCALE;
    private static final float AIMING_LINE_LENGTH = 100f * WORLD_SCALE;
    private static final float CUE_TIP_RADIUS = 0.94f * WORLD_SCALE;

    private final String name;
    private int frame = 0;
    private int score = 0;
    private int breakScore = 0;
    private int highestBreak = 0;
    private String reminder;

    public enum PlayerState {
        PLACING_CUE_BALL,    // Player place the cue ball in D-area
        AIMING,              // Player determine cue direction
        FEATHERING,          // Player determine cue power
        CUEING,              // Player cueing, UI do nothing
        MOVING,              // Ball is moving, player do nothing
        DECIDING,            // Player making decisions on pop-up window
        WON                  // Frame over, player touch anywhere to start new frame
    }
    private PlayerState currentState = PlayerState.PLACING_CUE_BALL;

    private Body cueTip;
    // Visual elements
    private final Paint cuePaint;
    private final Paint aimingLinePaint;
    // Cue control variables
    private Vec2 aimingPoint = new Vec2(Table.WIDTH / 2, Table.LENGTH);
    private float cuePower = 0;      // 0 - 100
    private Vec2 cueVelocity = new Vec2();
    private Vec2 cueBallPosition;

    public Player(String name, World world, Vec2 defaultCueBallPosition) {
        this.name = name;
        this.reminder = name + " to break";
        this.cueBallPosition = defaultCueBallPosition;

        // Cue paint
        cuePaint = new Paint();
        cuePaint.setColor(Color.LTGRAY);
        cuePaint.setStrokeWidth(12);
        cuePaint.setStyle(Paint.Style.STROKE);

        // Aiming line paint
        aimingLinePaint = new Paint();
        aimingLinePaint.setColor(Color.WHITE);
        aimingLinePaint.setStrokeWidth(8);
        aimingLinePaint.setStyle(Paint.Style.STROKE);

        // Create cue tip body definition
        BodyDef cueTipDef = new BodyDef();
        cueTipDef.type = BodyType.DYNAMIC;

        CircleShape cueTipShape = new CircleShape();
        cueTipShape.m_radius = CUE_TIP_RADIUS;

        FixtureDef cueTipFixture = new FixtureDef();
        cueTipFixture.shape = cueTipShape;
        cueTipFixture.isSensor = true;  // CRITICAL: This makes it a sensor!

        cueTip = world.createBody(cueTipDef);
        cueTip.createFixture(cueTipFixture);
    }

    public void toBreak() {
        currentState = PlayerState.PLACING_CUE_BALL;
    }

    public void Aiming(Vec2 touchPoint) {
        if (currentState == PlayerState.AIMING) {
            this.aimingPoint = touchPoint;
        }
    }

    public void feathering(Vec2 touchPoint, Vec2 originPoint) {
        if (currentState == PlayerState.FEATHERING) {
            float dx = touchPoint.x - originPoint.x;
            float dy = touchPoint.y - originPoint.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            cuePower = Math.max(MIN_POWER, distance);
            cuePower = Math.min(cuePower, MAX_POWER);
            cueBallPosition = originPoint;
        }
    }

    public void decideCue() {
        if (currentState == PlayerState.FEATHERING) {
            if (cuePower <= 0) return;
            // Calculate cue velocity
            float dx = aimingPoint.x - cueBallPosition.x;
            float dy = aimingPoint.y - cueBallPosition.y;

            // Normalize direction
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            if (length > 0.01f) {
                dx /= length;
                dy /= length;
            }

            cueVelocity.x = dx * cuePower;
            cueVelocity.y = dy * cuePower;

            // place cue tip
            float powerLength = cuePower / 4f;
            float cueTipX = cueBallPosition.x - dx * powerLength;
            float cueTipY = cueBallPosition.y - dy * powerLength;
            cueTip.setTransform(new Vec2(cueTipX, cueTipY), 0);
            cueTip.setLinearVelocity(cueVelocity.clone());
            currentState = PlayerState.CUEING;
        }
    }

    public void Cueing(CueBall cueBall) {
        if (currentState == PlayerState.CUEING) {
            Vec2 distance = new Vec2(cueBall.GetPosition().x - cueTip.getPosition().x,
                    cueBall.GetPosition().y - cueTip.getPosition().y);
            if (distance.length() <= Ball.RADIUS + CUE_TIP_RADIUS) {
                TakeShot(cueBall);
                currentState = PlayerState.MOVING;
            } else {
                cueBallPosition = cueBall.GetPosition();
            }
        }
    }

    private void TakeShot(CueBall cueBall) {
        // Apply the cue velocity to cue ball
        cueBall.CueAction(cueVelocity);
        // Switch to shooting state
        cuePower = 0;
        cueVelocity.setZero();
        cueTip.setLinearVelocity(new Vec2(0, 0));
        cueTip.setAngularVelocity(0);
    }

    public void onFoul() {
        updateHighestBreak();
        reminder = "Foul.";
        currentState = PlayerState.AIMING;
    }

    public void onFoulAndMiss() {
        updateHighestBreak();
        reminder = "Foul and miss.";
        currentState = PlayerState.DECIDING;
    }

    public void onCueBallFoul() {
        updateHighestBreak();
        reminder = "Foul, continue to pot from the D-area.";
        currentState = PlayerState.PLACING_CUE_BALL;
    }

    public void AddBreak(int point) {
        breakScore += point;
        score += point;
        reminder = breakScore + ".";
        currentState = PlayerState.AIMING;
    }

    public void onNoBallPotted() {
        updateHighestBreak();
        reminder = name + ", " + breakScore + ".";
        currentState = PlayerState.AIMING;
    }

    public void onTouchingBall() {
        reminder += " Touching ball.";
    }

    public void onFreeBall() {
        reminder += " Free ball.";
    }

    public void onWin() {
        updateHighestBreak();
        score = 0;
        frame++;
        reminder = name + " won the frame. The highest break so far is " + highestBreak + ".";
        currentState = PlayerState.WON;
    }

    private void updateHighestBreak() {
        if (breakScore > highestBreak) highestBreak = breakScore;
        breakScore = 0;
    }

    public PlayerState getCurrentState() {
        return currentState;
    }

    public void onActionFinish() {
        switch (currentState) {
            case PLACING_CUE_BALL:
                currentState = PlayerState.AIMING;
                break;
            case AIMING:
                currentState = PlayerState.FEATHERING;
                break;
            case FEATHERING:
                currentState = PlayerState.CUEING;
                break;
            case CUEING:
                currentState = PlayerState.MOVING;
                break;
            case MOVING:
                currentState = PlayerState.AIMING;
                break;
            case DECIDING:
                currentState = PlayerState.AIMING;
                break;
            case WON:
                currentState = PlayerState.PLACING_CUE_BALL;
                break;
            default:
        }
    }

    public void draw(@NonNull Canvas canvas, final Set<Ball> allBalls, final Table table) {
        if ((currentState != PlayerState.MOVING) && (currentState != PlayerState.PLACING_CUE_BALL)) {
            drawCue(canvas, allBalls, table);
        }
        printScore(canvas);
    }

    private void drawCue(@NonNull Canvas canvas, final Set<Ball> allBalls, final Table table) {
        float scale = GameView.GetScale();

        // 1. Draw the cue
        float dx = cueBallPosition.x - aimingPoint.x;
        float dy = cueBallPosition.y - aimingPoint.y;
        // Normalize direction
        float directionLength = (float) Math.sqrt(dx * dx + dy * dy);
        if (directionLength > 0.01f) {
            dx /= directionLength;
            dy /= directionLength;
        }

        float powerLength = cuePower / 4f;
        float cueStartX = currentState == PlayerState.CUEING ?
                cueTip.getPosition().x : cueBallPosition.x + dx * powerLength;
        float cueStartY = currentState == PlayerState.CUEING ?
                cueTip.getPosition().y : cueBallPosition.y + dy * powerLength;
        float cueEndX = cueStartX + dx * CUE_LENGTH;
        float cueEndY = cueStartY + dy * CUE_LENGTH;

        // Convert world coordinates to screen coordinates
        canvas.drawLine(cueStartX * scale, cueStartY * scale,
                        cueEndX * scale, cueEndY * scale,
                        cuePaint);

        if (currentState == PlayerState.CUEING) return;

        // 2. Draw aim line (from cue ball to hit point)
        Vec2 cueDirection = new Vec2(aimingPoint.x - cueBallPosition.x, aimingPoint.y - cueBallPosition.y);
        // 2.1 Check if it will hit any ball
        Vec2 minDistance = new Vec2(Table.WIDTH, Table.LENGTH);
        Vec2 minHitPoint = new Vec2(-1f, -1f);
        Ball hitBall = null;
        for (Ball ball : allBalls) {
            if (ball instanceof CueBall) continue;
            if (ball.IsPotted()) continue;
            Vec2 ballHitPoint = new Vec2();
            if (ball.WillHit(cueBallPosition, cueDirection, ballHitPoint)) {
                Vec2 distance = new Vec2(ballHitPoint.x - cueBallPosition.x, ballHitPoint.y - cueBallPosition.y);
                if (distance.length() < minDistance.length()) {
                    minDistance = distance;
                    minHitPoint = ballHitPoint;
                    hitBall = ball;
                }
            }
        }

        // 2.2 If it will hit a ball, draw the cue ball line and target ball prediction line
        if (hitBall != null) {
            canvas.drawLine(cueBallPosition.x * scale, cueBallPosition.y * scale,
                    minHitPoint.x * scale, minHitPoint.y * scale, aimingLinePaint);
            canvas.drawCircle(minHitPoint.x * scale, minHitPoint.y * scale,
                    Ball.RADIUS * scale, aimingLinePaint);

            // Draw the target ball prediction line
            dx = hitBall.GetPosition().x - minHitPoint.x;
            dy = hitBall.GetPosition().y - minHitPoint.y;
            // Normalize direction
            directionLength = (float) Math.sqrt(dx * dx + dy * dy);
            if (directionLength > 0.01f) {
                dx /= directionLength;
                dy /= directionLength;
            }
            float targetX = hitBall.GetPosition().x + dx * AIMING_LINE_LENGTH;
            float targetY = hitBall.GetPosition().y + dy * AIMING_LINE_LENGTH;
            canvas.drawLine(hitBall.GetPosition().x * scale, hitBall.GetPosition().y * scale,
                    targetX * scale, targetY * scale, aimingLinePaint);
        } else {
            // 2.3 If it won't hit any ball, check if it will hit cushion
            Vec2 cushionHitPoint = table.getCushionHitPoint(cueBallPosition, cueDirection);
            canvas.drawLine(cueBallPosition.x * scale, cueBallPosition.y * scale,
                    cushionHitPoint.x * scale, cushionHitPoint.y * scale, aimingLinePaint);
            canvas.drawCircle(cushionHitPoint.x * scale, cushionHitPoint.y * scale,
                    Ball.RADIUS * scale, aimingLinePaint);
        }

        // 3. Draw power text
        Paint textPaint = new Paint();
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(80);
        textPaint.setStyle(Paint.Style.FILL);
        int powerPercent = (int) (cuePower);
        canvas.drawText("Power: " + powerPercent + "%", 50, 100, textPaint);
    }

    private void printScore(@NonNull Canvas canvas) {
        Paint textPaint = new Paint();
        textPaint.setColor(Color.BLACK);
        textPaint.setTextSize(50);
        textPaint.setStyle(Paint.Style.FILL);
        String text = name + ", break: " + breakScore + ", score: " + score + ", frame: " + frame + ".";
        canvas.drawText(text, 40, Table.LENGTH * GetScale() + 40, textPaint);
        canvas.drawText(reminder, 40, Table.LENGTH * GetScale() + 140, textPaint);
    }
}
