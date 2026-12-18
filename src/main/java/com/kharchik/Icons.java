package com.kharchik;

import javafx.scene.shape.SVGPath;
import java.util.Map;

/** Line icons from the Figma design. Colour comes from the .icon style class. */
final class Icons {
    private static final Map<String, String> P = Map.ofEntries(
            Map.entry("grid", "M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z"),
            Map.entry("arrows", "M3 7h17m-4-4 4 4-4 4m5 6H4m4-4-4 4 4 4"),
            Map.entry("target", "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Zm-5 0a5 5 0 1 1-10 0 5 5 0 0 1 10 0Z"),
            Map.entry("plus", "M12 5v14M5 12h14"),
            Map.entry("incoming", "M6 6l12 12M8 18h10V8"),
            Map.entry("outgoing", "M6 18 18 6M8 6h10v10"),
            Map.entry("wallet", "M20 8V6a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h13a2 2 0 0 0 2-2v-2m-3-8h4v8h-4a4 4 0 0 1 0-8Z"),
            Map.entry("settings", "M4 7h16M4 17h16M8 4v6m8 4v6"),
            Map.entry("book", "M12 5v16M3 4h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5v14h-5a4 4 0 0 0-4 3 4 4 0 0 0-4-3H3Z"),
            Map.entry("calendar", "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Zm2-2v4m10-4v4M3 10h18"),
            Map.entry("left", "m15 6-6 6 6 6"),
            Map.entry("right", "m9 6 6 6-6 6"),
            Map.entry("down", "m6 9 6 6 6-6"),
            Map.entry("search", "M15.5 15.5 21 21M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0Z"),
            Map.entry("download", "M12 3v12m-4-4 4 4 4-4M4 16v4h16v-4"),
            Map.entry("close", "m6 6 12 12M18 6 6 18"),
            Map.entry("people", "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2m20 0v-2a4 4 0 0 0-3-4M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm7-8a4 4 0 0 1 0 8"),
            Map.entry("food", "M4 9h13v4a6 6 0 0 1-6 6H10a6 6 0 0 1-6-6Zm13 1h2a2 2 0 0 1 0 4h-2M8 3v3m4-3v3M3 22h16"),
            Map.entry("bag", "M5 8h14l2 13H3Zm4 2V6a3 3 0 0 1 6 0v4"),
            Map.entry("transport", "M3 17v-5l2-5h14l2 5v5H3Zm0-5h18M5 17v3m14-3v3M6 14h2m8 0h2"),
            Map.entry("receipt", "M5 3l3 2 4-2 4 2 3-2v18l-3-2-4 2-4-2-3 2Zm4 6h6m-6 5h6"),
            Map.entry("spark", "M12 2c0 6 4 10 10 10-6 0-10 4-10 10 0-6-4-10-10-10 6 0 10-4 10-10Z"),
            Map.entry("bolt", "m13 2-9 12h7l-1 8 10-12h-7l1-8Z"));

    static SVGPath icon(String name, double size) {
        SVGPath p = new SVGPath();
        p.setContent(P.getOrDefault(name, P.get("wallet")));
        p.getStyleClass().add("icon");
        double s = size / 24.0;
        p.setScaleX(s);
        p.setScaleY(s);
        p.setManaged(true);
        return p;
    }
}