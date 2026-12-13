package com.example.snooker;

import com.example.snooker.model.Ball;
import com.example.snooker.model.ColorBall;
import com.example.snooker.model.CueBall;
import com.example.snooker.model.Player;
import com.example.snooker.model.RedBall;
import com.example.snooker.model.Table;
import com.example.snooker.util.ShotResult;

import org.jbox2d.callbacks.ContactImpulse;
import org.jbox2d.callbacks.ContactListener;
import org.jbox2d.collision.Manifold;
import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.Fixture;
import org.jbox2d.dynamics.World;
import org.jbox2d.dynamics.contacts.Contact;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

public class GameController {
    // Callback used to ask the player whether to retake a foul-and-miss shot.
    public interface FoulAndMissListener {
        void onRetakeDecisionRequired();
    }

    private final GameView gameView;

    // JBox2D World
    private final World world;
    // The table and cushions
    private final Table table;
    // The cue ball
    private final CueBall cueBall;
    // All the balls on table
    private final Set<Ball> allRemainingBalls = new HashSet<>();
    // Still store potted balls so we can replace them on table when restarting a new game
    private final Set<Ball> pottedBalls = new HashSet<>();
    // Red balls are not required to be ordered
    private final Set<RedBall> redBalls = new HashSet<>();
    // Color balls are always ordered by their points
    private final TreeSet<RedBall> colorBalls = new TreeSet<>(Comparator.comparingInt(RedBall::GetScore));
    // Whether current round to pot red ball or color ball
    private boolean isTargetRed = true;
    private boolean isCleanColor = false;
    private final Player currentPlayer;
    private Ball firstHitBall = null;
    private FoulAndMissListener foulAndMissListener;
    private final Set<RedBall> touchingBalls = new HashSet<>();

    GameController(GameView gameView) {
        this.gameView = gameView;
        // 0. Create physical world
        world = new World(new Vec2(0.0f, 0.0f)); // Zero gravity
        // 1. Create the table and cushions
        table = new Table(world);

        // 2. Create balls
        // 2.1 Create red balls
        float currentX = Table.WIDTH / 2;
        float currentY = (Table.LENGTH / 4 * 3) + (Ball.RADIUS * 2);
        for (int i = 1; i <= 5; i++) {
            for (int j = 0; j < i; j++) {
                redBalls.add(new RedBall(world, currentX, currentY));
                currentX += (Ball.RADIUS * 2);
            }
            currentY += (float) (Ball.RADIUS * Math.sqrt(3.1d));
            currentX = (Table.WIDTH / 2) - (Ball.RADIUS * i);
        }
        allRemainingBalls.addAll(redBalls);
        // 2.2 Create color balls
        for (int i = 2; i <= 7; i++) {
            colorBalls.add(new ColorBall(world, i));
        }
        allRemainingBalls.addAll(colorBalls);
        // 2.3 Create the cue ball
        cueBall = new CueBall(world, Table.WIDTH / 12 * 5, Table.LENGTH / 5);  // Cue ball
        allRemainingBalls.add(cueBall);

        // 3. Create player
        currentPlayer = new Player("Mark Selby", world, cueBall.GetPosition());

        // 4. Set GameModel for GameView to draw
        gameView.setGameModel(table, allRemainingBalls, currentPlayer);

        // 5. Capture the first ball collision for every shot to determine if it is a foul
        world.setContactListener(new ContactListener() {
            @Override
            public void beginContact(Contact contact) {
                if (firstHitBall != null) return;
                Ball ballA = GetBall(contact.getFixtureA());
                Ball ballB = GetBall(contact.getFixtureB());
                if (ballA instanceof CueBall && ballB != null) {
                    firstHitBall = ballB;
                } else if (ballB instanceof CueBall && ballA != null) {
                    firstHitBall = ballA;
                }
            }

            @Override
            public void endContact(Contact contact) {

            }

            @Override
            public void preSolve(Contact contact, Manifold oldManifold) {

            }

            @Override
            public void postSolve(Contact contact, ContactImpulse impulse) {

            }
        });
    }

    public void SetFoulAndMissListener(FoulAndMissListener listener) {
        this.foulAndMissListener = listener;
    }

    public void updatePhysics(float deltaTime) {
        playOneStep(deltaTime);
        gameView.invalidate();
    }

    private void RestartGame() {
        for (Ball ball: pottedBalls) {
            if (ball instanceof ColorBall) {
                colorBalls.add((ColorBall) ball);
            } else if (ball instanceof RedBall) {
                redBalls.add((RedBall) ball);
            }
        }
        allRemainingBalls.addAll(pottedBalls);
        pottedBalls.clear();

        for (Ball ball : allRemainingBalls) {
            ball.ResetToDefaultPlace();
        }

        currentPlayer.toBreak();
    }

    public boolean HandleTouchEvent(Vec2 touchPoint, boolean isTouchFinished) {
        switch (currentPlayer.getCurrentState()) {
            case PLACING_CUE_BALL:
                if (!isTouchFinished) {
                    // Update cue ball position
                    cueBall.PlaceInDArea(touchPoint, allRemainingBalls);
                } else {
                    // Finish placing cue ball
                    currentPlayer.onActionFinish();
                }
                return true;
            case AIMING:
                if (!isTouchFinished) {
                    // Update aim direction
                    currentPlayer.Aiming(touchPoint);
                } else {
                    // Finish aiming
                    currentPlayer.onActionFinish();
                }
                return true;
            case FEATHERING:
                if (!isTouchFinished) {
                    // Update cue power
                    currentPlayer.feathering(touchPoint, cueBall.GetPosition());
                } else {
                    // decided aiming direction and cueing power, start to cue
                    currentPlayer.decideCue();
                }
                return true;
            case WON:
                // User tap the screen to kick off a new game
                if (isTouchFinished) {
                    RestartGame();
                }
                return true;
            default:
                // Other situations do not required user to interact
                return false;
        }
    }

    private void playOneStep(float deltaTime) {
        // Do not play physical engine if we are waiting on player's decision on UI
        if (currentPlayer.getCurrentState() == Player.PlayerState.DECIDING)
            return;

        // 1. Update the physics simulation
        world.step(deltaTime, 10, 10);

        // 2.0 Check if cue tip hit the cue ball
        if (currentPlayer.getCurrentState() == Player.PlayerState.CUEING) {
            currentPlayer.Cueing(cueBall);
        }

        // 2.1 Check potted balls in the last frame
        table.CheckPottedBalls(allRemainingBalls);

        // 2.2 Check if all balls have stopped moving, if so, check foul or not
        if ((currentPlayer.getCurrentState() == Player.PlayerState.MOVING) && isAllBallStopped()) {
            ShotResult shotResult = CheckFoulAndCollectScore();
            // reset the first hit ball to null
            firstHitBall = null;
            if (shotResult.IsFoul()) {
                if (shotResult.HasState(ShotResult.ShotState.CUE_BALL_FOUL)) {
                    currentPlayer.onCueBallFoul();
                } else if (shotResult.HasState(ShotResult.ShotState.FOUL_AND_MISS)) {
                    currentPlayer.onFoulAndMiss();
                    if (foulAndMissListener != null) {
                        foulAndMissListener.onRetakeDecisionRequired();
                    }
                    // return early to avoid modify isTargetRed flag
                    return;
                } else {
                    currentPlayer.onFoul();
                }
                isTargetRed = true;
            } else {
                if (shotResult.GetShotScore() > 0) {
                    currentPlayer.AddBreak(shotResult.GetShotScore());
                    isTargetRed = !isTargetRed;
                } else {
                    currentPlayer.onNoBallPotted();
                    isTargetRed = true;
                }
            }

            // 3. claim touching ball
            if (shotResult.HasState(ShotResult.ShotState.TOUCHING_BALL)) {
                currentPlayer.onTouchingBall();
            }

            // update the snapshot for future potential retake
            updateSnapshot();
            // Check if won the frame
            if (redBalls.isEmpty() && colorBalls.isEmpty()) {
                currentPlayer.onWin();
            }
            // Check if it is color cleaning now
            if (redBalls.isEmpty() && isTargetRed) {
                isTargetRed = false;
                isCleanColor = true;
            }
        }
    }

    private boolean isAllBallStopped() {
        if (!cueBall.IsStopped()) return false;
        for (Ball ball: allRemainingBalls) {
            if (!ball.IsStopped()) return false;
        }
        return true;
    }

    private ShotResult CheckFoulAndCollectScore() {
        Set<RedBall> targetBalls = isTargetRed ? redBalls
                : isCleanColor ? Set.of(colorBalls.first()) : colorBalls;
        ShotResult shotResult = new ShotResult();

        // 0. Check touching ball foul
        if ((firstHitBall != null) && (touchingBalls.contains(firstHitBall))) {
            shotResult.AddState(ShotResult.ShotState.FOUL);
        }

        // 1. Check foul and miss
        // 1.1 Touching ball should be regarded as the first hit ball
        for (RedBall ball : touchingBalls) {
            if (targetBalls.contains(ball)) {
                firstHitBall = ball;
                break;
            }
        }
        if ((firstHitBall == null) || (!targetBalls.contains(firstHitBall))) {
            shotResult.AddState(ShotResult.ShotState.FOUL_AND_MISS);
        }
        // 1.3 Do not forget to clear touchingBalls set
        touchingBalls.clear();

        // 2. Check all the potted balls and collect score first
        Set<RedBall> pottedBallsInThisShot = new HashSet<>();
        for (Ball ball : allRemainingBalls) {
            if (ball.IsPotted()) {
                // 1.1 Cue ball fall, foul and replace cue ball to D area;
                if (ball instanceof CueBall) {
                    shotResult.AddState(ShotResult.ShotState.CUE_BALL_FOUL);
                    cueBall.ResetToDefaultPlace();
                } else if (ball instanceof RedBall) {
                    RedBall pottedBall = (RedBall) ball;
                    if (!targetBalls.contains(pottedBall)) {
                        // 1.2 color ball fall when target red ball, or red ball fall when target color ball
                        shotResult.AddState(ShotResult.ShotState.FOUL);
                    } else {
                        // 1.3 Valid goal
                        shotResult.AddScore(pottedBall.GetScore());
                    }
                    pottedBallsInThisShot.add(pottedBall);
                }
            }
        }

        // 3. replace potted balls as needed
        allRemainingBalls.removeAll(pottedBallsInThisShot);
        for (RedBall pottedBall : pottedBallsInThisShot) {
            if (pottedBall instanceof ColorBall) {
                ColorBall pottedColorBall = (ColorBall) pottedBall;
                if (shotResult.IsFoul() || !isCleanColor) {
                    pottedColorBall.Replace(allRemainingBalls);
                    allRemainingBalls.add(pottedColorBall);
                } else {
                    pottedBalls.add(pottedColorBall);
                    colorBalls.remove(pottedColorBall);
                }
            } else {
                pottedBalls.add(pottedBall);
                redBalls.remove(pottedBall);
            }
        }

        // 4. Check touching ball
        for (Ball ball : allRemainingBalls) {
            if (ball instanceof CueBall)
                continue;
            if (ball.CheckTouching(cueBall)) {
                touchingBalls.add((RedBall) ball);
                shotResult.AddState(ShotResult.ShotState.TOUCHING_BALL);
            }
        }

        return shotResult;
    }

    private static Ball GetBall(Fixture fixture) {
        Object userData = fixture.getBody().getUserData();
        return userData instanceof Ball ? (Ball) userData : null;
    }

    // User selected to retake the shot from UI
    public void RetakeShot() {
        if (currentPlayer.getCurrentState() == Player.PlayerState.DECIDING) {
            for (Ball ball : allRemainingBalls) {
                ball.PutBack();
            }
            for (Ball ball : pottedBalls) {
                ball.PutBack();
            }
            currentPlayer.onActionFinish();
        }
    }
    // User selected to continue the shot from UI
    public void ContinueShot() {
        if (currentPlayer.getCurrentState() == Player.PlayerState.DECIDING) {
            updateSnapshot();
            if (redBalls.isEmpty()) {
                isTargetRed = false;
                isCleanColor = true;
            } else {
                isTargetRed = true;
            }
            currentPlayer.onActionFinish();
        }
    }

    private void updateSnapshot() {
        for (Ball ball : allRemainingBalls) {
            ball.UpdateSnapshot();
        }
        for (Ball ball : pottedBalls) {
            ball.UpdateSnapshot();
        }
    }
}
