package com.kharchik;

import javafx.animation.*;
import javafx.collections.ListChangeListener;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalTime;
import java.util.prefs.Preferences;

/** Auto, Light or Dark. Auto is dark from 6 pm to 6 am. */
final class Theme {
    private static final Preferences PREFS = Preferences.userNodeForPackage(Theme.class);
    private static final String DARK = Theme.class.getResource("/dark.css").toExternalForm();

    static void install(StackPane shell) {
        Window.getWindows().addListener((ListChangeListener<Window>) change -> applyAll());
        Timeline clock = new Timeline(new KeyFrame(Duration.minutes(1), e -> applyAll()));
        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
        applyAll();
    }

    static String getMode() {
        return PREFS.get("theme", "Auto");
    }

    static void setMode(String mode) {
        PREFS.put("theme", mode);
        applyAll();
    }

    static void applyAll() {
        String mode = getMode();
        int hour = LocalTime.now().getHour();
        boolean dark = mode.equals("Dark") || (mode.equals("Auto") && (hour >= 18 || hour < 6));
        for (Window w : Window.getWindows()) {
            if (!(w instanceof Stage) || w.getScene() == null)
                continue;
            var sheets = w.getScene().getRoot().getStylesheets();
            if (!dark)
                sheets.remove(DARK);
            else if (!sheets.contains(DARK))
                sheets.add(DARK);
        }
    }
}