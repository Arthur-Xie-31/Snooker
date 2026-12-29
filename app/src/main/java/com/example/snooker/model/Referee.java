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

    private void onFoul(int penalty) {
        claim = "Foul.";
        int breakPoints = playerHolder.GetCurrentPlayer().GetBreak();
        if (breakPoints > 0) {
            claim += playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        }
        playerHolder.switchTurnToDecide();
        playerHolder.GetCurrentPlayer().onOpponentFoul(penalty);
        claim += playerHolder.GetCurrentPlayer().GetName() + ", " + penalty + ".";
    }

    private void onFoulAndMiss(int penalty) {
        claim = "Foul and miss.";
        int breakPoints = playerHolder.GetCurrentPlayer().GetBreak();
        if (breakPoints > 0) {
            claim += playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        }
        playerHolder.switchTurnToDecide();
        playerHolder.GetCurrentPlayer().onOpponentFoul(penalty);
        claim += playerHolder.GetCurrentPlayer().GetName() + ", " + penalty + ".";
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
                onFoulAndMiss(shotResult.GetPenalty());
            } else {
                onFoul(shotResult.GetPenalty());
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

    public void onFrameEnd() {
        claim = playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        closeTheFrame();
    }

    private void closeTheFrame() {
        Player winner = playerHolder.GetFrameLeader();
        playerHolder.CloseTheFrame();
        claim += winner.GetName() + " won the frame";
        if (IsMatchOver()) {
            claim += " and match.";
        } else {
            claim += ".";
        }
        currentFrame++;
    }

    public void onFrameConceded() {
        claim = "Frame conceded.";
        closeTheFrame();
    }

    public int GetCurrentFrame() {
        return currentFrame;
    }

    public boolean IsMatchOver() {
        return playerHolder.GetMatchLeader().GetFrameWon() > (frameNum / 2);
    }

    public void draw(@NonNull Canvas canvas) {
        Paint textPaint = new Paint();
        textPaint.setColor(Color.BLACK);
        textPaint.setTextSize(50);
        textPaint.setStyle(Paint.Style.FILL);
        String frameText = "(" + frameNum + ")";
        canvas.drawText(frameText, Table.WIDTH * GetScale() / 2 - 30, Table.LENGTH * GetScale() + 60, textPaint);
        canvas.drawText(claim, 40, Table.LENGTH * GetScale() + 160, textPaint);
    }
}