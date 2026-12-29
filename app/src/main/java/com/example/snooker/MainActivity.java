package com.example.snooker;

import android.annotation.SuppressLint;
import android.content.Intent;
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
    public static final String EXTRA_LEFT_PLAYER_NAME = "leftPlayerName";
    public static final String EXTRA_RIGHT_PLAYER_NAME = "rightPlayerName";
    public static final String EXTRA_FRAME_COUNT = "totalFrames";

    private GameController gameController;
    private GameView gameView;
    private Button bottomRightButton;

    // Loop Controlling
    private long lastTime;
    private boolean isGameRunning = true;
    private boolean isReturningHome = false;
    private final Handler gameLoopHandler = new Handler(Looper.getMainLooper());

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        gameView = findViewById(R.id.gameView);
        bottomRightButton = findViewById(R.id.concedeButton);

        // Create game controller
        Intent intent = getIntent();
        String leftPlayerName = intent.getStringExtra(EXTRA_LEFT_PLAYER_NAME);
        String rightPlayerName = intent.getStringExtra(EXTRA_RIGHT_PLAYER_NAME);
        int totalFrames = intent.getIntExtra(EXTRA_FRAME_COUNT, 1);
        if (leftPlayerName == null || leftPlayerName.trim().isEmpty()) {
            leftPlayerName = "Player 1";
        }
        if (rightPlayerName == null || rightPlayerName.trim().isEmpty()) {
            rightPlayerName = "Player 2";
        }
        if (totalFrames <= 0) {
            totalFrames = 1;
        }
        gameController = new GameController(gameView, leftPlayerName, rightPlayerName, totalFrames);

        // Ask the player to decide when their opponent foul
        gameController.SetFoulListener(this::showFoulDialog);

        // set handler for screen touch event
        gameView.setOnTouchListener((v, event) -> {
            // Convert screen coordinates to world coordinates
            float worldX = event.getX() / GameView.GetScale();
            float worldY = event.getY() / GameView.GetScale();
            Vec2 touchPoint = new Vec2(worldX, worldY);
            return gameController.HandleTouchEvent(touchPoint,
                    event.getAction() == MotionEvent.ACTION_UP);
        });

        // Set bottom-right button action
        bottomRightButton.setOnClickListener(v -> {
            if (gameController.isMatchOver()) {
                returnToHome();
            } else if (gameController.isCurrentPlayerAllowedToConcede()) {
                gameController.ConcedeFrame();
            } else if (gameController.isCurrentFrameOver()) {
                gameController.StartNewFrame();
            }
        });

        // Only show bottom-right button under specific circumstances
        gameController.SetGameStateChangeListener(state -> {
            switch (state) {
                case FRAME_OVER:
                    bottomRightButton.setText("Next frame");
                    bottomRightButton.setVisibility(View.VISIBLE);
                    break;
                case ALLOW_CONCEDE_FRAME:
                    bottomRightButton.setText("Concede frame");
                    bottomRightButton.setVisibility(View.VISIBLE);
                    break;
                case IN_GAME:
                    bottomRightButton.setVisibility(View.GONE);
                    break;
                case MATCH_OVER:
                    bottomRightButton.setText("Back to home");
                    bottomRightButton.setVisibility(View.VISIBLE);
                    break;
            }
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

    private void returnToHome() {
        if (isReturningHome) return;
        isReturningHome = true;
        isGameRunning = false;
        gameLoopHandler.removeCallbacksAndMessages(null);
        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}