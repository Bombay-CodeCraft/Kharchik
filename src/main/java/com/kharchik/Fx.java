package com.kharchik;

import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.scene.control.Label;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small motion helpers. */
final class Fx {
    private static final Pattern MONEY = Pattern.compile("^(\\D*)([\\d,]+)(.*)$");

    /** Rolls a money label up from zero. */
    static void countUp(Label label) {
        String full = label.getText();
        Matcher m = MONEY.matcher(full);
        if (!m.matches())
            return;
        double target = Double.parseDouble(m.group(2).replace(",", ""));
        NumberFormat f = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN"));
        new Transition() {
            {
                setCycleDuration(Duration.seconds(1.2));
                setInterpolator(Interpolator.EASE_OUT);
                setOnFinished(e -> label.setText(full));
            }

            @Override
            protected void interpolate(double p) {
                label.setText(m.group(1) + f.format(target * p) + m.group(3));
            }
        }.play();
    }
}
