package com.kharchik;

import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/**
 * Engraved rupee coin drawn behind the balance card, clipped to the card edge.
 */
final class Engraving {
    static Node node() {
        Canvas c = new Canvas(300, 300);
        GraphicsContext g = c.getGraphicsContext2D();
        double cx = 163, cy = 148;

        // subtle dot grain inside the outer ring
        g.setFill(Color.web("#b6ce91", 0.20));
        for (double x = 36; x <= 288; x += 8) {
            for (double y = 22; y <= 274; y += 8) {
                double dx = x - 162, dy = y - 148;
                if (dx * dx + dy * dy <= 126 * 126)
                    g.fillOval(x, y, 1.4, 1.4);
            }
        }

        // orbital rings and ellipses
        g.setStroke(Color.web("#c8db9e", 0.34));
        g.setLineWidth(0.8);
        for (int r : new int[] { 75, 91, 110, 129, 147 })
            g.strokeOval(cx - r, cy - r, r * 2, r * 2);

        g.save();
        g.translate(cx, cy);
        g.rotate(-39);
        g.strokeOval(-142, -53, 284, 106);
        g.rotate(75);
        g.strokeOval(-141, -62, 282, 124);
        g.restore();

        // rotated rupee coin
        g.save();
        g.translate(cx, cy);
        g.rotate(-14);
        g.setLineWidth(1);
        g.setFill(Color.web("#466744"));
        g.setStroke(Color.web("#a2b676"));
        g.fillOval(-58, -56, 124, 124);
        g.strokeOval(-58, -56, 124, 124);

        g.setFill(Color.web("#aac17c"));
        g.setStroke(Color.web("#d4e4ac"));
        g.fillOval(-64, -62, 124, 124);
        g.strokeOval(-64, -62, 124, 124);

        g.setFill(Color.web("#90ac67"));
        g.setStroke(Color.web("#e0ebb8"));
        g.setLineWidth(2);
        g.setLineDashes(1, 3);
        g.fillOval(-55, -53, 106, 106);
        g.strokeOval(-55, -53, 106, 106);
        g.setLineDashes((double[]) null);

        g.setLineWidth(1);
        g.setStroke(Color.web("#546e42"));
        g.strokeOval(-48, -46, 92, 92);

        g.setFill(Color.web("#263e2b"));
        g.setFont(Font.font("Georgia", 65));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText("₹", -2, 21);
        g.restore();

        // sparkles and dots
        g.setFill(Color.web("#deebad"));
        sparkle(g, 61, 82, 12);
        sparkle(g, 243, 201, 8);
        g.fillOval(229.5, 73.5, 5, 5);
        g.fillOval(72.5, 205.5, 5, 5);

        c.setManaged(false);
        c.setMouseTransparent(true);

        Pane holder = new Pane(c);
        holder.setMouseTransparent(true);
        holder.setMinSize(0, 0);
        Runnable place = () -> {
            c.setLayoutX(holder.getWidth() - 270);
            c.setLayoutY((holder.getHeight() - 300) / 2.0 + 16);
        };
        holder.widthProperty().addListener(o -> place.run());
        holder.heightProperty().addListener(o -> place.run());
        return holder;
    }

    private static void sparkle(GraphicsContext g, double cx, double cy, double r) {
        g.beginPath();
        g.moveTo(cx, cy - r);
        g.quadraticCurveTo(cx, cy, cx + r, cy);
        g.quadraticCurveTo(cx, cy, cx, cy + r);
        g.quadraticCurveTo(cx, cy, cx - r, cy);
        g.quadraticCurveTo(cx, cy, cx, cy - r);
        g.closePath();
        g.fill();
    }
}