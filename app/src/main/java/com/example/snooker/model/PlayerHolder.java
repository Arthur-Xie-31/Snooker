package com.example.snooker.model;

import android.graphics.Canvas;

import androidx.annotation.NonNull;

import java.util.Set;

public class PlayerHolder {
    @NonNull
    private final Player leftPlayer;
    @NonNull
    private final Player rightPlayer;
    private Player currentPlayer;

    public PlayerHolder(@NonNull Player left, @NonNull Player right) {
        this.leftPlayer = left;
        this.rightPlayer = right;
        currentPlayer = leftPlayer;
    }

    private void switchTurn() {
        currentPlayer.onBreakOver();
        if (currentPlayer == leftPlayer) {
            currentPlayer = rightPlayer;
        } else {
            currentPlayer = leftPlayer;
        }
    }

    public void switchTurnToPot() {
        switchTurn();
        currentPlayer.onBreakStart();
    }

    public void switchTurnToDecide() {
        switchTurn();
        currentPlayer.onDecide();
    }

    public void switchTurnToPotFromDArea() {
        switchTurn();
        currentPlayer.onPlacingCueBallInDArea();
    }

    public Player GetCurrentPlayer() {
        return currentPlayer;
    }

    public void draw(@NonNull Canvas canvas, final Set<Ball> allBalls, final Table table) {
        leftPlayer.draw(canvas, allBalls, table);
        rightPlayer.draw(canvas, allBalls, table);
    }
}
