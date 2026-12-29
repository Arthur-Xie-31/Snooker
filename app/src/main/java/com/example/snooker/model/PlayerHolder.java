package com.example.snooker.model;

import static com.example.snooker.GameView.GetScale;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import androidx.annotation.NonNull;

import com.example.snooker.GameView;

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
        Paint textPaint = new Paint();
        textPaint.setColor(Color.BLACK);
        textPaint.setTextSize(50);
        textPaint.setStyle(Paint.Style.FILL);
        float x = (currentPlayer == leftPlayer ? 10 : Table.WIDTH * GameView.GetScale() - 30);
        canvas.drawText("*", x, Table.LENGTH * GetScale() + 60, textPaint);
        String text = "| " + leftPlayer.GetFrameWon();
        canvas.drawText(text, Table.WIDTH * GetScale() / 2 - 100, Table.LENGTH * GetScale() + 60, textPaint);
        text = rightPlayer.GetFrameWon() + " |";
        canvas.drawText(text, Table.WIDTH * GetScale() / 2 + 50, Table.LENGTH * GetScale() + 60, textPaint);
    }

    public int GetAhead() {
        return Math.abs(leftPlayer.GetPoints() - rightPlayer.GetPoints());
    }

    public boolean isCurrentPlayerFrameLeader() {
        if (currentPlayer == leftPlayer) {
            return leftPlayer.GetPoints() > rightPlayer.GetPoints();
        } else {
            return rightPlayer.GetPoints() > leftPlayer.GetPoints();
        }
    }

    public final Player GetFrameLeader() {
        return leftPlayer.GetPoints() > rightPlayer.GetPoints() ? leftPlayer : rightPlayer;
    }

    public void CloseTheFrame() {
        // Since we will reset frame score to 0 in Player.onFrameOver()
        // We need to compare the frame score to decide winner before calling onFrameOver()
        int left = leftPlayer.GetPoints();
        int right = rightPlayer.GetPoints();
        leftPlayer.onFrameOver(left > right);
        rightPlayer.onFrameOver(right > left);
    }

    public void SetCurrentPlayer(boolean isLeft) {
        currentPlayer = isLeft ? leftPlayer : rightPlayer;
    }
}
