package com.kharchik;

import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

/**
 * Figma Daily Passbook hero: closing balance + month area chart + day slider.
 */
final class Passbook {
    static VBox header(List<Txn> txns, LocalDate selected, Consumer<LocalDate> pick) {
        LocalDate first = selected.withDayOfMonth(1);
        int days = selected.lengthOfMonth();
        double running = 0;
        for (Txn t : txns)
            if (t.date().isBefore(first))
                running += signed(t);

        double[] bal = new double[days];
        for (int i = 0; i < days; i++) {
            LocalDate d = first.plusDays(i);
            for (Txn t : txns)
                if (t.date().equals(d))
                    running += signed(t);
            bal[i] = running;
        }

        double closing = bal[selected.getDayOfMonth() - 1];
        Label cap = new Label("Closing balance · " + selected.format(DateTimeFormatter.ofPattern("d MMM")));
        cap.setGraphic(Icons.icon("book", 18));
        cap.setGraphicTextGap(8);
        cap.getStyleClass().add("wallet-label");

        Label big = new Label(money(closing));
        big.getStyleClass().add("big-balance");

        Label sub = new Label("Balances carry forward from earlier days.");

        VBox left = new VBox(6, cap, big, sub);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setMinWidth(320);

        // Right: area chart + slider
        Label explore = new Label("Explore " + selected.format(DateTimeFormatter.ofPattern("MMMM yyyy")));
        explore.setStyle("-fx-font-weight: bold;");

        Canvas c = new Canvas(460, 105);
        c.setManaged(false);
        c.setCursor(Cursor.HAND);
        Pane holder = new Pane(c);
        holder.setMinHeight(105);
        holder.setPrefHeight(105);
        c.widthProperty().bind(holder.widthProperty());

        double min = bal[0], max = bal[0];
        for (double v : bal) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        double lo = min, range = Math.max(1, max - min);
        int[] selIdx = { selected.getDayOfMonth() - 1 };

        Runnable paint = () -> {
            double w = c.getWidth(), h = c.getHeight();
            if (w <= 10)
                return;
            GraphicsContext g = c.getGraphicsContext2D();
            g.clearRect(0, 0, w, h);

            // Dashed gridlines
            g.setStroke(Color.web("#779582", 0.55));
            g.setLineWidth(1);
            g.setLineDashes(4, 5);
            for (double y : new double[] { 20, 55, 90 })
                g.strokeLine(0, y, w, y);
            g.setLineDashes((double[]) null);

            double[] xs = new double[days];
            double[] ys = new double[days];
            for (int i = 0; i < days; i++) {
                xs[i] = days == 1 ? 0 : (i * w / (days - 1));
                ys[i] = 92 - ((bal[i] - lo) / range) * 76;
            }

            // Area fill
            double[] polyX = new double[days + 2];
            double[] polyY = new double[days + 2];
            polyX[0] = 0;
            polyY[0] = h;
            System.arraycopy(xs, 0, polyX, 1, days);
            System.arraycopy(ys, 0, polyY, 1, days);
            polyX[days + 1] = w;
            polyY[days + 1] = h;
            g.setFill(Color.web("#b9cf91", 0.18));
            g.fillPolygon(polyX, polyY, days + 2);

            // Line
            g.setStroke(Color.web("#d4e7a4"));
            g.setLineWidth(2.5);
            g.strokePolyline(xs, ys, days);

            // Selected day vertical indicator + dot
            int cur = selIdx[0];
            g.setStroke(Color.web("#eaf3d7", 0.85));
            g.setLineWidth(1.2);
            g.setLineDashes(3, 3);
            g.strokeLine(xs[cur], ys[cur], xs[cur], h);
            g.setLineDashes((double[]) null);
            g.setFill(Color.web("#eaf3d7"));
            g.fillOval(xs[cur] - 5, ys[cur] - 5, 10, 10);
        };
        c.widthProperty().addListener(o -> paint.run());
        c.setOnMouseClicked(e -> {
            int idx = (int) Math.round(e.getX() / c.getWidth() * (days - 1));
            pick.accept(first.plusDays(Math.max(0, Math.min(days - 1, idx))));
        });

        Slider slider = new Slider(1, days, selected.getDayOfMonth());
        slider.setMajorTickUnit(1);
        slider.setBlockIncrement(1);
        boolean[] committed = { false };
        slider.valueProperty().addListener((o, oldV, newV) -> {
            int day = Math.max(1, Math.min(days, (int) Math.round(newV.doubleValue())));
            selIdx[0] = day - 1;
            cap.setText("Closing balance · " + first.plusDays(selIdx[0]).format(DateTimeFormatter.ofPattern("d MMM")));
            big.setText(money(bal[selIdx[0]]));
            paint.run();
            if (!slider.isValueChanging() && day != selected.getDayOfMonth() && !committed[0]) {
                committed[0] = true;
                pick.accept(first.plusDays(selIdx[0]));
            }
        });
        slider.valueChangingProperty().addListener((o, wasChanging, isChanging) -> {
            if (!isChanging && selIdx[0] != selected.getDayOfMonth() - 1 && !committed[0]) {
                committed[0] = true;
                pick.accept(first.plusDays(selIdx[0]));
            }
        });

        VBox right = new VBox(8, explore, holder, slider);
        HBox.setHgrow(right, Priority.ALWAYS);

        HBox row = new HBox(36, left, right);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(row);
        box.getStyleClass().add("passbook-head");
        return box;
    }

    private static double signed(Txn t) {
        return t.type().equals("INCOME") ? t.amount() : -t.amount();
    }

    private static String money(double v) {
        return (v < 0 ? "-₹" : "₹")
                + NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(Math.abs(v));
    }
}