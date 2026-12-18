package com.kharchik;

import javafx.animation.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * A small bar at the bottom: "Entry deleted - Undo". Also answers Ctrl/Cmd+Z.
 */
final class UndoBar {
    private static StackPane shell;
    private static HBox current;
    private static Runnable pending;
    private static PauseTransition timer;

    static void install(StackPane s) {
        shell = s;
        s.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            boolean typing = s.getScene().getFocusOwner() instanceof TextInputControl;
            if (e.getCode() == KeyCode.Z && e.isShortcutDown() && !e.isShiftDown() && !typing && pending != null) {
                undo();
                e.consume();
            }
        });
    }

    static void offer(String message, Runnable undoAction) {
        dismiss();
        pending = undoAction;
        Label text = new Label(message);
        text.getStyleClass().add("undo-text");
        Button button = new Button("Undo");
        button.getStyleClass().add("undo-btn");
        button.setOnAction(e -> undo());
        current = new HBox(16, text, button);
        current.setAlignment(Pos.CENTER);
        current.getStyleClass().add("undo-bar");
        current.setMaxSize(Region_USE_PREF, Region_USE_PREF);
        StackPane.setAlignment(current, Pos.BOTTOM_CENTER);
        StackPane.setMargin(current, new Insets(0, 0, 28, 0));
        shell.getChildren().add(current);

        TranslateTransition in = new TranslateTransition(Duration.millis(350), current);
        in.setFromY(80);
        in.setToY(0);
        in.setInterpolator(Interpolator.SPLINE(0.16, 1, 0.3, 1));
        in.play();

        timer = new PauseTransition(Duration.seconds(8));
        timer.setOnFinished(e -> dismiss());
        timer.play();
    }

    private static final double Region_USE_PREF = javafx.scene.layout.Region.USE_PREF_SIZE;

    private static void undo() {
        Runnable r = pending;
        dismiss();
        if (r != null)
            r.run();
    }

    private static void dismiss() {
        pending = null;
        if (timer != null)
            timer.stop();
        if (current != null)
            shell.getChildren().remove(current);
        current = null;
    }
}