package com.example.snooker.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShotResultTest {

    @Test
    public void initialStateHasNoStatesScoreOrPenalty() {
        ShotResult result = new ShotResult();
        assertFalse(result.IsFoul());
        assertEquals(0, result.GetShotScore());
        assertEquals(0, result.GetPenalty());
        for (ShotResult.ShotState state : ShotResult.ShotState.values()) {
            assertFalse(result.HasState(state));
        }
    }

    @Test
    public void addAndCheckMultipleStates() {
        ShotResult result = new ShotResult();
        result.AddState(ShotResult.ShotState.FOUL_AND_MISS);
        result.AddState(ShotResult.ShotState.FREE_BALL);
        result.AddState(ShotResult.ShotState.TOUCHING_BALL);

        assertTrue(result.HasState(ShotResult.ShotState.FOUL_AND_MISS));
        assertTrue(result.HasState(ShotResult.ShotState.FREE_BALL));
        assertTrue(result.HasState(ShotResult.ShotState.TOUCHING_BALL));
        assertFalse(result.HasState(ShotResult.ShotState.FOUL));
        assertFalse(result.HasState(ShotResult.ShotState.CUE_BALL_FOUL));
        assertTrue(result.IsFoul());
    }

    @Test
    public void foulStatesAreReportedAsFoul() {
        for (ShotResult.ShotState state : new ShotResult.ShotState[]{
                ShotResult.ShotState.FOUL,
                ShotResult.ShotState.FOUL_AND_MISS,
                ShotResult.ShotState.CUE_BALL_FOUL}) {
            ShotResult result = new ShotResult();
            result.AddState(state);
            assertTrue(result.IsFoul());
        }

        ShotResult nonFoul = new ShotResult();
        nonFoul.AddState(ShotResult.ShotState.FREE_BALL);
        nonFoul.AddState(ShotResult.ShotState.TOUCHING_BALL);
        assertFalse(nonFoul.IsFoul());
    }

    @Test
    public void scoresAccumulate() {
        ShotResult result = new ShotResult();
        result.AddScore(1);
        result.AddScore(7);
        assertEquals(8, result.GetShotScore());
    }

    @Test
    public void penaltyHasMinimumOfFourAndKeepsMaximum() {
        ShotResult result = new ShotResult();
        result.AddPenalty(1);
        assertEquals(4, result.GetPenalty());

        result.AddPenalty(3);
        assertEquals(4, result.GetPenalty());

        result.AddPenalty(7);
        assertEquals(7, result.GetPenalty());

        result.AddPenalty(5);
        assertEquals(7, result.GetPenalty());
    }
}
