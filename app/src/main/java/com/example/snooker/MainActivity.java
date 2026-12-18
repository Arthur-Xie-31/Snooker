package com.example.snooker;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.jbox2d.common.Vec2;

public class MainActivity extends AppCompatActivity {
    private GameController gameController;
    private GameView gameView;

    // Loop Controlling
    private long lastTime;
    private boolean isGameRunning = true;
    private final Handler gameLoopHandler = new Handler(Looper.getMainLooper());

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        gameView = findViewById(R.id.gameView);
        gameController = new GameController(gameView);
        // Ask the player whether to retake a foul-and-miss shot
        gameController.SetFoulAndMissListener(this::showFoulAndMissDialog);
        // set controller to touch event
        gameView.setOnTouchListener((v, event) -> {
            // Convert screen coordinates to world coordinates
            float worldX = event.getX() / GameView.GetScale();
            float worldY = event.getY() / GameView.GetScale();
            Vec2 touchPoint = new Vec2(worldX, worldY);
            return gameController.HandleTouchEvent(touchPoint,
                    event.getAction() == MotionEvent.ACTION_UP);
        });
        startGameLoop();
    }

    private void startGameLoop() {
        lastTime = System.nanoTime();

        gameLoopHandler.post(new Runnable() {
            @Override
            public void run() {
                if (isGameRunning) {
                    updateGame();
                    gameLoopHandler.postDelayed(this, 25);
                }
            }
        });
    }

    private void updateGame() {
        // Calculate the delta time
        long now = System.nanoTime();
        float deltaTime = (now - lastTime) / 1_000_000_000.0f;
        lastTime = now;

        // To avoid jump
        if (deltaTime > 0.05f) deltaTime = 0.05f;

        // Play one step
        gameController.updatePhysics(deltaTime);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isGameRunning = false;
        gameLoopHandler.removeCallbacksAndMessages(null);
    }

    private void showFoulAndMissDialog(boolean isFreeBall) {
        if (isFinishing() || isDestroyed()) return;
        CharSequence[] options = isFreeBall ?
                new CharSequence[]{
                "Retake shot from original position",
                "Continue from current position",
                "Continue playing with free ball"
        }
                : new CharSequence[]{
                "Retake shot from original position",
                "Continue from current position"
        };
        // TODO: Better UI
        new AlertDialog.Builder(this)
                .setTitle("Foul and miss")
                .setCancelable(false)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        gameController.RetakeShot();
                    } else if (which == 1) {
                        gameController.ContinueShot();
                    } else {
                        gameController.ContinueShotWithFreeBall();
                    }
                })
                .show();
    }
}