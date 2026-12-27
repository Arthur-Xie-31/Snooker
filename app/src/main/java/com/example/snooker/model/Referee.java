package com.example.snooker.model;

import static com.example.snooker.GameView.GetScale;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import androidx.annotation.NonNull;

import com.example.snooker.util.ShotResult;

public class Referee {
    private String claim = "";
    @NonNull
    private final PlayerHolder playerHolder;
    private final int frameNum;
    private int currentFrame = 1;

    public Referee(int frameNum, @NonNull PlayerHolder playerHolder) {
        this.frameNum = frameNum;
        this.playerHolder = playerHolder;
    }

    public void onFrameStart() {
        claim = "Frame " + currentFrame + ", " + playerHolder.GetCurrentPlayer().GetName() + " to break.";
        playerHolder.GetCurrentPlayer().onPlacingCueBallInDArea();
    }

    private void onFoul(boolean isCueBallInHand) {
        claim = "Foul.";
        int breakPoints = playerHolder.GetCurrentPlayer().GetBreak();
        if (breakPoints > 0) {
            claim += playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        }
        if (isCueBallInHand) {
            playerHolder.switchTurnToPotFromDArea();
        } else {
            playerHolder.switchTurnToPot();
        }
        // TODO: Handle penalty larger than 4
        playerHolder.GetCurrentPlayer().onOpponentFoul(4);
        claim += playerHolder.GetCurrentPlayer().GetName() + ", 4.";
    }

    private void onFoulAndMiss() {
        claim = "Foul and miss.";
        int breakPoints = playerHolder.GetCurrentPlayer().GetBreak();
        if (breakPoints > 0) {
            claim += playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        }
        playerHolder.switchTurnToDecide();
        // TODO: Handle penalty larger than 4
        playerHolder.GetCurrentPlayer().onOpponentFoul(4);
        claim += playerHolder.GetCurrentPlayer().GetName() + ", 4.";
    }

    private void onSucceedPot(int point) {
        claim = playerHolder.GetCurrentPlayer().AddBreak(point) + ".";
    }

    private void onFailedPot() {
        claim = playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        playerHolder.switchTurnToPot();
    }

    private void onTouchingBall() {
        claim += " Touching ball.";
    }

    private void onFreeBall() {
        claim += " Free ball.";
    }
    
    public void ClaimPot(ShotResult shotResult) {
        if (shotResult.IsFoul()) {
            // 4.1 claim foul
            if (shotResult.HasState(ShotResult.ShotState.FOUL_AND_MISS)) {
                onFoulAndMiss();
            } else if (shotResult.HasState(ShotResult.ShotState.CUE_BALL_FOUL)) {
                onFoul(true);
            } else{
                onFoul(false);
            }

            // 4.2 claim free ball
            if (shotResult.HasState(ShotResult.ShotState.FREE_BALL)) {
                onFreeBall();
            }
        } else {
            // 4.3 claim valid pot
            if (shotResult.GetShotScore() > 0) {
                onSucceedPot(shotResult.GetShotScore());
            } else {
                onFailedPot();
            }
        }
        // 4.4 claim touching ball
        if (shotResult.HasState(ShotResult.ShotState.TOUCHING_BALL)) {
            onTouchingBall();
        }
    }

    public void onWin() {
        // TODO: determine the frame winner
        playerHolder.GetCurrentPlayer().onWin();
        claim = playerHolder.GetCurrentPlayer().GetName() + " won the frame";
        if (playerHolder.GetCurrentPlayer().GetFrameWon() > (frameNum / 2)) {
            claim += " and match.";
        } else {
            claim += ".";
        }
        currentFrame++;
    }

    public void draw(@NonNull Canvas canvas) {
        Paint textPaint = new Paint();
        textPaint.setColor(Color.BLACK);
        textPaint.setTextSize(50);
        textPaint.setStyle(Paint.Style.FILL);
        String frameText = "| (" + frameNum + ") |";
        canvas.drawText(frameText, Table.WIDTH * GetScale() / 2 - 60, Table.LENGTH * GetScale() + 60, textPaint);
        canvas.drawText(claim, 40, Table.LENGTH * GetScale() + 160, textPaint);
    }
}