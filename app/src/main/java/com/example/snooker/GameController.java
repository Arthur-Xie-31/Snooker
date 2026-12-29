package com.example.snooker;

import com.example.snooker.model.Ball;
import com.example.snooker.model.ColorBall;
import com.example.snooker.model.CueBall;
import com.example.snooker.model.Player;
import com.example.snooker.model.PlayerHolder;
import com.example.snooker.model.RedBall;
import com.example.snooker.model.Referee;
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
    public interface FoulListener {
        void onDecisionRequired(boolean isFoulAndMiss, boolean isFreeBall,
                                boolean isCueBallInHand, boolean isSnookersRequired);
    }
    // Be careful, do not confuse this with player's state, there are different
    // This is to tell UI the game state - in order to show relevant buttons.
    // While player's state is to handle screen touchings and more backend stuff.
    public enum GameState {
        IN_GAME,
        ALLOW_CONCEDE_FRAME,
        FRAME_OVER,
        MATCH_OVER
    }

    public interface GameStateChangeListener {
        void onGameStateChanged(GameState state);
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
    private Set<RedBall> targetBalls;
    private final PlayerHolder playerHolder;
    private final Referee referee;
    // Whether current round to pot red ball or color ball
    private boolean isTargetRed = true;
    private boolean isCleanColor = false;
    private RedBall firstHitBall = null;
    private FoulListener foulListener;
    private GameStateChangeListener gameStateChangeListener;
    private GameState gameState = GameState.IN_GAME;
    private final Set<RedBall> touchingBalls = new HashSet<>();
    private boolean isFreeBall = false;
    private boolean isSnookerRequired = false;

    GameController(GameView gameView, String leftPlayerName, String rightPlayerName, int totalFrames) {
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
        // 2.4 Initial target is red
        targetBalls = new HashSet<>(redBalls);

        // 3. Create players and referee
        playerHolder = new PlayerHolder(new Player(leftPlayerName, world, cueBall.GetPosition(), true),
                new Player(rightPlayerName, world, cueBall.GetPosition(), false));
        referee = new Referee(totalFrames, playerHolder);

        // 4. Set GameModel for GameView to draw
        gameView.setGameModel(table, allRemainingBalls, playerHolder, referee);

        // 5. Capture the first ball collision for every shot to determine if it is a foul
        world.setContactListener(new ContactListener() {
            @Override
            public void beginContact(Contact contact) {
                if (firstHitBall != null) return;
                Ball ballA = GetBall(contact.getFixtureA());
                Ball ballB = GetBall(contact.getFixtureB());
                if (ballA instanceof CueBall && ballB != null) {
                    firstHitBall = (RedBall) ballB;
                } else if (ballB instanceof CueBall && ballA != null) {
                    firstHitBall = (RedBall) ballA;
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

        // 6. Game start
        referee.onFrameStart();
    }

    public void SetFoulListener(FoulListener listener) {
        this.foulListener = listener;
    }

    public void SetGameStateChangeListener(GameStateChangeListener listener) {
        this.gameStateChangeListener = listener;
        notifyGameStateChange();
    }

    public void updatePhysics(float deltaTime) {
        playOneStep(deltaTime);
        gameView.invalidate();
    }

    private void RestartGame() {
        // 1. Take all the balls out of pockets
        for (Ball ball: pottedBalls) {
            if (ball instanceof ColorBall) {
                colorBalls.add((ColorBall) ball);
            } else if (ball instanceof RedBall) {
                redBalls.add((RedBall) ball);
            }
        }
        allRemainingBalls.addAll(pottedBalls);
        pottedBalls.clear();

        // 2. Put all the balls to default places
        for (Ball ball : allRemainingBalls) {
            ball.ResetToDefaultPlace();
        }

        // 3. Reset flags
        isTargetRed = true;
        isCleanColor = false;
        isFreeBall = false;
        isSnookerRequired = false;
        firstHitBall = null;
        touchingBalls.clear();
        targetBalls = genarateTargetBalls(isTargetRed, isCleanColor);
        updateSnapshot();

        // 4. Determine who to break;
        playerHolder.SetCurrentPlayer((referee.GetCurrentFrame() % 2) > 0);
        referee.onFrameStart();
        notifyGameStateChange();
    }

    public boolean HandleTouchEvent(Vec2 touchPoint, boolean isTouchFinished) {
        switch (playerHolder.GetCurrentPlayer().getState()) {
            case PLACING_CUE_BALL:
                if (!isTouchFinished) {
                    // Update cue ball position
                    cueBall.PlaceInDArea(touchPoint, allRemainingBalls);
                } else {
                    // Finish placing cue ball
                    playerHolder.GetCurrentPlayer().onActionFinish();
                }
                return true;
            case AIMING:
                if (!isTouchFinished) {
                    // Update aim direction
                    playerHolder.GetCurrentPlayer().Aiming(touchPoint);
                } else {
                    // Finish aiming
                    playerHolder.GetCurrentPlayer().onActionFinish();
                }
                return true;
            case FEATHERING:
                if (!isTouchFinished) {
                    // Update cue power
                    playerHolder.GetCurrentPlayer().feathering(touchPoint, cueBall.GetPosition());
                } else {
                    // decided aiming direction and cueing power, start to cue
                    playerHolder.GetCurrentPlayer().decideCue();
                }
                return true;
            default:
                // Other situations do not required user to interact
                return false;
        }
    }

    private void playOneStep(float deltaTime) {
        // Do not play physical engine if we are waiting on player's decision on UI
        if (playerHolder.GetCurrentPlayer().getState() == Player.PlayerState.DECIDING)
            return;

        // 1. Update the physics simulation
        world.step(deltaTime, 10, 10);

        // 2.0 Check if cue tip hit the cue ball
        if (playerHolder.GetCurrentPlayer().getState() == Player.PlayerState.CUEING) {
            playerHolder.GetCurrentPlayer().Cueing(cueBall);
        }

        // 2.1 Check potted balls in the last frame
        table.CheckPottedBalls(allRemainingBalls);

        // 2.2 Check if all balls have stopped moving, if so, claim pot result
        if ((playerHolder.GetCurrentPlayer().getState() == Player.PlayerState.MOVING) && isAllBallStopped()) {
            checkAndClaimPotResult();
        }
    }

    private boolean isAllBallStopped() {
        if (!cueBall.IsStopped()) return false;
        for (Ball ball: allRemainingBalls) {
            if (!ball.IsStopped()) return false;
        }
        return true;
    }

    private void checkAndClaimPotResult() {
        // 1. cache the black ball for in case of tie.
        ColorBall blackBall = (ColorBall) colorBalls.last();

        // 2. Check foul and collect valid points
        ShotResult shotResult = CheckFoulAndCollectScore();

        // 3. Check touching balls
        CheckTouchingBall(shotResult);

        // 4.1 Determine the next round pot target - for the free ball check
        boolean isNextTargetRed = true;
        if (shotResult.GetShotScore() > 0) {
            isNextTargetRed = !isTargetRed;
        }
        boolean isNextCleanColor = false;
        if (redBalls.isEmpty() && isNextTargetRed) {
            isNextTargetRed = false;
            isNextCleanColor = true;
        }
        Set<RedBall> nextTargetBalls = genarateTargetBalls(isNextTargetRed, isNextCleanColor);
        // 4.2 Check free ball
        if (!nextTargetBalls.isEmpty()) {
            CheckFreeBall(shotResult, nextTargetBalls, isNextCleanColor,
                    shotResult.HasState(ShotResult.ShotState.CUE_BALL_FOUL));
        }

        // 5. Referee to claim pot result
        referee.ClaimPot(shotResult);

        // 6. Check if frame is over
        if (redBalls.isEmpty() && colorBalls.isEmpty()) {
            if (playerHolder.GetAhead() == 0) {
                // Frame tie, shootout black ball to decide winner
                pottedBalls.remove(blackBall);
                blackBall.PlaceToDefaultPosition(allRemainingBalls);
                allRemainingBalls.add(blackBall);
                colorBalls.add(blackBall);
                isTargetRed = false;
                isCleanColor = true;
                isFreeBall = false;
                touchingBalls.clear();
                targetBalls = genarateTargetBalls(isTargetRed, isCleanColor);
                updateSnapshot();
            } else {
                referee.onFrameEnd();
            }
            notifyGameStateChange();
            return;
        }

        // 7. Calculate the ahead and remain, check if snookers required
        int remain;
        if (redBalls.isEmpty()) {
            remain = (7 + colorBalls.first().GetScore()) * colorBalls.size() / 2;
        } else {
            remain = (redBalls.size() * 8) + 27;
        }
        int ahead = playerHolder.GetAhead();
        isSnookerRequired = ahead > remain;
        notifyGameStateChange();

        // 8. Ask player to decide when foul
        if (shotResult.IsFoul()) {
            if (foulListener != null) {
                foulListener.onDecisionRequired(
                        shotResult.HasState(ShotResult.ShotState.FOUL_AND_MISS),
                        shotResult.HasState(ShotResult.ShotState.FREE_BALL),
                        shotResult.HasState(ShotResult.ShotState.CUE_BALL_FOUL),
                        isSnookerRequired);
                // return early to avoid updating snapshot and modifying targets
                return;
            }
        }

        // 8. update the snapshot for future potential retake
        updateSnapshot();

        // 10. Update targets
        targetBalls = new HashSet<>(nextTargetBalls);
        isTargetRed = isNextTargetRed;
        isCleanColor = isNextCleanColor;
    }

    private ShotResult CheckFoulAndCollectScore() {
        ShotResult shotResult = new ShotResult();
        int freeBallPoint = 1;
        // 0. Extend target balls to all balls for free ball
        if (isFreeBall) {
            if (!isCleanColor) {
                targetBalls.addAll(redBalls);
            } else {
                freeBallPoint = colorBalls.first().GetScore();
            }
            targetBalls.addAll(colorBalls);
        }

        // 1. Check touching ball foul
        if ((firstHitBall != null) && (touchingBalls.contains(firstHitBall))) {
            shotResult.AddState(ShotResult.ShotState.FOUL);
            shotResult.AddPenalty(firstHitBall.GetScore());
        }

        // 2. Check foul and miss
        // 2.1 Touching ball should be regarded as the first hit ball
        for (RedBall ball : touchingBalls) {
            if (targetBalls.contains(ball)) {
                firstHitBall = ball;
                break;
            }
        }
        if ((firstHitBall == null) || (!targetBalls.contains(firstHitBall))) {
            shotResult.AddState(ShotResult.ShotState.FOUL_AND_MISS);
            shotResult.AddPenalty(firstHitBall == null ? 4 : firstHitBall.GetScore());
        }

        // 3. Check all the potted balls and collect score first
        Set<RedBall> pottedBallsInThisShot = new HashSet<>();
        for (Ball ball : allRemainingBalls) {
            if (ball.IsPotted()) {
                // 1.1 Cue ball fall, foul and replace cue ball to D area;
                if (ball instanceof CueBall) {
                    shotResult.AddState(ShotResult.ShotState.CUE_BALL_FOUL);
                    shotResult.AddPenalty(firstHitBall == null ? 4 : firstHitBall.GetScore());
                    cueBall.ResetToDefaultPlace();
                } else if (ball instanceof RedBall) {
                    RedBall pottedBall = (RedBall) ball;
                    if (!targetBalls.contains(pottedBall) || (!isTargetRed && (firstHitBall != pottedBall))) {
                        // 1.2 color ball fall when target red ball, or red ball fall when target color ball
                        shotResult.AddState(ShotResult.ShotState.FOUL);
                        shotResult.AddPenalty(pottedBall.GetScore());
                    } else {
                        // 1.3 Valid goal
                        shotResult.AddScore(isFreeBall ? freeBallPoint : pottedBall.GetScore());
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
                    pottedColorBall.PlaceToDefaultPosition(allRemainingBalls);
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

        return shotResult;
    }

    private void CheckTouchingBall(ShotResult shotResult) {
        // 1. Clear touching balls container for the last pot
        touchingBalls.clear();

        // 2. Check touching balls for the current pot
        for (Ball ball : allRemainingBalls) {
            if (ball instanceof CueBall)
                continue;
            if (ball.CheckTouching(cueBall)) {
                touchingBalls.add((RedBall) ball);
                shotResult.AddState(ShotResult.ShotState.TOUCHING_BALL);
            }
        }
    }

    private void CheckFreeBall(ShotResult shotResult, Set<RedBall> nextTargetBalls,
                               boolean isNextCleanColor, boolean isCueBallInHand) {
        Set<RedBall> obstacleBalls;
        if (shotResult.IsFoul()) {
            // 1. Determine obstacles
            obstacleBalls = new HashSet<>(colorBalls);
            if (isNextCleanColor) {
                obstacleBalls.removeAll(nextTargetBalls);
            }

            // 2. If the cue ball is in-hand, we need to check free ball for the whole D-area;
            //    Otherwise, we just need to check free ball for the current cue ball position.
            if (isCueBallInHand) {
                isFreeBall = Table.CheckFreeBallForTheWholeDArea(
                        nextTargetBalls, obstacleBalls, allRemainingBalls);
            } else {
                isFreeBall = Table.CheckFreeBall(
                        cueBall.GetPosition(), nextTargetBalls, obstacleBalls);
            }

            // 3. Add free ball state to shot result
            if (isFreeBall) {
                shotResult.AddState(ShotResult.ShotState.FREE_BALL);
            }
        } else {
            // 4. If the current pot is a free ball pot, and the free ball just snookered,
            // it should be a FOUL
            if (isFreeBall) {
                obstacleBalls = Set.of(firstHitBall);
                if (Table.CheckFreeBall(cueBall.GetPosition(), nextTargetBalls, obstacleBalls)) {
                    shotResult.AddState(ShotResult.ShotState.FOUL);
                    shotResult.AddState(ShotResult.ShotState.FREE_BALL);
                } else {
                    isFreeBall = false;
                }
            }
        }
        // 2.5 Reset firstHitBall
        firstHitBall = null;
    }

    private static Ball GetBall(Fixture fixture) {
        Object userData = fixture.getBody().getUserData();
        return userData instanceof Ball ? (Ball) userData : null;
    }

    // User selected to retake the shot from UI
    public void RetakeShot() {
        if (playerHolder.GetCurrentPlayer().getState() == Player.PlayerState.DECIDING) {
            Set<Ball> pottedBallsNeedToBePutBack = new HashSet<>();
            for (Ball ball : allRemainingBalls) {
                ball.PutBack();
            }
            for (Ball ball : pottedBalls) {
                ball.PutBack();
                if (!ball.IsPotted()) {
                    pottedBallsNeedToBePutBack.add(ball);
                    allRemainingBalls.add(ball);
                    if (ball instanceof ColorBall) {
                        colorBalls.add((ColorBall) ball);
                    } else if (ball instanceof RedBall) {
                        redBalls.add((RedBall) ball);
                    }
                }
            }
            pottedBalls.removeAll(pottedBallsNeedToBePutBack);
            isFreeBall = false;
            targetBalls = genarateTargetBalls(isTargetRed, isCleanColor);
            updateSnapshot();

            playerHolder.switchTurnToPot();
            notifyGameStateChange();
        }
    }

    /** User selected continue to pot from UI
     *
     * @param isViolator Weather is violator to continue pot or his opponent to continue pot
     * @param isCueBallInHand Weather need to replace cue ball in D-area prior to pot or not
     * @param withFreeBall Weather pot free ball or not
     */
    public void ContinuePot(boolean isViolator, boolean isCueBallInHand, boolean withFreeBall) {
        if (playerHolder.GetCurrentPlayer().getState() == Player.PlayerState.DECIDING) {
            // Update flags and targetBalls as player decided.
            updateSnapshot();
            isFreeBall = withFreeBall;
            if (redBalls.isEmpty()) {
                isTargetRed = false;
                isCleanColor = true;
            } else {
                isTargetRed = true;
                isCleanColor = false;
            }
            targetBalls = genarateTargetBalls(isTargetRed, isCleanColor);

            // Update player state
            if (isViolator) {
                if (isCueBallInHand) {
                    playerHolder.switchTurnToPotFromDArea();
                } else {
                    playerHolder.switchTurnToPot();
                }
            } else {
                if (isCueBallInHand) {
                    playerHolder.GetCurrentPlayer().onPlacingCueBallInDArea();
                } else {
                    playerHolder.GetCurrentPlayer().onActionFinish();
                }
            }
            notifyGameStateChange();
        }
    }

    private Set<RedBall> genarateTargetBalls(boolean isTargetRed, boolean isCleanColor) {
        Set<RedBall> result;

        if (isTargetRed) {
            result = new HashSet<>(redBalls);
        } else if (isCleanColor) {
            result = colorBalls.isEmpty()
                    ? new HashSet<>()
                    : new HashSet<>(Set.of(colorBalls.first()));
        } else {
            result = new HashSet<>(colorBalls);
        }

        return result;
    }

    private void updateSnapshot() {
        for (Ball ball : allRemainingBalls) {
            ball.UpdateSnapshot();
        }
        for (Ball ball : pottedBalls) {
            ball.UpdateSnapshot();
        }
    }

    public boolean isCurrentPlayerAllowedToConcede() {
        boolean isCurrentPlayerSnookersRequired = isSnookerRequired &&
                (playerHolder.GetCurrentPlayer() != playerHolder.GetFrameLeader());
        return isCurrentPlayerSnookersRequired &&
                (playerHolder.GetCurrentPlayer().getState() != Player.PlayerState.OFF_TABLE);
    }

    public boolean isCurrentFrameOver() {
        return redBalls.isEmpty() && colorBalls.isEmpty() && (playerHolder.GetAhead() != 0);
    }

    public boolean isMatchOver() {
        return referee.IsMatchOver();
    }

    public void ConcedeFrame() {
        if (isCurrentPlayerAllowedToConcede()) {
            referee.onFrameConceded();
            if (referee.IsMatchOver()) {
                notifyGameStateChange();
            } else {
                RestartGame();
            }
        }
    }

    public void StartNewFrame() {
        if (isCurrentFrameOver() && !referee.IsMatchOver()) {
            RestartGame();
        }
    }

    private void notifyGameStateChange() {
        GameState newState = GameState.IN_GAME;
        if (referee.IsMatchOver()) {
            newState = GameState.MATCH_OVER;
        } else if (isCurrentPlayerAllowedToConcede()) {
            newState = GameState.ALLOW_CONCEDE_FRAME;
        } else if (isCurrentFrameOver()) {
            newState = GameState.FRAME_OVER;
        }

        if (newState != gameState) {
            gameState = newState;
            if (gameStateChangeListener != null) {
                gameStateChangeListener.onGameStateChanged(newState);
            }
        }
    }
}
