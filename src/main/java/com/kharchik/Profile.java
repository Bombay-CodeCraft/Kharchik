package com.kharchik;

public record Profile(long id, String name, int mode, boolean family) {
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
        String base = switch (mode) {
            case SIMPLE -> "expenses only";
            case DAILY_SHEET -> "daily balance sheet";
            default -> "";
        };
        if (family) {
            return base.isEmpty() ? "   (family)" : "   (" + base + ", family)";
        }
        return base.isEmpty() ? "" : "   (" + base + ")";
    }

    @Override
    public String toString() {
        return name + modeLabel();
    }
}