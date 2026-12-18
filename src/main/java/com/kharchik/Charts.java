package com.kharchik;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Figma "Cash flow" bar chart and "Spending breakdown" donut chart. */
final class Charts {
    private static final String[] DONUT_COLORS = {
            "#315b43", "#9aaf70", "#d7ad64", "#c97759",
            "#8e73a0", "#69a0a4", "#7389b2", "#b0b9a9"
    };

    static VBox cashFlowCard(List<XYChart.Data<String, Number>> income,
            List<XYChart.Data<String, Number>> expense, boolean showIncome) {
        Label title = new Label(showIncome ? "Cash flow" : "Spending trend");
        title.getStyleClass().add("card-title");
        Label detail = new Label(showIncome
                ? "Income and expenses over the last six months"
                : "Expenses over the last six months");
        detail.getStyleClass().add("muted");

        HBox legend = new HBox(14);
        legend.setAlignment(Pos.CENTER_RIGHT);
        if (showIncome)
            legend.getChildren().add(legendDot("#315b43", "Income"));
        legend.getChildren().add(legendDot("#a6b983", "Expenses"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox head = new HBox(12, new VBox(3, title, detail), spacer, legend);
        head.setAlignment(Pos.TOP_LEFT);

        double max = 10000;
        for (int i = 0; i < expense.size(); i++) {
            max = Math.max(max, expense.get(i).getYValue().doubleValue());
            if (showIncome)
                max = Math.max(max, income.get(i).getYValue().doubleValue());
        }
        double top = Math.ceil(max / 10000.0) * 10000.0;

        // Y-axis matching Figma decimal formatting (e.g. ₹60k, ₹45k, ₹30k, ₹15k, ₹0)
        VBox yAxis = new VBox();
        yAxis.setPrefWidth(48);
        yAxis.setMinWidth(48);
        yAxis.setPrefHeight(156);
        yAxis.setAlignment(Pos.TOP_RIGHT);
        double[] ticks = { 1.0, 0.75, 0.5, 0.25, 0.0 };
        for (int i = 0; i < ticks.length; i++) {
            Label l = new Label(formatTick(top, ticks[i]));
            l.getStyleClass().add("chart-tick");
            yAxis.getChildren().add(l);
            if (i < ticks.length - 1) {
                Region g = new Region();
                VBox.setVgrow(g, Priority.ALWAYS);
                yAxis.getChildren().add(g);
            }
        }

        // Dashed gridlines behind bars
        VBox grid = new VBox();
        grid.setMouseTransparent(true);
        grid.setPrefHeight(140);
        grid.setMaxHeight(140);
        grid.setPadding(new Insets(8, 0, 0, 0));
        for (int i = 0; i < 5; i++) {
            Region line = new Region();
            line.getStyleClass().add("dashed-grid-line");
            grid.getChildren().add(line);
            if (i < 4) {
                Region g = new Region();
                VBox.setVgrow(g, Priority.ALWAYS);
                grid.getChildren().add(g);
            }
        }

        // Six-month bars
        HBox row = new HBox(8);
        row.setPadding(new Insets(8, 0, 0, 0));
        for (int i = 0; i < expense.size(); i++) {
            double in = income.get(i).getYValue().doubleValue();
            double out = expense.get(i).getYValue().doubleValue();
            HBox bars = new HBox(4);
            bars.setAlignment(Pos.BOTTOM_CENTER);
            bars.setFillHeight(false);
            bars.setMinHeight(140);
            bars.setPrefHeight(140);
            if (showIncome)
                bars.getChildren().add(bar(in, top, "bar-income", 20));
            bars.getChildren().add(bar(out, top, "bar-expense", showIncome ? 20 : 28));

            Label name = new Label(expense.get(i).getXValue());
            name.getStyleClass().add(i == expense.size() - 1 ? "chart-month-active" : "chart-month");

            VBox cell = new VBox(8, bars, name);
            cell.setAlignment(Pos.CENTER);
            HBox.setHgrow(cell, Priority.ALWAYS);
            cell.setMaxWidth(Double.MAX_VALUE);
            String tip = String.format("Spent ₹%,.0f", out);
            Tooltip.install(cell, new Tooltip(showIncome ? String.format("Income ₹%,.0f%n", in) + tip : tip));
            row.getChildren().add(cell);
        }

        StackPane plot = new StackPane(grid, row);
        plot.setAlignment(Pos.TOP_CENTER);
        HBox.setHgrow(plot, Priority.ALWAYS);

        HBox chartArea = new HBox(12, yAxis, plot);
        chartArea.setAlignment(Pos.TOP_LEFT);

        VBox card = new VBox(20, head, chartArea);
        card.getStyleClass().add("card");
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    static VBox spendingCard(Map<String, Double> byCat, String formattedTotal) {
        Label title = new Label("Spending breakdown");
        title.getStyleClass().add("card-title");
        Label detail = new Label("Where your money went this month");
        detail.getStyleClass().add("muted");

        var sorted = byCat.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .toList();
        double total = sorted.stream().mapToDouble(Map.Entry::getValue).sum();

        Canvas canvas = new Canvas(136, 136);
        GraphicsContext g = canvas.getGraphicsContext2D();
        if (total <= 0) {
            g.setStroke(Color.web("#90a095", 0.25));
            g.setLineWidth(14);
            g.strokeOval(12, 12, 112, 112);
        } else {
            double start = 90;
            for (int i = 0; i < sorted.size(); i++) {
                double sweep = -(sorted.get(i).getValue() / total) * 360.0;
                g.setStroke(Color.web(DONUT_COLORS[i % DONUT_COLORS.length]));
                g.setLineWidth(14);
                g.strokeArc(12, 12, 112, 112, start, sweep, ArcType.OPEN);
                start += sweep;
            }
        }

        Label centerCap = new Label("Total spent");
        centerCap.getStyleClass().add("donut-cap");
        Label centerVal = new Label(formattedTotal);
        centerVal.getStyleClass().add("donut-total");
        VBox center = new VBox(2, centerCap, centerVal);
        center.setAlignment(Pos.CENTER);

        StackPane donut = new StackPane(canvas, center);
        donut.setMinSize(136, 136);
        donut.setMaxSize(136, 136);

        VBox list = new VBox(9);
        list.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(list, Priority.ALWAYS);
        if (sorted.isEmpty()) {
            Label none = new Label("No expenses this month.");
            none.getStyleClass().add("muted");
            list.getChildren().add(none);
        } else {
            for (int i = 0; i < sorted.size(); i++) {
                var e = sorted.get(i);
                Circle dot = new Circle(5, Color.web(DONUT_COLORS[i % DONUT_COLORS.length]));
                Label name = new Label(e.getKey());
                name.getStyleClass().add("muted");
                Region sp = new Region();
                HBox.setHgrow(sp, Priority.ALWAYS);
                Label pct = new Label(Math.round(e.getValue() / total * 100) + "%");
                pct.getStyleClass().add("row-note");
                HBox item = new HBox(10, dot, name, sp, pct);
                item.setAlignment(Pos.CENTER_LEFT);
                list.getChildren().add(item);
            }
        }

        HBox body = new HBox(24, donut, list);
        body.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(18, new VBox(3, title, detail), body);
        card.getStyleClass().add("card");
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static String formatTick(double top, double r) {
        if (r == 0)
            return "₹0";
        double k = Math.round((top * r / 1000.0) * 100.0) / 100.0;
        String num = String.format(Locale.ROOT, "%.2f", k).replaceAll("\\.?0+$", "");
        return "₹" + num + "k";
    }

    private static HBox legendDot(String hex, String text) {
        Circle dot = new Circle(5, Color.web(hex));
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        HBox h = new HBox(6, dot, l);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Region bar(double val, double top, String style, double width) {
        Region r = new Region();
        double h = val <= 0 ? 0 : Math.max(2, (val / top) * 140.0);
        r.setMinSize(width, h);
        r.setPrefSize(width, h);
        r.setMaxSize(width, h);
        r.getStyleClass().add(style);
        return r;
    }
}