package com.example.snooker.model;

import static com.example.snooker.GameView.GetScale;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import androidx.annotation.NonNull;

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

    public void onFoul(boolean isCueBallInHand) {
        claim = "Foul.";
        playerHolder.GetCurrentPlayer().onFoul(isCueBallInHand);
    }

    public void onFoulAndMiss() {
        claim = "Foul and miss.";
        playerHolder.GetCurrentPlayer().onFoulAndMiss();
    }

    public void onSucceedPot(int point) {
        claim = playerHolder.GetCurrentPlayer().AddBreak(point) + ".";
    }

    public void onFailedPot() {
        claim = playerHolder.GetCurrentPlayer().GetName() + ", " + playerHolder.GetCurrentPlayer().GetBreak() + ".";
        playerHolder.GetCurrentPlayer().onNoBallPotted();
    }

    public void onTouchingBall() {
        claim += " Touching ball.";
    }

    public void onFreeBall() {
        claim += " Free ball.";
    }

    public void onWin() {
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
        canvas.drawText(claim, 40, Table.LENGTH * GetScale() + 160, textPaint);
    }
}