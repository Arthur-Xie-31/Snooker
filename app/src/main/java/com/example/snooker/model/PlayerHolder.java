package com.example.snooker.model;

import androidx.annotation.NonNull;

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

    public void switchTurn() {
        if (currentPlayer == leftPlayer) {
            currentPlayer = rightPlayer;
        } else {
            currentPlayer = leftPlayer;
        }
    }

    public Player GetCurrentPlayer() {
        return currentPlayer;
    }
}
