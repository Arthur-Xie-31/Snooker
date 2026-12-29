package com.example.snooker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.snooker.model.Ball;
import com.example.snooker.model.ColorBall;
import com.example.snooker.model.CueBall;
import com.example.snooker.model.Cushion;
import com.example.snooker.model.Player;
import com.example.snooker.model.PlayerHolder;
import com.example.snooker.model.RedBall;
import com.example.snooker.model.Referee;
import com.example.snooker.model.Table;
import com.example.snooker.util.ShotResult;
import com.example.snooker.util.Utility;

import org.jbox2d.common.Vec2;
import org.jbox2d.dynamics.Body;
import org.jbox2d.dynamics.World;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@RunWith(AndroidJUnit4.class)
public class ModelLogicTest {

    private static World newWorld() {
        return new World(new Vec2(0, 0));
    }

    @Test
    public void ballPositionPottedSnapshotAndCollisionHelpers() throws Exception {
        World world = newWorld();
        RedBall ball = new RedBall(world, 10f, 20f);

        assertFalse(ball.IsPotted());
        assertEquals(10f, ball.GetPosition().x, 0.001f);
        assertEquals(20f, ball.GetPosition().y, 0.001f);
        assertTrue(ball.IsStopped());

        Body body = getBallBody(ball);
        body.setLinearVelocity(new Vec2(1f, 0f));
        assertFalse(ball.IsStopped());
        body.setLinearVelocity(new Vec2(0.05f, 0f));
        assertTrue(ball.IsStopped());
        assertEquals(0f, body.getLinearVelocity().length(), 0.0001f);

        ball.SetPosition(new Vec2(30f, 40f));
        assertTrue(ball.CheckCoincide(new Vec2(30f + Ball.RADIUS * 2f, 40f)));
        assertFalse(ball.CheckCoincide(new Vec2(30f + Ball.RADIUS * 2f + 0.2f, 40f)));

        RedBall nearBall = new RedBall(world, 30f + Ball.RADIUS * 2f + 0.01f, 40f);
        assertTrue(ball.CheckTouching(nearBall));
        assertFalse(ball.CheckTouching(ball));
        nearBall.SetPosition(new Vec2(100f, 100f));
        assertFalse(ball.CheckTouching(nearBall));

        ball.UpdateSnapshot();
        ball.SetPosition(new Vec2(50f, 60f));
        ball.PutBack();
        assertEquals(30f, ball.GetPosition().x, 0.001f);
        assertEquals(40f, ball.GetPosition().y, 0.001f);
        assertFalse(ball.IsPotted());

        ball.SetAsPotted();
        assertTrue(ball.IsPotted());
        assertEquals(-100f, ball.GetPosition().x, 0.001f);
        ball.UpdateSnapshot();
        ball.PutBack();
        assertTrue(ball.IsPotted());

        ball.ResetToDefaultPlace();
        assertFalse(ball.IsPotted());
        assertEquals(10f, ball.GetPosition().x, 0.001f);
        assertEquals(20f, ball.GetPosition().y, 0.001f);
    }

    @Test
    public void cueBallPlacementStaysInsideDAreaAndAvoidsOverlap() {
        World world = newWorld();
        CueBall cueBall = new CueBall(world, 0f, 0f);
        Set<Ball> balls = new HashSet<>();
        balls.add(cueBall);

        Vec2 clamped = CueBall.GetValidPositionInDArea(
                new Vec2(Table.WIDTH, Table.LENGTH), balls);
        assertTrue(clamped.y <= Table.D_AREA_CENTER.y + 0.001f);
        assertTrue(Utility.Distance(clamped, Table.D_AREA_CENTER) <= Table.D_AREA_RADIUS + 0.001f);

        Vec2 inside = new Vec2(Table.D_AREA_CENTER.x, Table.D_AREA_CENTER.y - 10f);
        Vec2 unchanged = CueBall.GetValidPositionInDArea(inside, balls);
        assertEquals(inside.x, unchanged.x, 0.001f);
        assertEquals(inside.y, unchanged.y, 0.001f);

        RedBall blocker = new RedBall(world, inside.x, inside.y);
        balls.add(blocker);
        Vec2 shifted = CueBall.GetValidPositionInDArea(inside, balls);
        assertEquals(inside.x, shifted.x, 0.001f);
        assertEquals(inside.y - Ball.RADIUS * 2f, shifted.y, 0.001f);
    }

    @Test
    public void colorBallOwnSpotScanOrderAndFallbackDown() {
        World world = newWorld();
        ColorBall black = new ColorBall(world, 7);
        ColorBall pink = new ColorBall(world, 6);

        assertEquals(7, black.GetScore());
        assertEquals(6, pink.GetScore());
        Vec2 blackDefault = new Vec2(black.GetPosition());

        Set<Ball> balls = new HashSet<>();
        balls.add(pink);
        black.PlaceToDefaultPosition(balls);
        assertEquals(blackDefault.x, black.GetPosition().x, 0.001f);
        assertEquals(blackDefault.y, black.GetPosition().y, 0.001f);

        // Occupy black's own spot; black should take the first free spot in
        // black -> yellow order, which is blue because pink is also occupied.
        balls.add(new RedBall(world, blackDefault.x, blackDefault.y));
        black.PlaceToDefaultPosition(balls);
        Vec2 blueDefault = new Vec2(Table.WIDTH / 2, Table.LENGTH / 2);
        assertEquals(blueDefault.x, black.GetPosition().x, 0.001f);
        assertEquals(blueDefault.y, black.GetPosition().y, 0.001f);

        // Occupy every default color spot; black should fall back downward
        // from its own default position.
        Set<Vec2> defaults = new HashSet<>(Arrays.asList(
                new Vec2(Table.WIDTH / 2, Table.LENGTH / 11 * 10),
                new Vec2(Table.WIDTH / 2, Table.LENGTH / 4 * 3),
                new Vec2(Table.WIDTH / 2, Table.LENGTH / 2),
                new Vec2(Table.WIDTH / 2, Table.LENGTH / 5),
                new Vec2(Table.WIDTH / 3 * 2, Table.LENGTH / 5),
                new Vec2(Table.WIDTH / 3, Table.LENGTH / 5)
        ));
        for (Vec2 position : defaults) {
            boolean alreadyOccupied = false;
            for (Ball ball : balls) {
                if (Utility.Distance(ball.GetPosition(), position) < Ball.RADIUS) {
                    alreadyOccupied = true;
                    break;
                }
            }
            if (!alreadyOccupied) {
                balls.add(new RedBall(world, position.x, position.y));
            }
        }
        black.PlaceToDefaultPosition(balls);
        assertEquals(blackDefault.x, black.GetPosition().x, 0.001f);
        assertEquals(blackDefault.y + Ball.RADIUS * 2f, black.GetPosition().y, 0.001f);
    }

    @Test
    public void redBallVisibilityRespectsObstacles() {
        World world = newWorld();
        RedBall target = new RedBall(world, 50f, 30f);
        Vec2 cuePosition = new Vec2(5f, 30f);
        ColorBall obstacle = new ColorBall(world, 5);

        assertTrue(target.IsCompletelyVisible(cuePosition, Collections.emptySet()));

        obstacle.SetPosition(new Vec2(25f, 30f));
        Set<RedBall> obstacles = new HashSet<>();
        obstacles.add(obstacle);
        assertFalse(target.IsCompletelyVisible(cuePosition, obstacles));

        obstacle.SetPosition(new Vec2(25f, 60f));
        assertTrue(target.IsCompletelyVisible(cuePosition, obstacles));

        obstacle.SetPosition(new Vec2(55f, 30f)); // behind target
        assertTrue(target.IsCompletelyVisible(cuePosition, obstacles));

        obstacle.SetPosition(new Vec2(6.5f, 30f)); // too close to cue ball
        assertTrue(target.IsCompletelyVisible(cuePosition, obstacles));

        target.SetPosition(new Vec2(6f, 30f)); // overlapping cue ball
        assertTrue(target.IsCompletelyVisible(cuePosition, obstacles));
    }

    @Test
    public void tableDetectsPocketedBallsAndFreeBall() {
        World world = newWorld();
        Table table = new Table(world);
        RedBall inPocket = new RedBall(world, Cushion.THICKNESS, Cushion.THICKNESS);
        RedBall onTable = new RedBall(world, 30f, 60f);
        Set<Ball> allBalls = new HashSet<>(Arrays.asList(inPocket, onTable));
        table.CheckPottedBalls(allBalls);
        assertTrue(inPocket.IsPotted());
        assertFalse(onTable.IsPotted());

        RedBall target = new RedBall(world, 50f, 30f);
        ColorBall obstacle = new ColorBall(world, 5);
        obstacle.SetPosition(new Vec2(25f, 30f));
        Vec2 cuePosition = new Vec2(5f, 30f);
        assertTrue(Table.CheckFreeBall(cuePosition,
                Collections.singleton(target), Collections.singleton(obstacle)));
        assertFalse(Table.CheckFreeBall(cuePosition,
                Collections.singleton(target), Collections.emptySet()));
    }

    @Test
    public void playerStateTransitionsAndScoring() {
        World world = newWorld();
        Player player = new Player("Alice", world, new Vec2(20f, 20f), true);
        assertEquals("Alice", player.GetName());
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, player.getState());

        player.onActionFinish();
        assertEquals(Player.PlayerState.AIMING, player.getState());
        player.Aiming(new Vec2(50f, 20f));
        player.onActionFinish();
        assertEquals(Player.PlayerState.FEATHERING, player.getState());
        player.feathering(new Vec2(30f, 20f), new Vec2(20f, 20f));
        player.decideCue();
        assertEquals(Player.PlayerState.CUEING, player.getState());
        player.onActionFinish();
        assertEquals(Player.PlayerState.MOVING, player.getState());
        player.onActionFinish();
        assertEquals(Player.PlayerState.AIMING, player.getState());

        player.AddBreak(3);
        assertEquals(3, player.GetPoints());
        assertEquals(3, player.GetBreak());
        player.AddBreak(4);
        assertEquals(7, player.GetPoints());
        assertEquals(7, player.GetBreak());

        player.onBreakOver();
        assertEquals(Player.PlayerState.OFF_TABLE, player.getState());
        assertEquals(0, player.GetBreak());
        assertEquals(7, player.GetPoints());

        player.onBreakStart();
        assertEquals(Player.PlayerState.AIMING, player.getState());
        player.onDecide();
        assertEquals(Player.PlayerState.DECIDING, player.getState());
        player.onPlacingCueBallInDArea();
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, player.getState());
        player.onOpponentFoul(4);
        assertEquals(11, player.GetPoints());

        player.onFrameOver(true);
        assertEquals(Player.PlayerState.OFF_TABLE, player.getState());
        assertEquals(0, player.GetPoints());
        assertEquals(1, player.GetFrameWon());
    }

    @Test
    public void playerHolderTurnSwitchingAndFrameClosing() {
        World world = newWorld();
        Player left = new Player("Left", world, new Vec2(20f, 20f), true);
        Player right = new Player("Right", world, new Vec2(20f, 20f), false);
        PlayerHolder holder = new PlayerHolder(left, right);

        assertSame(left, holder.GetCurrentPlayer());

        left.AddBreak(10);
        assertSame(left, holder.GetFrameLeader());

        holder.switchTurnToPot();
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.AIMING, right.getState());
        assertEquals(Player.PlayerState.OFF_TABLE, left.getState());

        holder.switchTurnToDecide();
        assertSame(left, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.DECIDING, left.getState());

        holder.switchTurnToPotFromDArea();
        assertSame(right, holder.GetCurrentPlayer());
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, right.getState());

        right.onOpponentFoul(4);
        assertEquals(6, holder.GetAhead());

        holder.CloseTheFrame();
        assertEquals(1, left.GetFrameWon());
        assertEquals(0, right.GetFrameWon());
        assertEquals(0, left.GetPoints());
        assertEquals(0, right.GetPoints());
        assertEquals(Player.PlayerState.OFF_TABLE, left.getState());
        assertEquals(Player.PlayerState.OFF_TABLE, right.getState());
        assertSame(left, holder.GetMatchLeader());
    }

    @Test
    public void refereeClaimsShotsFramesAndMatchEnd() throws Exception {
        World world = newWorld();
        PlayerHolder holder = new PlayerHolder(
                new Player("Left", world, new Vec2(20f, 20f), true),
                new Player("Right", world, new Vec2(20f, 20f), false));
        Referee referee = new Referee(3, holder);

        referee.onFrameStart();
        assertEquals(Player.PlayerState.PLACING_CUE_BALL, holder.GetCurrentPlayer().getState());
        assertTrue(getStringField(referee, "claim").contains("Frame 1, Left to break"));

        ShotResult validPot = new ShotResult();
        validPot.AddScore(5);
        referee.ClaimPot(validPot);
        assertEquals(5, holder.GetCurrentPlayer().GetPoints());
        assertEquals(5, holder.GetCurrentPlayer().GetBreak());
        assertEquals(Player.PlayerState.AIMING, holder.GetCurrentPlayer().getState());

        ShotResult foul = new ShotResult();
        foul.AddState(ShotResult.ShotState.FOUL);
        foul.AddPenalty(4);
        referee.ClaimPot(foul);
        assertEquals(Player.PlayerState.DECIDING, holder.GetCurrentPlayer().getState());
        assertEquals(4, holder.GetCurrentPlayer().GetPoints());

        ShotResult failedPot = new ShotResult();
        referee.ClaimPot(failedPot);
        assertEquals(Player.PlayerState.AIMING, holder.GetCurrentPlayer().getState());

        referee.onFrameEnd();
        assertFalse(referee.IsMatchOver());
        assertEquals(2, referee.GetCurrentFrame());
        assertTrue(getStringField(referee, "claim").contains("won the frame"));

        // A 1-frame match ends as soon as the first frame is closed.
        PlayerHolder shortHolder = new PlayerHolder(
                new Player("A", world, new Vec2(20f, 20f), true),
                new Player("B", world, new Vec2(20f, 20f), false));
        Referee shortReferee = new Referee(1, shortHolder);
        shortReferee.onFrameStart();
        shortHolder.GetCurrentPlayer().AddBreak(10);
        shortReferee.onFrameConceded();
        assertTrue(shortReferee.IsMatchOver());
        assertTrue(getStringField(shortReferee, "claim").contains("and match"));
    }

    private static Body getBallBody(Ball ball) throws Exception {
        Field field = Ball.class.getDeclaredField("body");
        field.setAccessible(true);
        return (Body) field.get(ball);
    }

    private static String getStringField(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (String) field.get(object);
    }
}
