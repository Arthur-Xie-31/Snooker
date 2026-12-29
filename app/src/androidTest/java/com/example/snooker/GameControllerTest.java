package com.example.snooker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.snooker.model.Ball;
import com.example.snooker.model.ColorBall;
import com.example.snooker.model.CueBall;
import com.example.snooker.model.Player;
import com.example.snooker.model.PlayerHolder;
import com.example.snooker.model.RedBall;
import com.example.snooker.model.Referee;
import com.example.snooker.model.Table;

import org.jbox2d.common.Vec2;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@RunWith(AndroidJUnit4.class)
public class GameControllerTest {

    private static GameController newController(int frameNum) {
        Context context = ApplicationProvider.getApplicationContext();
        GameView gameView = new GameView(context, null);
        return new GameController(gameView, "Alice", "Bob", frameNum);
    }

    @Test
    public void initialStateIsCorrect() throws Exception {
        GameController controller = newController(3);

        Set<RedBall> redBalls = get(controller, "redBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");
        Referee referee = get(controller, "referee");

        assertEquals(15, redBalls.size());
        assertEquals(6, colorBalls.size());
        assertTrue(targetBalls.containsAll(redBalls));
        assertTrue((Boolean) get(controller, "isTargetRed"));
        assertFalse((Boolean) get(controller, "isCleanColor"));
        assertFalse((Boolean) get(controller, "isFreeBall"));
        assertFalse((Boolean) get(controller, "isSnookerRequired"));
        assertEquals("Alice", left.GetName());
        assertEquals("Bob", right.GetName());
        assertEquals(0, left.GetPoints());
        assertEquals(0, right.GetPoints());
        assertEquals(1, referee.GetCurrentFrame());
        assertSame(left, holder.GetCurrentPlayer());
        assertFalse(controller.isMatchOver());
        assertFalse(controller.isCurrentFrameOver());
        assertEquals(GameController.GameState.IN_GAME, get(controller, "gameState"));
    }

    @Test
    public void pottingRedScoresOneAndMakesColorTheTarget() throws Exception {
        GameController controller = newController(3);
        Set<RedBall> redBalls = get(controller, "redBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");
        Set<Ball> allRemainingBalls = get(controller, "allRemainingBalls");
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");

        RedBall red = redBalls.iterator().next();
        shoot(controller, red, red);

        targetBalls = get(controller, "targetBalls");
        assertEquals(1, left.GetPoints());
        assertEquals(1, left.GetBreak());
        assertEquals(Player.PlayerState.AIMING, left.getState());
        assertFalse((Boolean) get(controller, "isTargetRed"));
        assertFalse((Boolean) get(controller, "isCleanColor"));
        assertEquals(14, redBalls.size());
        assertTrue(pottedBalls.contains(red));
        assertFalse(allRemainingBalls.contains(red));
        assertEquals(6, targetBalls.size());
        assertTrue(targetBalls.containsAll(colorBalls));
        assertEquals(Player.PlayerState.AIMING, left.getState());
    }

    @Test
    public void pottingColorAfterRedScoresValueAndRespotsColor() throws Exception {
        GameController controller = newController(3);
        Set<RedBall> redBalls = get(controller, "redBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");

        RedBall red = redBalls.iterator().next();
        shoot(controller, red, red);

        ColorBall black = (ColorBall) colorBalls.last();
        shoot(controller, black, black);

        targetBalls = get(controller, "targetBalls");
        assertEquals(8, left.GetPoints());
        assertEquals(8, left.GetBreak());
        assertTrue((Boolean) get(controller, "isTargetRed"));
        assertTrue(colorBalls.contains(black));
        assertFalse(pottedBalls.contains(black));
        assertFalse(black.IsPotted());
        assertEquals(Table.WIDTH / 2, black.GetPosition().x, 0.01f);
        assertEquals(Table.LENGTH / 11 * 10, black.GetPosition().y, 0.01f);
        assertTrue(targetBalls.containsAll(redBalls));
    }

    @Test
    public void pottingColorWhenRedIsOnIsFoul() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");

        ColorBall black = (ColorBall) colorBalls.last();
        shoot(controller, black, black);

        assertTrue(foul.called);
        assertTrue(foul.isFoulAndMiss);
        assertFalse(foul.isCueBallInHand);
        assertEquals(7, right.GetPoints());
        assertEquals(Player.PlayerState.DECIDING, right.getState());
        assertEquals(Player.PlayerState.OFF_TABLE, left.getState());
        assertTrue(colorBalls.contains(black));
        assertFalse(pottedBalls.contains(black));
    }

    @Test
    public void foulAndMissWithoutContactGivesPenaltyAndDecision() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");

        shoot(controller, null);

        assertTrue(foul.called);
        assertTrue(foul.isFoulAndMiss);
        assertFalse(foul.isCueBallInHand);
        assertFalse(foul.isFreeBall);
        assertEquals(4, right.GetPoints());
        assertEquals(Player.PlayerState.DECIDING, right.getState());
        assertEquals(Player.PlayerState.OFF_TABLE, left.getState());
        assertEquals(0, left.GetPoints());
    }

    @Test
    public void cueBallPottedIsCueBallFoul() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        Set<RedBall> redBalls = get(controller, "redBalls");
        CueBall cueBall = get(controller, "cueBall");
        PlayerHolder holder = get(controller, "playerHolder");
        Player right = get(holder, "rightPlayer");

        RedBall red = redBalls.iterator().next();
        shoot(controller, red, cueBall);

        assertTrue(foul.called);
        assertFalse(foul.isFoulAndMiss);
        assertTrue(foul.isCueBallInHand);
        assertEquals(4, right.GetPoints());
        assertFalse(cueBall.IsPotted());
        assertEquals(Table.WIDTH / 12 * 5, cueBall.GetPosition().x, 0.01f);
        assertEquals(Table.LENGTH / 5, cueBall.GetPosition().y, 0.01f);
    }

    @Test
    public void freeBallDetectedWhenAllRedsAreHidden() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        Set<RedBall> redBalls = get(controller, "redBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        CueBall cueBall = get(controller, "cueBall");

        cueBall.SetPosition(new Vec2(10f, 30f));
        for (RedBall red : redBalls) {
            red.SetPosition(new Vec2(50f, 30f));
        }
        int index = 0;
        for (RedBall color : colorBalls) {
            if (color.GetScore() == 7) {
                color.SetPosition(new Vec2(25f, 30f));
            } else {
                color.SetPosition(new Vec2(60f, 120f - index * 2f));
            }
            index++;
        }

        assertTrue(Table.CheckFreeBall(cueBall.GetPosition(), redBalls, colorBalls));
        shoot(controller, null);

        assertTrue(foul.called);
        assertTrue(foul.isFoulAndMiss);
        assertTrue(foul.isFreeBall);
        assertTrue((Boolean) get(controller, "isFreeBall"));
    }

    @Test
    public void freeBallPotScoresOriginalBallValueAndRespotsColor() throws Exception {
        GameController controller = newController(3);
        set(controller, "isFreeBall", true);
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");

        ColorBall black = (ColorBall) colorBalls.last();
        shoot(controller, black, black);

        assertEquals(1, left.GetPoints());
        assertEquals(1, left.GetBreak());
        assertTrue(colorBalls.contains(black));
        assertFalse(pottedBalls.contains(black));
        assertFalse(black.IsPotted());
        assertFalse((Boolean) get(controller, "isTargetRed"));
    }

    @Test
    public void lastRedStartsCleanColorPhaseAndColorsAreRemovedInOrder() throws Exception {
        GameController controller = newController(3);
        Set<RedBall> redBalls = get(controller, "redBalls");
        Set<Ball> allRemainingBalls = get(controller, "allRemainingBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");

        List<RedBall> redList = new ArrayList<>(redBalls);
        RedBall lastRed = redList.get(0);
        for (int i = 1; i < redList.size(); i++) {
            RedBall red = redList.get(i);
            red.SetAsPotted();
            redBalls.remove(red);
            allRemainingBalls.remove(red);
            pottedBalls.add(red);
        }
        set(controller, "targetBalls", new HashSet<>(redBalls));

        shoot(controller, lastRed, lastRed);

        targetBalls = get(controller, "targetBalls");
        assertFalse((Boolean) get(controller, "isTargetRed"));
        assertFalse((Boolean) get(controller, "isCleanColor"));
        assertTrue(redBalls.isEmpty());
        assertEquals(1, left.GetPoints());
        assertTrue(targetBalls.containsAll(colorBalls));

        ColorBall black = (ColorBall) colorBalls.last();
        shoot(controller, black, black);

        targetBalls = get(controller, "targetBalls");
        assertEquals(8, left.GetPoints());
        assertTrue((Boolean) get(controller, "isCleanColor"));
        assertFalse((Boolean) get(controller, "isTargetRed"));
        assertTrue(colorBalls.contains(black));
        RedBall yellow = colorBalls.first();
        assertEquals(1, targetBalls.size());
        assertTrue(targetBalls.contains(yellow));

        shoot(controller, yellow, yellow);

        targetBalls = get(controller, "targetBalls");
        assertEquals(10, left.GetPoints());
        assertFalse(colorBalls.contains(yellow));
        assertTrue(pottedBalls.contains(yellow));
        assertTrue((Boolean) get(controller, "isCleanColor"));
        assertEquals(1, targetBalls.size());
        assertTrue(targetBalls.contains(colorBalls.first()));
    }

    @Test
    public void frameEndAwardsFinalPointsAndNextFrameRestoresTable() throws Exception {
        GameController controller = newController(3);
        GameStateCapture states = new GameStateCapture();
        controller.SetGameStateChangeListener(states);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");
        Referee referee = get(controller, "referee");

        prepareFinalBlackShot(controller);
        shoot(controller, getBlack(controller), getBlack(controller));

        assertTrue(controller.isCurrentFrameOver());
        assertFalse(controller.isMatchOver());
        assertEquals(GameController.GameState.FRAME_OVER, states.lastState);
        assertEquals(1, left.GetFrameWon());
        assertEquals(0, right.GetFrameWon());
        assertEquals(Player.PlayerState.OFF_TABLE, left.getState());
        assertEquals(Player.PlayerState.OFF_TABLE, right.getState());

        controller.StartNewFrame();

        assertFalse(controller.isCurrentFrameOver());
        assertEquals(15, ((Set<?>) get(controller, "redBalls")).size());
        assertEquals(6, ((Set<?>) get(controller, "colorBalls")).size());
        assertEquals(0, ((Set<?>) get(controller, "pottedBalls")).size());
        assertEquals(2, referee.GetCurrentFrame());
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, right.getState());
        assertEquals(GameController.GameState.IN_GAME, states.lastState);
    }

    @Test
    public void matchOverAfterFinalFrameAndStartNewFrameIsIgnored() throws Exception {
        GameController controller = newController(1);
        GameStateCapture states = new GameStateCapture();
        controller.SetGameStateChangeListener(states);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Referee referee = get(controller, "referee");

        prepareFinalBlackShot(controller);
        shoot(controller, getBlack(controller), getBlack(controller));

        assertTrue(controller.isMatchOver());
        assertEquals(GameController.GameState.MATCH_OVER, states.lastState);
        assertEquals(1, left.GetFrameWon());
        int frameBefore = referee.GetCurrentFrame();

        controller.StartNewFrame();
        assertEquals(frameBefore, referee.GetCurrentFrame());
        assertTrue(controller.isCurrentFrameOver());
    }

    @Test
    public void snookersRequiredAllowsConcedeAndStartsNextFrame() throws Exception {
        GameController controller = newController(3);
        GameStateCapture states = new GameStateCapture();
        controller.SetGameStateChangeListener(states);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");
        Set<RedBall> redBalls = get(controller, "redBalls");

        setIntField(left, "score", 200);
        RedBall red = redBalls.iterator().next();
        shoot(controller, red); // legal contact, no pot -> turn passes to right

        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.AIMING, right.getState());
        assertTrue((Boolean) get(controller, "isSnookerRequired"));
        assertTrue(controller.isCurrentPlayerAllowedToConcede());
        assertEquals(GameController.GameState.ALLOW_CONCEDE_FRAME, states.lastState);

        controller.ConcedeFrame();

        assertFalse(controller.isMatchOver());
        assertEquals(2, getReferee(controller).GetCurrentFrame());
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, right.getState());
        assertEquals(0, left.GetPoints());
        assertEquals(0, right.GetPoints());
        assertEquals(15, ((Set<?>) get(controller, "redBalls")).size());
        assertEquals(6, ((Set<?>) get(controller, "colorBalls")).size());
    }

    @Test
    public void concedingFinalFrameEndsMatchInsteadOfStartingNextFrame() throws Exception {
        GameController controller = newController(1);
        GameStateCapture states = new GameStateCapture();
        controller.SetGameStateChangeListener(states);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");
        Set<RedBall> redBalls = get(controller, "redBalls");

        setIntField(left, "score", 200);
        shoot(controller, redBalls.iterator().next());

        assertTrue(controller.isCurrentPlayerAllowedToConcede());
        controller.ConcedeFrame();

        assertTrue(controller.isMatchOver());
        assertEquals(GameController.GameState.MATCH_OVER, states.lastState);
        assertEquals(1, left.GetFrameWon());
        assertEquals(Player.PlayerState.OFF_TABLE, right.getState());
        assertEquals(15, ((Set<?>) get(controller, "redBalls")).size());
    }

    @Test
    public void retakeRestoresBallsTargetAndTurn() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");
        Set<RedBall> redBalls = get(controller, "redBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");

        RedBall red = redBalls.iterator().next();
        Vec2 originalPosition = new Vec2(red.GetPosition());
        call(controller, "updateSnapshot");
        red.SetAsPotted();
        set(controller, "firstHitBall", null);
        call(controller, "checkAndClaimPotResult");

        assertTrue(foul.called);
        assertSame(right, holder.GetCurrentPlayer());
        assertFalse(redBalls.contains(red));
        assertTrue(pottedBalls.contains(red));

        controller.RetakeShot();

        targetBalls = get(controller, "targetBalls");
        assertTrue(redBalls.contains(red));
        assertTrue(((Set<Ball>) get(controller, "allRemainingBalls")).contains(red));
        assertFalse(pottedBalls.contains(red));
        assertFalse(red.IsPotted());
        assertEquals(originalPosition.x, red.GetPosition().x, 0.01f);
        assertEquals(originalPosition.y, red.GetPosition().y, 0.01f);
        assertSame(left, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.AIMING, left.getState());
        assertFalse((Boolean) get(controller, "isFreeBall"));
        assertTrue(targetBalls.containsAll(redBalls));
    }

    @Test
    public void continuePotUpdatesTargetAndTurn() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        Player right = get(holder, "rightPlayer");
        Set<RedBall> redBalls = get(controller, "redBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");

        shoot(controller, null); // foul and miss -> right to decide
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.DECIDING, right.getState());

        // The opponent (right) asks the violator (left) to continue.
        controller.ContinuePot(true, false, false);
        targetBalls = get(controller, "targetBalls");
        assertSame(left, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.AIMING, left.getState());
        assertTrue((Boolean) get(controller, "isTargetRed"));
        assertTrue(targetBalls.containsAll(redBalls));
        assertFalse((Boolean) get(controller, "isFreeBall"));
    }

    @Test
    public void selfContinueWithCueBallInHand() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        PlayerHolder holder = get(controller, "playerHolder");
        Player right = get(holder, "rightPlayer");
        Set<RedBall> redBalls = get(controller, "redBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");
        CueBall cueBall = get(controller, "cueBall");

        shoot(controller, null, cueBall);
        assertTrue(foul.called);
        assertTrue(foul.isCueBallInHand);

        controller.ContinuePot(false, true, false);

        targetBalls = get(controller, "targetBalls");
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, right.getState());
        assertFalse((Boolean) get(controller, "isFreeBall"));
        assertTrue((Boolean) get(controller, "isTargetRed"));
        assertTrue(targetBalls.containsAll(redBalls));
    }

    @Test
    public void selfContinueWithFreeBall() throws Exception {
        GameController controller = newController(3);
        FoulCapture foul = new FoulCapture();
        controller.SetFoulListener(foul);
        PlayerHolder holder = get(controller, "playerHolder");
        Player right = get(holder, "rightPlayer");
        Set<RedBall> redBalls = get(controller, "redBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<RedBall> targetBalls = get(controller, "targetBalls");
        CueBall cueBall = get(controller, "cueBall");

        cueBall.SetPosition(new Vec2(10f, 30f));
        for (RedBall red : redBalls) {
            red.SetPosition(new Vec2(50f, 30f));
        }
        int index = 0;
        for (RedBall color : colorBalls) {
            if (color.GetScore() == 7) {
                color.SetPosition(new Vec2(25f, 30f));
            } else {
                color.SetPosition(new Vec2(60f, 120f - index * 2f));
            }
            index++;
        }
        shoot(controller, null);
        assertTrue(foul.called);
        assertTrue(foul.isFreeBall);

        controller.ContinuePot(false, false, true);

        targetBalls = get(controller, "targetBalls");
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.AIMING, right.getState());
        assertTrue((Boolean) get(controller, "isFreeBall"));
        assertTrue((Boolean) get(controller, "isTargetRed"));
        assertTrue(targetBalls.containsAll(redBalls));
    }

    @Test
    public void handleTouchEventWalksThroughTurnStates() throws Exception {
        GameController controller = newController(3);
        PlayerHolder holder = get(controller, "playerHolder");
        Player left = get(holder, "leftPlayer");
        CueBall cueBall = get(controller, "cueBall");

        assertEquals(Player.PlayerState.PLACING_CUE_BALL, left.getState());
        Vec2 placePoint = new Vec2(Table.WIDTH / 2, Table.LENGTH / 5);
        assertTrue(controller.HandleTouchEvent(placePoint, false));
        assertTrue(controller.HandleTouchEvent(placePoint, true));
        assertEquals(Player.PlayerState.AIMING, left.getState());

        assertTrue(controller.HandleTouchEvent(new Vec2(50f, 20f), false));
        assertTrue(controller.HandleTouchEvent(new Vec2(50f, 20f), true));
        assertEquals(Player.PlayerState.FEATHERING, left.getState());

        Vec2 cuePosition = cueBall.GetPosition();
        Vec2 featherPoint = new Vec2(cuePosition.x + 30f, cuePosition.y);
        assertTrue(controller.HandleTouchEvent(featherPoint, false));
        assertTrue(controller.HandleTouchEvent(featherPoint, true));
        assertEquals(Player.PlayerState.CUEING, left.getState());
    }

    private static void prepareFinalBlackShot(GameController controller) throws Exception {
        Set<RedBall> redBalls = get(controller, "redBalls");
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        Set<Ball> allRemainingBalls = get(controller, "allRemainingBalls");
        Set<Ball> pottedBalls = get(controller, "pottedBalls");

        for (RedBall red : new ArrayList<>(redBalls)) {
            red.SetAsPotted();
            redBalls.remove(red);
            allRemainingBalls.remove(red);
            pottedBalls.add(red);
        }

        ColorBall black = (ColorBall) colorBalls.last();
        for (RedBall color : new ArrayList<>(colorBalls)) {
            if (color == black) continue;
            color.SetAsPotted();
            colorBalls.remove(color);
            allRemainingBalls.remove(color);
            pottedBalls.add(color);
        }

        set(controller, "isTargetRed", false);
        set(controller, "isCleanColor", true);
        set(controller, "targetBalls", new HashSet<>(Collections.singleton(black)));
    }

    private static ColorBall getBlack(GameController controller) throws Exception {
        TreeSet<RedBall> colorBalls = get(controller, "colorBalls");
        return (ColorBall) colorBalls.last();
    }

    private static Referee getReferee(GameController controller) throws Exception {
        return get(controller, "referee");
    }

    private static void shoot(GameController controller, RedBall firstHit, Ball... potted) throws Exception {
        set(controller, "firstHitBall", firstHit);
        for (Ball ball : potted) {
            ball.SetAsPotted();
        }
        call(controller, "checkAndClaimPotResult");
    }

    private static Object call(Object object, String name) throws Exception {
        Method method = object.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(object);
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(object);
    }

    private static void set(Object object, String name, Object value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static void setIntField(Object object, String name, int value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setInt(object, value);
    }

    private static class FoulCapture implements GameController.FoulListener {
        boolean called;
        boolean isFoulAndMiss;
        boolean isFreeBall;
        boolean isCueBallInHand;
        boolean isSnookersRequired;

        @Override
        public void onDecisionRequired(boolean isFoulAndMiss, boolean isFreeBall,
                                       boolean isCueBallInHand, boolean isSnookersRequired) {
            this.called = true;
            this.isFoulAndMiss = isFoulAndMiss;
            this.isFreeBall = isFreeBall;
            this.isCueBallInHand = isCueBallInHand;
            this.isSnookersRequired = isSnookersRequired;
        }
    }

    private static class GameStateCapture implements GameController.GameStateChangeListener {
        GameController.GameState lastState;

        @Override
        public void onGameStateChanged(GameController.GameState state) {
            lastState = state;
        }
    }
}
