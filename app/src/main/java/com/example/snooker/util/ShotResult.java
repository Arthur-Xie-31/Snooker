package com.example.snooker.util;

/**
 * A POJO java Class
 */
public class ShotResult {
    public enum ShotState {
        FOUL,
        FOUL_AND_MISS,
        CUE_BALL_FOUL,
        TOUCHING_BALL,
        FREE_BALL
    }

    private int states = 0;
    private int shotScore = 0;
    private int penalty = 0;

    public ShotResult() {}

    public void AddState(ShotState state) {
        states |= 1 << state.ordinal();
    }

    public boolean HasState(ShotState state) {
        return (states & (1 << state.ordinal())) != 0;
    }

    public boolean IsFoul() {
        return HasState(ShotState.FOUL)
                || HasState(ShotState.FOUL_AND_MISS)
                || HasState(ShotState.CUE_BALL_FOUL);
    }

    public void AddScore(int score) {
        shotScore += score;
    }

    public int GetShotScore() {
        return shotScore;
    }

    public void AddPenalty(int penalty) {
        penalty = Math.max(penalty, 4);
        if (penalty > this.penalty) {
            this.penalty = penalty;
        }
    }

    public int GetPenalty() {
        return penalty;
    }
}
