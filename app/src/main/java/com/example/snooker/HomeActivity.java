package com.example.snooker;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class HomeActivity extends AppCompatActivity {
    private static final String[] FRAME_OPTIONS = {
            "1", "3", "5", "7", "9", "11", "17", "19", "25", "33", "35"
    };
    private static final int[] FRAME_VALUES = {
            1, 3, 5, 7, 9, 11, 17, 19, 25, 33, 35
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        findViewById(R.id.startGameButton).setOnClickListener(v -> showGameSetupDialog());
    }

    private void showGameSetupDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_game_setup, null);
        EditText player1Name = view.findViewById(R.id.player1Name);
        EditText player2Name = view.findViewById(R.id.player2Name);
        Spinner frameSpinner = view.findViewById(R.id.frameSpinner);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, FRAME_OPTIONS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        frameSpinner.setAdapter(adapter);
        frameSpinner.setSelection(1); // Default to 3 frames

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Game Setup")
                .setView(view)
                .setPositiveButton("Start", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name1 = player1Name.getText().toString().trim();
                    String name2 = player2Name.getText().toString().trim();
                    if (name1.isEmpty() || name2.isEmpty()) {
                        Toast.makeText(this, "Please enter both player names",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    int frameCount = FRAME_VALUES[frameSpinner.getSelectedItemPosition()];
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.putExtra(MainActivity.EXTRA_LEFT_PLAYER_NAME, name1);
                    intent.putExtra(MainActivity.EXTRA_RIGHT_PLAYER_NAME, name2);
                    intent.putExtra(MainActivity.EXTRA_FRAME_COUNT, frameCount);
                    dialog.dismiss();
                    startActivity(intent);
                }));
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setGravity(Gravity.CENTER);
        }
    }
}
