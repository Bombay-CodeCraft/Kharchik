package com.kharchik;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

/** Frameless title bar with native-style controls for Windows and macOS. */
final class TitleBar {
    private static final double RESIZE_MARGIN = 6;
    private static final String MAX_PATH = "M0 0 H9 V9 H0 Z";
    private static final String RESTORE_PATH = "M2 0 H9 V7 M0 2 H7 V9 H0 Z";
    private static final String MIN_PATH = "M0 4.5 L9 4.5";
    private static final String CLOSE_PATH = "M0 0 L9 9 M9 0 L0 9";

    private static final String MAC_CLOSE_PATH = "M0 0 L6 6 M6 0 L0 6";
    private static final String MAC_MIN_PATH = "M0 3 L6 3";
    private static final String MAC_MAX_PATH = "M0 3 L6 3 M3 0 L3 6";

    private final Stage stage;
    private final boolean isMac;
    private final VBox topNav;
    private StackPane shell;
    private SVGPath maxGlyph;
    private Button maxBtn;
    private HBox macGroup;

    private boolean maximized = false;
    private double[] savedBounds = new double[4];

    private boolean dragActive = false;
    private double[] dragStart = new double[4];

    private Cursor resizeCursor = Cursor.DEFAULT;
    private boolean resizing = false;
    private double[] resizeStart = new double[6]; // screenX, screenY, x, y, w, h

    private TitleBar(Stage stage, Node brand, Node navRow) {
        this.stage = stage;
        this.isMac = System.getProperty("os.name").toLowerCase().contains("mac");
        this.topNav = buildNav(brand, navRow);
    }

    static TitleBar create(Stage stage, Node brand, Node navRow) {
        return new TitleBar(stage, brand, navRow);
    }

    VBox topNav() {
        return topNav;
    }

    void attach(Scene scene, StackPane shell) {
        this.shell = shell;
        stage.initStyle(StageStyle.UNDECORATED);
        attachDrag(topNav);
        attachResize(scene);

        if (isMac && macGroup != null) {
            stage.focusedProperty().addListener((o, was, focused) -> {
                if (focused)
                    macGroup.getStyleClass().remove("mac-unfocused");
                else if (!macGroup.getStyleClass().contains("mac-unfocused"))
                    macGroup.getStyleClass().add("mac-unfocused");
            });
        }
    }

    private VBox buildNav(Node brand, Node navRow) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topRow;
        if (isMac) {
            macGroup = buildMacControls();
            HBox brandWrap = new HBox(brand);
            brandWrap.setPadding(new Insets(14, 28, 12, 0));
            topRow = new HBox(18, macGroup, brandWrap, spacer);
            topRow.setAlignment(Pos.CENTER_LEFT);
        } else {
            HBox brandWrap = new HBox(brand);
            brandWrap.setPadding(new Insets(14, 0, 12, 28));
            HBox winControls = buildWinControls();
            topRow = new HBox(12, brandWrap, spacer, winControls);
            topRow.setAlignment(Pos.TOP_LEFT);
        }

        VBox navWrap = new VBox(navRow);
        navWrap.setPadding(new Insets(0, 28, 14, 28));

        VBox bar = new VBox(0, topRow, navWrap);
        bar.getStyleClass().add("top-nav");
        return bar;
    }

    private HBox buildWinControls() {
        Button minBtn = winBtn(MIN_PATH, "Minimize", () -> stage.setIconified(true));
        maxGlyph = icon(MAX_PATH, "win-btn-icon");
        maxBtn = new Button();
        maxBtn.setGraphic(maxGlyph);
        maxBtn.getStyleClass().add("win-btn");
        maxBtn.setFocusTraversable(false);
        maxBtn.setTooltip(new Tooltip("Maximize"));
        maxBtn.setOnAction(e -> toggleMaximize());

        Button closeBtn = winBtn(CLOSE_PATH, "Close", stage::close);
        closeBtn.getStyleClass().add("win-close");

        HBox box = new HBox(0, minBtn, maxBtn, closeBtn);
        box.setAlignment(Pos.TOP_RIGHT);
        return box;
    }

    private Button winBtn(String path, String tip, Runnable action) {
        Button b = new Button();
        b.setGraphic(icon(path, "win-btn-icon"));
        b.getStyleClass().add("win-btn");
        b.setFocusTraversable(false);
        b.setTooltip(new Tooltip(tip));
        b.setOnAction(e -> action.run());
        return b;
    }

    private HBox buildMacControls() {
        Button close = macBtn("mac-light-close", MAC_CLOSE_PATH, "Close", stage::close);
        Button min = macBtn("mac-light-min", MAC_MIN_PATH, "Minimize", () -> stage.setIconified(true));
        Button max = macBtn("mac-light-max", MAC_MAX_PATH, "Zoom", this::toggleMaximize);

        HBox group = new HBox(8, close, min, max);
        group.getStyleClass().add("mac-lights");
        group.setAlignment(Pos.CENTER_LEFT);
        group.setPadding(new Insets(0, 0, 0, 20));
        group.setOnMouseEntered(e -> {
            if (!group.getStyleClass().contains("mac-lights-hover"))
                group.getStyleClass().add("mac-lights-hover");
        });
        group.setOnMouseExited(e -> group.getStyleClass().remove("mac-lights-hover"));
        return group;
    }

    private Button macBtn(String style, String path, String tip, Runnable action) {
        Button b = new Button();
        b.setGraphic(icon(path, "mac-glyph"));
        b.getStyleClass().addAll("mac-light", style);
        b.setFocusTraversable(false);
        b.setTooltip(new Tooltip(tip));
        b.setOnAction(e -> action.run());
        return b;
    }

    private static SVGPath icon(String path, String styleClass) {
        SVGPath p = new SVGPath();
        p.setContent(path);
        p.getStyleClass().add(styleClass);
        return p;
    }

    private void toggleMaximize() {
        if (maximized) {
            stage.setX(savedBounds[0]);
            stage.setY(savedBounds[1]);
            stage.setWidth(savedBounds[2]);
            stage.setHeight(savedBounds[3]);
            maximized = false;
            if (shell != null)
                shell.getStyleClass().remove("window-maximized");
        } else {
            savedBounds = new double[] { stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight() };
            var screens = Screen.getScreensForRectangle(stage.getX(), stage.getY(), stage.getWidth(),
                    stage.getHeight());
            Rectangle2D vb = (screens.isEmpty() ? Screen.getPrimary() : screens.get(0)).getVisualBounds();
            stage.setX(vb.getMinX());
            stage.setY(vb.getMinY());
            stage.setWidth(vb.getWidth());
            stage.setHeight(vb.getHeight());
            maximized = true;
            if (shell != null && !shell.getStyleClass().contains("window-maximized"))
                shell.getStyleClass().add("window-maximized");
        }
        if (maxGlyph != null && maxBtn != null) {
            maxGlyph.setContent(maximized ? RESTORE_PATH : MAX_PATH);
            maxBtn.setTooltip(new Tooltip(maximized ? "Restore" : "Maximize"));
        }
    }

    private void attachDrag(Node bar) {
        bar.setOnMousePressed(e -> {
            dragActive = false;
            if (!e.isPrimaryButtonDown() || isInteractive(e.getTarget()) || resizeCursor != Cursor.DEFAULT)
                return;
            dragActive = true;
            dragStart = new double[] { e.getScreenX(), e.getScreenY(), stage.getX(), stage.getY() };
        });

        bar.setOnMouseDragged(e -> {
            if (!dragActive)
                return;
            if (maximized) {
                double ratio = (e.getScreenX() - stage.getX()) / Math.max(1, stage.getWidth());
                toggleMaximize();
                double newX = e.getScreenX() - stage.getWidth() * Math.max(0.15, Math.min(0.85, ratio));
                double newY = Math.max(0, e.getScreenY() - 20);
                stage.setX(newX);
                stage.setY(newY);
                dragStart = new double[] { e.getScreenX(), e.getScreenY(), newX, newY };
                return;
            }
            stage.setX(dragStart[2] + (e.getScreenX() - dragStart[0]));
            stage.setY(dragStart[3] + (e.getScreenY() - dragStart[1]));
        });

        bar.setOnMouseReleased(e -> dragActive = false);

        bar.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !isInteractive(e.getTarget()))
                toggleMaximize();
        });
    }

    private void attachResize(Scene scene) {
        scene.addEventFilter(MouseEvent.MOUSE_MOVED, e -> {
            if (maximized || resizing) {
                resizeCursor = Cursor.DEFAULT;
                return;
            }
            double x = e.getSceneX(), y = e.getSceneY();
            double w = scene.getWidth(), h = scene.getHeight();
            boolean left = x <= RESIZE_MARGIN;
            boolean right = x >= w - RESIZE_MARGIN;
            boolean top = y <= RESIZE_MARGIN;
            boolean bottom = y >= h - RESIZE_MARGIN;

            if (top && left)
                resizeCursor = Cursor.NW_RESIZE;
            else if (top && right)
                resizeCursor = Cursor.NE_RESIZE;
            else if (bottom && left)
                resizeCursor = Cursor.SW_RESIZE;
            else if (bottom && right)
                resizeCursor = Cursor.SE_RESIZE;
            else if (left)
                resizeCursor = Cursor.W_RESIZE;
            else if (right)
                resizeCursor = Cursor.E_RESIZE;
            else if (top)
                resizeCursor = Cursor.N_RESIZE;
            else if (bottom)
                resizeCursor = Cursor.S_RESIZE;
            else
                resizeCursor = Cursor.DEFAULT;

            scene.setCursor(resizeCursor);
        });

        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (maximized || resizeCursor == Cursor.DEFAULT || !e.isPrimaryButtonDown())
                return;
            resizing = true;
            resizeStart = new double[] {
                    e.getScreenX(), e.getScreenY(),
                    stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight()
            };
            e.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_DRAGGED, e -> {
            if (!resizing)
                return;
            double dx = e.getScreenX() - resizeStart[0];
            double dy = e.getScreenY() - resizeStart[1];
            double startX = resizeStart[2], startY = resizeStart[3];
            double startW = resizeStart[4], startH = resizeStart[5];
            double minW = stage.getMinWidth(), minH = stage.getMinHeight();

            if (resizeCursor == Cursor.E_RESIZE || resizeCursor == Cursor.NE_RESIZE || resizeCursor == Cursor.SE_RESIZE)
                stage.setWidth(Math.max(minW, startW + dx));
            if (resizeCursor == Cursor.S_RESIZE || resizeCursor == Cursor.SW_RESIZE || resizeCursor == Cursor.SE_RESIZE)
                stage.setHeight(Math.max(minH, startH + dy));
            if (resizeCursor == Cursor.W_RESIZE || resizeCursor == Cursor.NW_RESIZE
                    || resizeCursor == Cursor.SW_RESIZE) {
                double newW = Math.max(minW, startW - dx);
                stage.setX(startX + (startW - newW));
                stage.setWidth(newW);
            }
            if (resizeCursor == Cursor.N_RESIZE || resizeCursor == Cursor.NW_RESIZE
                    || resizeCursor == Cursor.NE_RESIZE) {
                double newH = Math.max(minH, startH - dy);
                stage.setY(startY + (startH - newH));
                stage.setHeight(newH);
            }
            e.consume();
        });

        scene.addEventFilter(MouseEvent.MOUSE_RELEASED, e -> {
            if (resizing) {
                resizing = false;
                e.consume();
            }
        });
    }

    private static boolean isInteractive(Object target) {
        if (!(target instanceof Node n))
            return false;
        for (Node cur = n; cur != null; cur = cur.getParent()) {
            if (cur instanceof ButtonBase || cur instanceof ComboBoxBase<?> || cur instanceof TextInputControl)
                return true;
        }
        return false;
    }
}