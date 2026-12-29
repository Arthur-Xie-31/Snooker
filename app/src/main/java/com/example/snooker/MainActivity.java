package com.example.snooker;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.jbox2d.common.Vec2;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private GameController gameController;
    private GameView gameView;
    private Button concedeFrameButton;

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
        concedeFrameButton = findViewById(R.id.concedeButton);
        gameController = new GameController(gameView);
        // Ask the player whether to decide when their opponent foul
        gameController.SetFoulListener(this::showFoulDialog);
        // set controller to touch event
        gameView.setOnTouchListener((v, event) -> {
            // Convert screen coordinates to world coordinates
            float worldX = event.getX() / GameView.GetScale();
            float worldY = event.getY() / GameView.GetScale();
            Vec2 touchPoint = new Vec2(worldX, worldY);
            return gameController.HandleTouchEvent(touchPoint,
                    event.getAction() == MotionEvent.ACTION_UP);
        });
        // Set concede frame button action
        concedeFrameButton.setOnClickListener(v -> gameController.ConcedeFrame());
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

        // Determine if concede frame button should be shown
        int concedeVisibility = gameController.isCurrentPlayerAllowedToConcede()
                ? View.VISIBLE : View.GONE;
        if (concedeFrameButton.getVisibility() != concedeVisibility) {
            concedeFrameButton.setVisibility(concedeVisibility);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isGameRunning = false;
        gameLoopHandler.removeCallbacksAndMessages(null);
    }

    private void showFoulDialog(boolean isFoulAndMiss, boolean isFreeBall,
                                boolean isCueBallInHand, boolean isSnookersRequired) {
        if (isFinishing() || isDestroyed()) return;

        List<CharSequence> options = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        if (isFoulAndMiss && !isSnookersRequired) {
            options.add("Force Retake from original position");
            actions.add(() -> gameController.RetakeShot());
        }

        if (!isCueBallInHand) {
            options.add("Force opponent to continue potting");
            actions.add(() -> gameController.ContinuePot(true, false, false));
            options.add("Self to continue potting");
            actions.add(() -> gameController.ContinuePot(false, false, false));
        } else {
            options.add("Force opponent to continue potting from D-area");
            actions.add(() -> gameController.ContinuePot(true, true, false));
            options.add("Self to continue potting from D-area");
            actions.add(() -> gameController.ContinuePot(false, true, false));
        }

        if (isFreeBall) {
            if (isCueBallInHand) {
                options.add("Self to continue potting from D-area with free ball");
                actions.add(() -> gameController.ContinuePot(false, true, true));
            } else {
                options.add("Self to continue potting with free ball");
                actions.add(() -> gameController.ContinuePot(false, false, true));
            }
        }

        // TODO: Better UI
        new AlertDialog.Builder(this)
                .setTitle(isFoulAndMiss ? "Foul and miss" : "Foul")
                .setCancelable(false)
                .setItems(options.toArray(new CharSequence[0]),
                        (dialog, which) -> actions.get(which).run())
                .show();
    }
}