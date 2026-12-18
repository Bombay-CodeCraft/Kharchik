package com.kharchik;

import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** The macOS menu bar and its keyboard shortcuts. Does nothing on Windows. */
final class MacMenu {
    static void install(Stage stage, StackPane shell, Runnable refresh, Runnable export,
            Runnable profiles, Runnable newEntry) {
        if (!System.getProperty("os.name").toLowerCase().contains("mac"))
            return;

        // Cmd+N is already set on the scene, so this item has no shortcut of its own
        Menu file = new Menu("File", null,
                item("New Entry", null, newEntry),
                item("Export CSV…", "Shortcut+E", export),
                item("Profile Settings…", "Shortcut+Comma", profiles),
                new SeparatorMenuItem(),
                item("Close Window", "Shortcut+W", stage::close));

        Menu view = new Menu("View", null,
                item("Dashboard", "Shortcut+1", () -> tab(shell, 0)),
                item("Transactions", "Shortcut+2", () -> tab(shell, 1)),
                item("Budgets", "Shortcut+3", () -> tab(shell, 2)),
                new SeparatorMenuItem(),
                item("Search Entries", "Shortcut+Alt+F", () -> search(shell)),
                item("Refresh", "Shortcut+Shift+R", refresh),
                item("Toggle Full Screen", "Shortcut+Ctrl+F",
                        () -> stage.setFullScreen(!stage.isFullScreen())));

        Menu window = new Menu("Window", null,
                item("Minimise", "Shortcut+M", () -> stage.setIconified(true)));

        Menu help = new Menu("Help", null,
                item("Privacy and Security", null, () -> privacy(stage)));

        MenuBar bar = new MenuBar(file, view, window, help);
        bar.setUseSystemMenuBar(true);
        shell.getChildren().add(bar);
        stage.setFullScreenExitHint("");
    }

    private static MenuItem item(String name, String keys, Runnable action) {
        MenuItem m = new MenuItem(name);
        if (keys != null)
            m.setAccelerator(KeyCombination.keyCombination(keys));
        m.setOnAction(e -> action.run());
        return m;
    }

    private static void tab(StackPane shell, int index) {
        var tabs = shell.lookupAll(".pill-tab").stream().toList();
        if (index < tabs.size() && tabs.get(index) instanceof ToggleButton t)
            t.fire();
    }

    private static void search(StackPane shell) {
        tab(shell, 1);
        javafx.application.Platform.runLater(() -> shell.lookupAll(".text-field").stream()
                .filter(n -> n instanceof TextField f && f.getPromptText().startsWith("Search"))
                .findFirst().ifPresent(n -> n.requestFocus()));
    }

    private static void privacy(Stage owner) {
        Alert a = new Alert(Alert.AlertType.INFORMATION,
                "Your entries are stored only on this computer, in the .kharchik folder in your home folder. "
                        + "Kharchik does not upload them.\n\n"
                        + "A backup is made when the app opens, at most once a day, and the last 7 are kept.\n\n"
                        + "The database is not encrypted, so anyone who can use your computer account can read it. "
                        + "Exported CSV files are not encrypted either.");
        a.setTitle("Privacy and Security");
        a.setHeaderText(null);
        a.initOwner(owner);
        a.getDialogPane().getStylesheets().addAll(owner.getScene().getStylesheets());
        a.showAndWait();
    }
}