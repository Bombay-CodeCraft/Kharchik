package com.kharchik;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.util.Duration;

/** Slides pages when the tab changes and eases mouse-wheel scrolling. */
final class Motion {
    private static final Interpolator OUT = Interpolator.SPLINE(0.16, 1, 0.3, 1);
    private static int current = 0;

    static void attach(StackPane shell) {
        shell.addEventFilter(ActionEvent.ACTION, e -> {
            if (e.getTarget() instanceof ToggleButton tab && tab.getStyleClass().contains("pill-tab")) {
                int next = tab.getParent().getChildrenUnmodifiable().indexOf(tab);
                if (next == current)
                    return;
                double from = next > current ? 140 : -140;
                current = next;
                // run after the tab's own handler has swapped the page
                Platform.runLater(() -> slide(((VBox) shell.lookup(".content-wrap")).getChildren().get(1), from));
            }
        });
        shell.addEventFilter(ScrollEvent.SCROLL, Motion::scroll);
    }

    private static void slide(Node page, double from) {
        TranslateTransition move = new TranslateTransition(Duration.millis(450), page);
        move.setFromX(from);
        move.setToX(0);
        move.setInterpolator(OUT);
        FadeTransition fade = new FadeTransition(Duration.millis(300), page);
        fade.setFromValue(0);
        fade.setToValue(1);
        new ParallelTransition(move, fade).play();
    }

    private static void scroll(ScrollEvent e) {
        if (e.getDeltaY() == 0 || !(e.getTarget() instanceof Node n))
            return;
        while (n != null && !(n instanceof ScrollPane)) {
            if (n instanceof TableView || n instanceof ListView)
                return; // these scroll themselves
            n = n.getParent();
        }
        if (!(n instanceof ScrollPane sp))
            return;
        double range = sp.getContent().getBoundsInLocal().getHeight() - sp.getViewportBounds().getHeight();
        if (range <= 0)
            return;

        Timeline old = (Timeline) sp.getProperties().get("glide");
        boolean moving = old != null && old.getStatus() == Animation.Status.RUNNING;
        double start = moving ? (double) sp.getProperties().get("goal") : sp.getVvalue();
        double goal = Math.max(0, Math.min(1, start - e.getDeltaY() * 1.8 / range));
        if (moving)
            old.stop();

        Timeline glide = new Timeline(
                new KeyFrame(Duration.millis(350), new KeyValue(sp.vvalueProperty(), goal, OUT)));
        sp.getProperties().put("glide", glide);
        sp.getProperties().put("goal", goal);
        glide.play();
        e.consume();
    }
}