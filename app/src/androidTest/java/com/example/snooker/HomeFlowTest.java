package com.example.snooker;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.example.snooker.model.Player;
import com.example.snooker.model.PlayerHolder;
import com.example.snooker.model.Referee;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;

@RunWith(AndroidJUnit4.class)
public class HomeFlowTest {

    @Test
    public void homePageOpensSetupDialogAndValidatesNames() {
        try (ActivityScenario<HomeActivity> ignored =
                     ActivityScenario.launch(HomeActivity.class)) {
            onView(withId(R.id.startGameButton))
                    .check(matches(allOf(isDisplayed(), withText("Start Game"))));
            onView(withId(R.id.startGameButton)).perform(click());

            onView(withId(R.id.player1Name)).check(matches(isDisplayed()));
            onView(withId(R.id.player2Name)).check(matches(isDisplayed()));
            onView(withId(R.id.frameSpinner)).check(matches(isDisplayed()));

            // Empty names should keep the dialog open.
            onView(withText("Start")).perform(click());
            onView(withId(R.id.player1Name)).check(matches(isDisplayed()));
            onView(withId(R.id.player2Name)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void homePageStartsGameWithEnteredNames() throws Exception {
        try (ActivityScenario<HomeActivity> ignored =
                     ActivityScenario.launch(HomeActivity.class)) {
            onView(withId(R.id.startGameButton)).perform(click());
            onView(withId(R.id.player1Name))
                    .perform(typeText("Alice"), closeSoftKeyboard());
            onView(withId(R.id.player2Name))
                    .perform(typeText("Bob"), closeSoftKeyboard());
            onView(withText("Start")).perform(click());

            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertTrue(getCurrentActivity() instanceof MainActivity);
        }
    }

    @Test
    public void mainActivityReadsPlayerNamesAndFrameCountFromIntent() throws Exception {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_LEFT_PLAYER_NAME, "Alice");
        intent.putExtra(MainActivity.EXTRA_RIGHT_PLAYER_NAME, "Bob");
        intent.putExtra(MainActivity.EXTRA_FRAME_COUNT, 7);

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                try {
                    GameController controller = get(activity, "gameController");
                    PlayerHolder holder = get(controller, "playerHolder");
                    Player left = get(holder, "leftPlayer");
                    Player right = get(holder, "rightPlayer");
                    Referee referee = get(controller, "referee");
                    assertEquals("Alice", left.GetName());
                    assertEquals("Bob", right.GetName());
                    assertEquals(7, getInt(referee, "frameNum"));
                    assertSame(left, holder.GetCurrentPlayer());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        }
    }

    @Test
    public void matchOverShowsBackToHomeButtonAndReturnsHome() throws Exception {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_LEFT_PLAYER_NAME, "Alice");
        intent.putExtra(MainActivity.EXTRA_RIGHT_PLAYER_NAME, "Bob");
        intent.putExtra(MainActivity.EXTRA_FRAME_COUNT, 1);

        ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent);
        try {
            scenario.onActivity(activity -> {
                try {
                    GameController controller = get(activity, "gameController");
                    PlayerHolder holder = get(controller, "playerHolder");
                    Player left = get(holder, "leftPlayer");
                    setInt(left, "score", 10);
                    Referee referee = get(controller, "referee");
                    referee.onFrameEnd();
                    Method notify = GameController.class.getDeclaredMethod("notifyGameStateChange");
                    notify.setAccessible(true);
                    notify.invoke(controller);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            onView(withId(R.id.concedeButton))
                    .check(matches(allOf(isDisplayed(), withText("Back to home"))));
            onView(withId(R.id.concedeButton)).perform(click());

            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            assertTrue(getCurrentActivity() instanceof HomeActivity);
        } finally {
            scenario.close();
        }
    }

    private static Activity getCurrentActivity() {
        final Activity[] current = new Activity[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Collection<Activity> resumed = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED);
            if (!resumed.isEmpty()) {
                current[0] = resumed.iterator().next();
            }
        });
        return current[0];
    }

    @SuppressWarnings("unchecked")
    private static <T> T get(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(object);
    }

    private static int getInt(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getInt(object);
    }

    private static void setInt(Object object, String name, int value) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setInt(object, value);
    }
}
