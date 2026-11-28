package com.kharchik;

/**
 * A person whose spending is tracked separately.
 * mode: 0 = Standard, 1 = Expenses only, 2 = Daily Balance Sheet.
 */
public record Profile(long id, String name, int mode) {
    public static final int STANDARD = 0;
    public static final int SIMPLE = 1;
    public static final int DAILY_SHEET = 2;

    public boolean simple() {
        return mode == SIMPLE;
    }

    public boolean dailySheet() {
        return mode == DAILY_SHEET;
    }

    public String modeLabel() {
        return switch (mode) {
            case SIMPLE -> "   (expenses only)";
            case DAILY_SHEET -> "   (daily balance sheet)";
            default -> "";
        };
    }

    @Override
    public String toString() {
        return name;
    }
}