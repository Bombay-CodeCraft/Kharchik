package com.kharchik;

import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

public class App extends Application {

    static final List<String> EXPENSE_CATS = List.of(
            "Food", "Transport", "Shopping", "Bills", "Entertainment", "Health", "Education", "Other");
    static final List<String> INCOME_CATS = List.of(
            "Salary", "Freelance", "Business", "Allowance", "Gift", "Other");

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter MON = DateTimeFormatter.ofPattern("MMMM yyyy");
    private static final DateTimeFormatter SHEET_DAY = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy");
    private static final Comparator<Txn> NEWEST_FIRST = Comparator.comparing(Txn::date).thenComparing(Txn::id)
            .reversed();

    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"));
    private final ObservableList<Txn> txns = FXCollections.observableArrayList();
    private final String[] titles = { "Dashboard", "Transactions", "Budgets" };
    private final String[] navIcons = { "✦", "⇄", "◎" };

    private final Label monthLabel = new Label();
    private final StackPane body = new StackPane();
    private final ComboBox<Profile> profileBox = new ComboBox<>();
    private final Preferences prefs = Preferences.userNodeForPackage(App.class);

    private boolean loadingProfiles = false;
    private boolean loadingMembers = false;
    private boolean simpleMode = false;
    private boolean dailySheetMode = false;
    private boolean familyMode = false;
    private String selectedMember = "All Members";
    private final ComboBox<String> memberFilter = new ComboBox<>();
    private Database db;
    private Stage stage;
    private String css;
    private YearMonth month = YearMonth.now();
    private LocalDate selectedDate = LocalDate.now();
    private final Button todayBtn = ghost("↻ Today");
    private int page = 0;
    private boolean refocusAmount = false;

    public static void main(String[] args) {
        launch(args);
    }

    // ------------------------------------------------------------------ shell

    @Override
    public void start(Stage s) {
        stage = s;
        try {
            db = new Database();
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, "Could not open the database: " + e.getMessage()).showAndWait();
            Platform.exit();
            return;
        }
        css = getClass().getResource("/app.css").toExternalForm();
        db.setProfile(prefs.getLong("profile", 1));
        loadProfiles();
        txns.setAll(db.all());

        // Brand
        Label brandGem = new Label("◈");
        brandGem.getStyleClass().add("brand-gem");
        Label brandName = new Label("Kharchik");
        brandName.getStyleClass().add("brand-name");
        HBox brand = new HBox(9, brandGem, brandName);
        brand.setAlignment(Pos.CENTER_LEFT);

        // Center Floating Pill Nav
        HBox navPill = new HBox(4);
        navPill.setAlignment(Pos.CENTER);
        navPill.getStyleClass().add("nav-pill");
        ToggleGroup nav = new ToggleGroup();
        for (int i = 0; i < titles.length; i++) {
            ToggleButton b = new ToggleButton(navIcons[i] + "  " + titles[i]);
            b.getStyleClass().add("pill-tab");
            b.setToggleGroup(nav);
            final int idx = i;
            b.setOnAction(e -> {
                page = idx;
                refresh();
            });
            if (i == 0)
                b.setSelected(true);
            navPill.getChildren().add(b);
        }
        nav.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null && old != null)
                old.setSelected(true);
        });

        // Right Controls: Profile + Manage + Add
        profileBox.getStyleClass().add("profile-combo");
        profileBox.setPrefWidth(210);
        profileBox.setOnAction(e -> {
            Profile p = profileBox.getValue();
            if (loadingProfiles || p == null || p.id() == db.profileId())
                return;
            db.setProfile(p.id());
            prefs.putLong("profile", db.profileId());
            reload();
        });

        Button manage = ghost("⚙");
        manage.getStyleClass().add("icon-btn");
        manage.setTooltip(new Tooltip("Manage profiles"));
        manage.setOnAction(e -> profilesDialog());

        Button add = new Button("＋  Add");
        add.getStyleClass().add("primary-btn");
        add.setTooltip(new Tooltip("Add transaction ("
                + (System.getProperty("os.name").toLowerCase().contains("mac") ? "⌘" : "Ctrl+") + "N)"));
        add.setOnAction(e -> editDialog(null));

        HBox topBar = new HBox(14, brand, hspacer(), navPill, hspacer(), profileBox, manage, add);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("top-bar");

        // Sub-header with date navigation
        Button prev = ghost("‹");
        Button next = ghost("›");
        prev.getStyleClass().add("date-arrow");
        next.getStyleClass().add("date-arrow");
        prev.setOnAction(e -> {
            if (dailySheetMode && page == 0) {
                selectedDate = selectedDate.minusDays(1);
                month = YearMonth.from(selectedDate);
            } else {
                month = month.minusMonths(1);
            }
            refresh();
        });
        next.setOnAction(e -> {
            if (dailySheetMode && page == 0) {
                selectedDate = selectedDate.plusDays(1);
                month = YearMonth.from(selectedDate);
            } else {
                month = month.plusMonths(1);
            }
            refresh();
        });
        todayBtn.setOnAction(e -> {
            selectedDate = LocalDate.now();
            month = YearMonth.from(selectedDate);
            refresh();
        });
        monthLabel.getStyleClass().add("month-label");
        monthLabel.setMinWidth(180);
        monthLabel.setAlignment(Pos.CENTER);

        HBox datePill = new HBox(4, prev, monthLabel, next);
        datePill.setAlignment(Pos.CENTER);
        datePill.getStyleClass().add("date-pill");

        Label greeting = new Label(greetingText());
        greeting.getStyleClass().add("greeting");

        memberFilter.getStyleClass().add("profile-combo");
        memberFilter.setPrefWidth(175);
        memberFilter.setOnAction(e -> {
            String m = memberFilter.getValue();
            if (loadingMembers || m == null || m.equals(selectedMember))
                return;
            selectedMember = m;
            refresh();
        });

        HBox subBar = new HBox(12, greeting, hspacer(), memberFilter, todayBtn, datePill);
        subBar.setAlignment(Pos.CENTER_LEFT);

        VBox contentWrap = new VBox(20, topBar, subBar, body);
        contentWrap.setPadding(new Insets(20, 32, 26, 32));
        contentWrap.getStyleClass().add("content-wrap");
        VBox.setVgrow(body, Priority.ALWAYS);

        StackPane shell = new StackPane(auroraBackground(), contentWrap);
        shell.getStyleClass().add("app-shell");

        Scene scene = new Scene(shell, 1360, 860);
        scene.getStylesheets().add(css);
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), () -> editDialog(null));
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.LEFT, KeyCombination.SHORTCUT_DOWN), () -> stepDay(-1));
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.SHORTCUT_DOWN), () -> stepDay(1));

        s.getIcons().addAll(
                new Image(getClass().getResourceAsStream("/icon-32.png")),
                new Image(getClass().getResourceAsStream("/icon.png")));
        s.setTitle("Kharchik 1.0.2");
        s.setScene(scene);
        s.setMinWidth(1020);
        s.setMinHeight(680);
        s.show();
        refresh();
    }

    private void stepDay(int delta) {
        if (!dailySheetMode || page != 0)
            return;
        selectedDate = selectedDate.plusDays(delta);
        month = YearMonth.from(selectedDate);
        refresh();
    }

    private String greetingText() {
        int h = java.time.LocalTime.now().getHour();
        if (h < 12)
            return "☀  Good morning — let's keep your money on track.";
        if (h < 17)
            return "✦  Good afternoon — here's your live snapshot.";
        return "☾  Good evening — review today's spending.";
    }

    private Pane auroraBackground() {
        Pane bg = new Pane();
        bg.setMouseTransparent(true);
        bg.getStyleClass().add("aurora-pane");

        Circle violet = glowOrb(280, Color.web("#7c5cff", 0.24), 220, 140);
        Circle cyan = glowOrb(250, Color.web("#00e5ff", 0.16), 1060, 220);
        Circle coral = glowOrb(240, Color.web("#ff4d8d", 0.14), 680, 680);
        Circle mint = glowOrb(180, Color.web("#2ee59d", 0.10), 160, 640);

        bg.getChildren().addAll(violet, cyan, coral, mint);

        drift(violet, 110, 70, 15);
        drift(cyan, -130, 85, 19);
        drift(coral, 90, -100, 17);
        drift(mint, 80, -60, 21);

        return bg;
    }

    private Circle glowOrb(double radius, Color color, double x, double y) {
        Circle c = new Circle(radius, color);
        c.setCenterX(x);
        c.setCenterY(y);
        c.setEffect(new GaussianBlur(110));
        return c;
    }

    private void drift(Node n, double dx, double dy, double seconds) {
        TranslateTransition tt = new TranslateTransition(Duration.seconds(seconds), n);
        tt.setByX(dx);
        tt.setByY(dy);
        tt.setAutoReverse(true);
        tt.setCycleCount(Animation.INDEFINITE);
        tt.setInterpolator(Interpolator.EASE_BOTH);
        tt.play();
    }

    private void animateIn(Node n, int delayMs) {
        n.setOpacity(0);
        n.setTranslateY(14);
        FadeTransition ft = new FadeTransition(Duration.millis(280), n);
        ft.setFromValue(0);
        ft.setToValue(1);
        TranslateTransition tt = new TranslateTransition(Duration.millis(280), n);
        tt.setFromY(14);
        tt.setToY(0);
        tt.setInterpolator(Interpolator.EASE_OUT);
        ParallelTransition pt = new ParallelTransition(ft, tt);
        pt.setDelay(Duration.millis(delayMs));
        pt.play();
    }

    @Override
    public void stop() {
        if (db != null)
            db.close();
    }

    private void reload() {
        txns.setAll(db.all());
        refresh();
    }

    private void refresh() {
        simpleMode = db.isSimple();
        dailySheetMode = db.isDailySheet();
        familyMode = db.isFamily();
        memberFilter.setVisible(familyMode);
        memberFilter.setManaged(familyMode);
        if (familyMode) {
            loadingMembers = true;
            List<String> opts = new ArrayList<>();
            opts.add("All Members");
            opts.add("Shared");
            opts.addAll(db.members());
            memberFilter.getItems().setAll(opts);
            if (!opts.contains(selectedMember))
                selectedMember = "All Members";
            memberFilter.setValue(selectedMember);
            loadingMembers = false;
        } else {
            selectedMember = "All Members";
        }
        boolean dayNav = dailySheetMode && page == 0;
        monthLabel.setText(dayNav ? selectedDate.format(DAY) : month.format(MON));
        boolean showToday = dayNav && !selectedDate.equals(LocalDate.now());
        todayBtn.setVisible(showToday);
        todayBtn.setManaged(showToday);

        Node n = switch (page) {
            case 0 -> dailySheetMode ? dailySheetDashboard() : dashboard();
            case 1 -> transactionsPage();
            default -> budgetsPage();
        };
        body.getChildren().setAll(n);
        animateIn(n, 0);
    }

    // -------------------------------------------------------------- dashboard

    private Node dashboard() {
        List<Txn> list = inMonth(month);
        double inc = total(list, "INCOME");
        double exp = total(list, "EXPENSE");

        String sub;
        if (list.isEmpty())
            sub = "No entries yet — use Quick Add below or Ctrl+N.";
        else if (simpleMode)
            sub = list.size() + (list.size() == 1 ? " entry" : " entries") + " logged this month";
        else if (inc <= 0)
            sub = "No income logged for this month yet";
        else if (exp <= inc)
            sub = "✦ Saved " + Math.round((inc - exp) / inc * 100) + "% of your income";
        else
            sub = "⚠ Over income by " + fmt(exp - inc);

        VBox wallet = walletHero(
                simpleMode ? "SPENT THIS MONTH" : "AVAILABLE BALANCE",
                fmt(simpleMode ? exp : inc - exp),
                sub);

        VBox rightStats;
        if (simpleMode) {
            int days = Math.max(1, month.equals(YearMonth.now())
                    ? LocalDate.now().getDayOfMonth()
                    : month.lengthOfMonth());
            String top = list.stream().filter(t -> t.type().equals("EXPENSE"))
                    .collect(Collectors.groupingBy(Txn::category, Collectors.summingDouble(Txn::amount)))
                    .entrySet().stream().max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey).orElse("None yet");
            rightStats = new VBox(14,
                    statTile("◷", "DAILY AVERAGE", fmt(exp / days), "cyan"),
                    statTile("★", "TOP CATEGORY", top, "violet"));
        } else {
            rightStats = new VBox(14,
                    statTile("↗", "TOTAL INCOME", fmt(inc), "mint"),
                    statTile("↘", "TOTAL EXPENSES", fmt(exp), "coral"));
        }
        rightStats.setPrefWidth(320);
        rightStats.setMinWidth(280);

        HBox topBento = new HBox(18, wallet, rightStats);

        // Quick-add bar
        HBox quickAdd = quickAddBar(false);

        // Category pie
        Map<String, Double> byCat = list.stream()
                .filter(t -> t.type().equals("EXPENSE"))
                .collect(Collectors.groupingBy(Txn::category, Collectors.summingDouble(Txn::amount)));
        String[] pieColors = {
                "#7c5cff", "#00e5ff", "#ff5e84", "#2ee59d",
                "#ffb84d", "#a78bfa", "#38bdf8", "#94a3b8"
        };
        PieChart pie = new PieChart();
        pie.getStyleClass().add("pie");
        pie.setLabelsVisible(false);
        pie.setLegendVisible(false);
        pie.setAnimated(false);
        pie.setMinHeight(360);
        pie.setPrefHeight(400);

        FlowPane legend = new FlowPane(16, 10);
        legend.setAlignment(Pos.CENTER);

        int colorIdx = 0;
        for (Map.Entry<String, Double> e : byCat.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .toList()) {
            pie.getData().add(new PieChart.Data(e.getKey(), e.getValue()));

            Rectangle dot = new Rectangle(11, 11, Color.web(pieColors[colorIdx % pieColors.length]));
            dot.setArcWidth(4);
            dot.setArcHeight(4);

            Label text = new Label(catLabel(e.getKey()) + "  " + fmt(e.getValue()));
            text.getStyleClass().add("chart-legend-item");

            HBox item = new HBox(8, dot, text);
            item.setAlignment(Pos.CENTER_LEFT);
            legend.getChildren().add(item);
            colorIdx++;
        }

        VBox pieWrap = new VBox(14, pie, legend);
        pieWrap.setAlignment(Pos.CENTER);
        Node pieNode = byCat.isEmpty() ? empty("No expenses logged this month.") : pieWrap;

        // Six-month bars
        BarChart<String, Number> bars = new BarChart<>(new CategoryAxis(), new NumberAxis());
        bars.getStyleClass().add("bars");
        bars.setAnimated(false);
        bars.setMinHeight(270);
        bars.setBarGap(4);
        bars.setCategoryGap(18);
        XYChart.Series<String, Number> sInc = new XYChart.Series<>();
        sInc.setName("Income");
        XYChart.Series<String, Number> sExp = new XYChart.Series<>();
        sExp.setName("Expenses");
        for (int i = 5; i >= 0; i--) {
            YearMonth m = month.minusMonths(i);
            List<Txn> l = inMonth(m);
            String label = m.format(DateTimeFormatter.ofPattern("MMM"));
            sInc.getData().add(new XYChart.Data<>(label, total(l, "INCOME")));
            sExp.getData().add(new XYChart.Data<>(label, total(l, "EXPENSE")));
        }
        if (!simpleMode)
            bars.getData().add(sInc);
        bars.getData().add(sExp);

        VBox c1 = card("◔  SPENDING BREAKDOWN", pieNode);
        VBox c2 = card("▥  6-MONTH TREND", bars);
        c1.setPrefWidth(0);
        c2.setPrefWidth(0);
        HBox charts = new HBox(18, c1, c2);

        // Recent
        VBox recent = new VBox(6);
        list.stream().sorted(NEWEST_FIRST).limit(6).forEach(t -> recent.getChildren().add(row(t)));
        if (recent.getChildren().isEmpty())
            recent.getChildren().add(empty("Nothing logged yet."));

        VBox content = new VBox(18, topBento, quickAdd, charts, card("≡  RECENT ACTIVITY", recent));
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return sp;
    }

    // ---------------------------------------------------- daily balance sheet

    private Node dailySheetDashboard() {
        List<Txn> visible = txns.stream().filter(this::matchesMember).collect(Collectors.toList());
        double overallBalance = total(visible, "INCOME") - total(visible, "EXPENSE");
        double spentOnDate = visible.stream()
                .filter(t -> t.date().equals(selectedDate) && t.type().equals("EXPENSE"))
                .mapToDouble(Txn::amount).sum();
        YearMonth selectedMonth = YearMonth.from(selectedDate);
        double spentMonth = total(inMonth(selectedMonth), "EXPENSE");

        VBox wallet = walletHero(
                "OVERALL BALANCE",
                fmt(overallBalance),
                "Carries forward automatically from day to day");

        String dayTitle = selectedDate.equals(LocalDate.now())
                ? "SPENT TODAY"
                : "SPENT ON " + selectedDate.format(DateTimeFormatter.ofPattern("dd MMM")).toUpperCase();

        VBox rightStats = new VBox(14,
                statTile("↘", dayTitle, fmt(spentOnDate), "coral"),
                statTile("◷", "SPENT IN " + selectedMonth.format(DateTimeFormatter.ofPattern("MMM")).toUpperCase(),
                        fmt(spentMonth), "cyan"));
        rightStats.setPrefWidth(360);
        rightStats.setMinWidth(320);

        HBox topBento = new HBox(18, wallet, rightStats);
        HBox quickAdd = quickAddBar(true);

        VBox content = new VBox(18, topBento, quickAdd, daySheetCard(selectedDate), monthDaysCard());
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return sp;
    }

    private VBox monthDaysCard() {
        YearMonth ym = YearMonth.from(selectedDate);
        List<Txn> visible = txns.stream().filter(this::matchesMember).collect(Collectors.toList());
        double running = visible.stream()
                .filter(t -> t.date().isBefore(ym.atDay(1)))
                .mapToDouble(t -> t.type().equals("INCOME") ? t.amount() : -t.amount())
                .sum();
        TreeMap<LocalDate, double[]> byDay = new TreeMap<>();
        for (Txn t : visible) {
            if (!YearMonth.from(t.date()).equals(ym))
                continue;
            double[] a = byDay.computeIfAbsent(t.date(), k -> new double[2]);
            a[t.type().equals("INCOME") ? 0 : 1] += t.amount();
        }
        VBox rows = new VBox(6);
        for (Map.Entry<LocalDate, double[]> e : byDay.entrySet()) {
            LocalDate day = e.getKey();
            double given = e.getValue()[0];
            double spent = e.getValue()[1];
            running += given - spent;
            Label date = new Label(day.format(DateTimeFormatter.ofPattern("EEE, dd MMM")));
            date.getStyleClass().add("muted");
            date.setMinWidth(110);
            Label sp = new Label("↘ " + fmt(spent));
            sp.getStyleClass().add("neg");
            Label gv = new Label(given > 0 ? "↗ " + fmt(given) : "");
            gv.getStyleClass().add("pos");
            Label bal = new Label("Balance " + fmt(running));
            bal.getStyleClass().add(day.equals(selectedDate) ? "pos" : "muted");
            HBox row = new HBox(16, date, sp, gv, hspacer(), bal);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("sheet-row");
            row.setCursor(javafx.scene.Cursor.HAND);
            row.setOnMouseClicked(ev -> {
                selectedDate = day;
                refresh();
            });
            rows.getChildren().add(0, row);
        }
        if (rows.getChildren().isEmpty())
            rows.getChildren().add(empty("Nothing logged this month yet."));
        return card("▤  THIS MONTH, DAY BY DAY", rows);
    }

    private HBox quickAddBar(boolean sheetMode) {
        Label tag = new Label("⚡ QUICK ADD");
        tag.getStyleClass().add("quick-tag");

        TextField amtField = new TextField();
        amtField.setPromptText(sheetMode ? "Amounts, e.g. 12 12 40" : "Amount (₹)");
        amtField.setPrefWidth(sheetMode ? 210 : 135);

        ComboBox<String> catBox = new ComboBox<>(FXCollections.observableArrayList(EXPENSE_CATS));
        catBox.setValue("Food");

        List<String> memberOpts = new ArrayList<>();
        memberOpts.add("Shared");
        if (familyMode)
            memberOpts.addAll(db.members());
        ComboBox<String> memberBox = new ComboBox<>(FXCollections.observableArrayList(memberOpts));
        memberBox.setValue(familyMode && !selectedMember.equals("All Members") && memberOpts.contains(selectedMember)
                ? selectedMember
                : "Shared");
        memberBox.setVisible(familyMode);
        memberBox.setManaged(familyMode);

        TextField noteField = new TextField();
        noteField.setPromptText("Quick note (optional)...");
        HBox.setHgrow(noteField, Priority.ALWAYS);

        Button expBtn = new Button("↘  Add Expense");
        expBtn.getStyleClass().add("quick-exp-btn");

        Button incBtn = new Button(sheetMode ? "↗  Add Given" : "↗  Add Income");
        incBtn.getStyleClass().add("quick-inc-btn");
        incBtn.setVisible(!simpleMode);
        incBtn.setManaged(!simpleMode);

        Runnable submitExp = () -> {
            List<Double> vals = parseMany(amtField.getText());
            if (vals == null) {
                amtField.requestFocus();
                return;
            }
            LocalDate d = sheetMode ? selectedDate : LocalDate.now();
            refocusAmount = true;
            for (double v : vals) {
                db.add(new Txn(0, d, "EXPENSE", catBox.getValue(), v, noteField.getText().trim(),
                        familyMode ? memberBox.getValue() : ""));
            }
            reload();
        };

        Runnable submitInc = () -> {
            List<Double> vals = parseMany(amtField.getText());
            if (vals == null) {
                amtField.requestFocus();
                return;
            }
            LocalDate d = sheetMode ? selectedDate : LocalDate.now();
            refocusAmount = true;
            for (double v : vals) {
                db.add(new Txn(0, d, "INCOME", sheetMode ? "Allowance" : "Salary", v, noteField.getText().trim(),
                        familyMode ? memberBox.getValue() : ""));
            }
            reload();
        };

        expBtn.setOnAction(e -> submitExp.run());
        incBtn.setOnAction(e -> submitInc.run());
        amtField.setOnAction(e -> submitExp.run());
        noteField.setOnAction(e -> submitExp.run());

        HBox bar = new HBox(10);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("quick-bar");
        bar.getChildren().addAll(tag, amtField, catBox, memberBox, noteField);
        if (sheetMode)
            bar.getChildren().add(hspacer());
        bar.getChildren().addAll(expBtn, incBtn);
        if (refocusAmount) {
            refocusAmount = false;
            Platform.runLater(amtField::requestFocus);
        }
        return bar;
    }

    /**
     * "12 12 40" or "12+12+40" gives [12, 12, 40]; null if any part is not a
     * positive number.
     */
    private static List<Double> parseMany(String s) {
        if (s == null || s.isBlank())
            return null;
        List<Double> out = new ArrayList<>();
        for (String p : s.trim().split("[\\s+]+")) {
            double v = parse(p);
            if (v <= 0)
                return null;
            out.add(v);
        }
        return out;
    }

    private VBox walletHero(String title, String value, String subtitle) {
        // Decorative metallic card chip
        Rectangle chip = new Rectangle(38, 26);
        chip.setArcWidth(8);
        chip.setArcHeight(8);
        chip.getStyleClass().add("wallet-chip");

        Label brandMark = new Label("◈  KHARCHIK WALLET");
        brandMark.getStyleClass().add("wallet-kicker");

        HBox topRow = new HBox(10, chip, hspacer(), brandMark);
        topRow.setAlignment(Pos.CENTER_LEFT);

        Label t = new Label(title);
        t.getStyleClass().add("wallet-label");

        Label v = new Label(value);
        v.getStyleClass().add("wallet-value");

        Label s = new Label(subtitle);
        s.getStyleClass().add("wallet-pill");

        VBox box = new VBox(10, topRow, vgap(6), t, v, vgap(2), s);
        box.getStyleClass().add("wallet-hero");
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private HBox statTile(String icon, String label, String value, String accentClass) {
        Label ic = new Label(icon);
        ic.getStyleClass().addAll("stat-icon", "icon-" + accentClass);

        Label l = new Label(label);
        l.getStyleClass().add("card-title");
        Label v = new Label(value);
        v.getStyleClass().addAll("stat-value", accentClass);

        VBox text = new VBox(4, l, v);
        HBox tile = new HBox(16, ic, text);
        tile.setAlignment(Pos.CENTER_LEFT);
        tile.getStyleClass().add("card");
        VBox.setVgrow(tile, Priority.ALWAYS);
        return tile;
    }

    private VBox daySheetCard(LocalDate date) {
        boolean sheetCaptions = true; // set to true to show category chips on the daily sheet
        double opening = txns.stream()
                .filter(this::matchesMember)
                .filter(t -> t.date().isBefore(date))
                .mapToDouble(t -> t.type().equals("INCOME") ? t.amount() : -t.amount())
                .sum();

        List<Txn> dayTxns = txns.stream()
                .filter(this::matchesMember)
                .filter(t -> t.date().equals(date))
                .sorted(Comparator.comparingLong(Txn::id))
                .collect(Collectors.toList());

        double given = total(dayTxns, "INCOME");
        double spent = total(dayTxns, "EXPENSE");
        double totalAvail = opening + given;
        double closing = totalAvail - spent;

        Label dateLbl = new Label("◫  " + date.format(SHEET_DAY));
        dateLbl.getStyleClass().add("day-header");

        Label balMeta = new Label(given > 0
                ? "Opening " + fmt(opening) + "  +  Given " + fmt(given) + "  =  " + fmt(totalAvail)
                : "Opening balance: " + fmt(opening));
        balMeta.getStyleClass().add("meta-pill");

        Button copyDay = ghost("❐  Copy Day");
        copyDay.setDisable(dayTxns.isEmpty());
        copyDay.setOnAction(e -> {
            copyForWhatsApp(dayTxns);
            copyDay.setText("✓  Copied");
            PauseTransition pt = new PauseTransition(Duration.seconds(1.5));
            pt.setOnFinished(ev -> copyDay.setText("❐  Copy Day"));
            pt.play();
        });

        HBox header = new HBox(12, dateLbl, hspacer(), balMeta, copyDay);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox items = new VBox(8);
        if (dayTxns.isEmpty()) {
            items.getChildren().add(empty("No entries on this day. Use Quick Add above or press Ctrl+N."));
        }
        for (Txn t : dayTxns) {
            boolean isInc = t.type().equals("INCOME");
            Label icon = new Label(isInc ? "↗" : "↘");
            icon.getStyleClass().addAll("sheet-badge", isInc ? "badge-mint" : "badge-coral");

            Label cat = new Label(catLabel(t.category()));
            cat.getStyleClass().addAll("chip", catStyle(t.category()));
            cat.setMinWidth(Region.USE_PREF_SIZE);

            Label note = new Label(t.note().isBlank() ? "" : t.note());
            note.getStyleClass().add("muted");

            Label price = new Label((isInc ? "+ " : "- ") + fmt(t.amount()));
            price.getStyleClass().addAll(isInc ? "pos" : "neg", "sheet-price");

            Button editBtn = ghost("✎");
            editBtn.getStyleClass().add("mini-btn");
            editBtn.setTooltip(new Tooltip("Edit entry"));
            editBtn.setOnAction(e -> editDialog(t));

            Button delBtn = ghost("×");
            delBtn.getStyleClass().addAll("mini-btn", "mini-del");
            delBtn.setTooltip(new Tooltip("Delete entry"));
            delBtn.setOnAction(e -> confirmDelete(t));

            HBox row = sheetCaptions ? new HBox(12, icon, cat) : new HBox(12, icon);
            if (familyMode) {
                Label mem = new Label("◉ " + (t.member().isBlank() ? "Shared" : t.member()));
                mem.getStyleClass().addAll("chip", "cat-slate");
                mem.setMinWidth(Region.USE_PREF_SIZE);
                row.getChildren().add(mem);
            }
            row.getChildren().addAll(note, hspacer(), price, editBtn, delBtn);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("sheet-row");
            items.getChildren().add(row);
        }

        Label spentLbl = new Label("↘  Total spent:  " + fmt(spent));
        spentLbl.getStyleClass().add("neg");

        Label closingLbl = new Label("✦  Closing balance:  " + fmt(closing));
        closingLbl.getStyleClass().add("pos");

        HBox footer = new HBox(16, spentLbl, hspacer(), closingLbl);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getStyleClass().add("sheet-footer");

        VBox card = new VBox(16, header, items, footer);
        card.getStyleClass().add("card");
        return card;
    }

    private HBox row(Txn t) {
        Label cat = new Label(catLabel(t.category()));
        cat.getStyleClass().addAll("chip", catStyle(t.category()));
        cat.setMinWidth(Region.USE_PREF_SIZE);

        Label note = new Label(t.note().isBlank() ? "No note" : t.note());
        note.getStyleClass().add("muted");

        Label date = new Label(t.date().format(DAY));
        date.getStyleClass().add("muted");

        Label amt = new Label(signed(t));
        amt.getStyleClass().add(t.type().equals("INCOME") ? "pos" : "neg");
        amt.setMinWidth(115);
        amt.setAlignment(Pos.CENTER_RIGHT);

        HBox h = new HBox(14, cat);
        if (familyMode) {
            Label mem = new Label("◉ " + (t.member().isBlank() ? "Shared" : t.member()));
            mem.getStyleClass().addAll("chip", "cat-slate");
            mem.setMinWidth(Region.USE_PREF_SIZE);
            h.getChildren().add(mem);
        }
        h.getChildren().addAll(note, hspacer(), date, amt);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add("activity-row");
        return h;
    }

    // ----------------------------------------------------------- transactions

    private Node transactionsPage() {
        List<Txn> list = inMonth(month).stream().sorted(NEWEST_FIRST).collect(Collectors.toList());
        FilteredList<Txn> filtered = new FilteredList<>(FXCollections.observableArrayList(list), t -> true);

        TextField search = new TextField();
        search.setPromptText("⌕  Search by note or category...");
        HBox.setHgrow(search, Priority.ALWAYS);
        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList("All", "Expense", "Income"));
        type.setValue("All");
        type.setVisible(!simpleMode);
        type.setManaged(!simpleMode);
        Runnable apply = () -> {
            String q = search.getText().toLowerCase().trim();
            String ty = type.getValue();
            filtered.setPredicate(t -> (ty.equals("All") || t.type().equalsIgnoreCase(ty))
                    && (q.isEmpty() || t.note().toLowerCase().contains(q)
                            || t.category().toLowerCase().contains(q)
                            || t.member().toLowerCase().contains(q)));
        };
        search.textProperty().addListener((o, a, b) -> apply.run());
        type.valueProperty().addListener((o, a, b) -> apply.run());

        TableView<Txn> table = new TableView<>(filtered);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No entries match. Press Ctrl+N to add one."));
        TableColumn<Txn, String> cDate = col("DATE", 120, t -> t.date().format(DAY));
        TableColumn<Txn, String> cCat = col("CATEGORY", 150, t -> catLabel(t.category()));
        TableColumn<Txn, String> cNote = col("NOTE", 320, Txn::note);
        TableColumn<Txn, String> cAmt = col("AMOUNT", 140, this::signed);
        cAmt.setStyle("-fx-alignment: CENTER-RIGHT;");
        cAmt.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String s, boolean empty) {
                super.updateItem(s, empty);
                getStyleClass().removeAll("pos", "neg");
                if (empty || s == null) {
                    setText(null);
                    return;
                }
                setText(s);
                getStyleClass().add(s.startsWith("+") ? "pos" : "neg");
            }
        });
        table.getColumns().add(cDate);
        if (familyMode) {
            table.getColumns().add(col("MEMBER", 130, t -> t.member().isBlank() ? "Shared" : t.member()));
        }
        table.getColumns().add(cCat);
        table.getColumns().add(cNote);
        table.getColumns().add(cAmt);

        table.setRowFactory(tv -> {
            TableRow<Txn> r = new TableRow<>();
            r.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !r.isEmpty())
                    editDialog(r.getItem());
            });
            return r;
        });
        Button edit = ghost("✎  Edit");
        Button del = ghost("×  Delete");
        Button copy = ghost("❐  Copy");
        Button export = ghost("⤓  Export CSV");

        edit.disableProperty().bind(Bindings.size(table.getSelectionModel().getSelectedItems()).isNotEqualTo(1));
        del.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        copy.disableProperty().bind(Bindings.isEmpty(table.getSelectionModel().getSelectedItems()));

        Runnable doCopy = () -> {
            List<Txn> sel = new ArrayList<>(table.getSelectionModel().getSelectedItems());
            if (sel.isEmpty())
                return;
            copyForWhatsApp(sel);
            copy.setText("✓  Copied");
            PauseTransition pt = new PauseTransition(Duration.seconds(1.5));
            pt.setOnFinished(ev -> copy.setText("❐  Copy"));
            pt.play();
        };

        table.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DELETE)
                confirmDeleteMany(new ArrayList<>(table.getSelectionModel().getSelectedItems()));
            else if (e.getCode() == KeyCode.C && e.isShortcutDown())
                doCopy.run();
        });

        edit.setOnAction(e -> editDialog(table.getSelectionModel().getSelectedItem()));
        del.setOnAction(e -> confirmDeleteMany(new ArrayList<>(table.getSelectionModel().getSelectedItems())));
        copy.setOnAction(e -> doCopy.run());
        export.setOnAction(e -> exportCsv());

        HBox tools = new HBox(10, search, type, copy, edit, del, export);
        tools.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(16, tools, table);
        card.getStyleClass().add("card");
        VBox.setVgrow(table, Priority.ALWAYS);
        return card;
    }

    private TableColumn<Txn, String> col(String name, double width, Function<Txn, String> f) {
        TableColumn<Txn, String> c = new TableColumn<>(name);
        c.setCellValueFactory(cd -> new SimpleStringProperty(f.apply(cd.getValue())));
        c.setPrefWidth(width);
        return c;
    }

    private void confirmDelete(Txn t) {
        if (t == null)
            return;
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete " + fmt(t.amount()) + (dailySheetMode ? "" : " in " + t.category()) + " from "
                        + t.date().format(DAY) + "?",
                ButtonType.YES, ButtonType.NO);
        a.setTitle("Delete entry");
        a.setHeaderText(null);
        styled(a);
        a.showAndWait().filter(b -> b == ButtonType.YES).ifPresent(b -> {
            db.delete(t.id());
            reload();
        });
    }

    private void confirmDeleteMany(List<Txn> items) {
        if (items == null || items.isEmpty())
            return;
        if (items.size() == 1) {
            confirmDelete(items.get(0));
            return;
        }
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                "Delete " + items.size() + " selected entries? This can't be undone.",
                ButtonType.YES, ButtonType.NO);
        a.setTitle("Delete entries");
        a.setHeaderText(null);
        styled(a);
        a.showAndWait().filter(b -> b == ButtonType.YES).ifPresent(b -> {
            for (Txn t : items)
                db.delete(t.id());
            reload();
        });
    }

    private void exportCsv() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Export all entries");
        fc.setInitialFileName("kharchik-export.csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV file", "*.csv"));
        File f = fc.showSaveDialog(stage);
        if (f == null)
            return;
        try (PrintWriter w = new PrintWriter(f, StandardCharsets.UTF_8)) {
            w.println("Date,Type,Category,Member,Amount,Note");
            txns.stream().sorted(Comparator.comparing(Txn::date)).forEach(t -> w.println(String.join(",",
                    t.date().toString(), t.type(), t.category(),
                    "\"" + t.member().replace("\"", "\"\"") + "\"", plain(t.amount()),
                    "\"" + t.note().replace("\"", "\"\"") + "\"")));
        } catch (Exception e) {
            error("Could not save the file: " + e.getMessage());
        }
    }

    private void copyForWhatsApp(List<Txn> items) {
        DateTimeFormatter shortDay = DateTimeFormatter.ofPattern("dd MMM");
        List<String[]> rows = new ArrayList<>();
        double netTotal = 0;

        for (Txn t : items) {
            String date = t.date().format(shortDay);
            String mem = t.member().isBlank() ? "Shared" : t.member();
            String cat = t.category();
            String note = t.note().isBlank() ? "-" : t.note();
            if (note.length() > 18)
                note = note.substring(0, 17) + "…";
            String amt = signed(t);
            netTotal += t.type().equals("INCOME") ? t.amount() : -t.amount();

            if (familyMode)
                rows.add(new String[] { date, mem, cat, note, amt });
            else
                rows.add(new String[] { date, cat, note, amt });
        }

        String[] headers = familyMode
                ? new String[] { "Date", "Member", "Category", "Note", "Amount" }
                : new String[] { "Date", "Category", "Note", "Amount" };

        int cols = headers.length;
        int[] widths = new int[cols];
        for (int i = 0; i < cols; i++)
            widths[i] = headers[i].length();
        for (String[] r : rows)
            for (int i = 0; i < cols; i++)
                widths[i] = Math.max(widths[i], r[i].length());

        StringBuilder sb = new StringBuilder("```\n");
        for (int i = 0; i < cols; i++) {
            boolean right = (i == cols - 1);
            sb.append(String.format(right ? "%" + widths[i] + "s" : "%-" + widths[i] + "s", headers[i]));
            if (i < cols - 1)
                sb.append(" | ");
        }
        sb.append("\n");
        for (int i = 0; i < cols; i++) {
            sb.append("-".repeat(widths[i]));
            if (i < cols - 1)
                sb.append("-+-");
        }
        sb.append("\n");
        for (String[] r : rows) {
            for (int i = 0; i < cols; i++) {
                boolean right = (i == cols - 1);
                sb.append(String.format(right ? "%" + widths[i] + "s" : "%-" + widths[i] + "s", r[i]));
                if (i < cols - 1)
                    sb.append(" | ");
            }
            sb.append("\n");
        }
        for (int i = 0; i < cols; i++) {
            sb.append("-".repeat(widths[i]));
            if (i < cols - 1)
                sb.append("-+-");
        }
        sb.append("\nTotal: ").append(fmt(simpleMode ? Math.abs(netTotal) : netTotal)).append("\n```");

        ClipboardContent cc = new ClipboardContent();
        cc.putString(sb.toString());
        Clipboard.getSystemClipboard().setContent(cc);
    }// ---------------------------------------------------------------- budgets

    private Node budgetsPage() {
        Map<String, Double> budgets = db.budgets();
        List<Txn> list = inMonth(month);
        VBox rows = new VBox(18);
        double totalBudget = 0, totalSpent = 0;

        for (String cat : EXPENSE_CATS) {
            double spent = list.stream()
                    .filter(t -> t.type().equals("EXPENSE") && t.category().equals(cat))
                    .mapToDouble(Txn::amount).sum();
            double b = budgets.getOrDefault(cat, 0.0);
            if (b > 0) {
                totalBudget += b;
                totalSpent += spent;
            }

            Label name = new Label(catLabel(cat));
            name.getStyleClass().addAll("chip", catStyle(cat));
            String text;
            if (b <= 0)
                text = fmt(spent) + " spent · no limit";
            else if (spent > b)
                text = fmt(spent) + " / " + fmt(b) + " (over by " + fmt(spent - b) + ")";
            else
                text = fmt(spent) + " / " + fmt(b);
            Label amt = new Label(text);
            amt.getStyleClass().add(b > 0 && spent > b ? "neg" : "muted");
            Button set = ghost(b > 0 ? "✎  Edit" : "＋  Set limit");
            set.setOnAction(e -> budgetDialog(cat, budgets.getOrDefault(cat, 0.0)));

            ProgressBar pb = new ProgressBar(b > 0 ? Math.min(spent / b, 1.0) : 0);
            pb.setMaxWidth(Double.MAX_VALUE);
            if (b > 0 && spent > b)
                pb.getStyleClass().add("over");
            else if (b > 0 && spent / b >= 0.8)
                pb.getStyleClass().add("warn");

            HBox top = new HBox(12, name, hspacer(), amt, set);
            top.setAlignment(Pos.CENTER_LEFT);
            VBox item = new VBox(10, top, pb);
            item.getStyleClass().add("budget-row");
            rows.getChildren().add(item);
        }

        String summary = totalBudget > 0
                ? "◎  Total limits used: " + fmt(totalSpent) + " of " + fmt(totalBudget)
                : "◎  Set a monthly limit for any category to track your spending pace.";
        Label sum = new Label(summary);
        sum.getStyleClass().add("meta-pill");
        rows.getChildren().add(0, sum);

        ScrollPane sp = new ScrollPane(card("◎  MONTHLY BUDGETS", rows));
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return sp;
    }

    private void budgetDialog(String cat, double current) {
        TextInputDialog d = new TextInputDialog(current > 0 ? plain(current) : "");
        d.setTitle("Monthly limit");
        d.setHeaderText(catLabel(cat) + ": monthly limit in rupees. Enter 0 to remove it.");
        styled(d);
        d.showAndWait().ifPresent(s -> {
            double v = parse(s);
            if (v >= 0) {
                db.setBudget(cat, v);
                refresh();
            } else {
                error("Enter a number such as 5000.");
            }
        });
    }

    // ----------------------------------------------------------- add / edit UI

    private void editDialog(Txn ex) {
        Dialog<Txn> d = new Dialog<>();
        d.setTitle(ex == null ? "Add transaction" : "Edit transaction");
        d.setHeaderText(null);
        styled(d);

        boolean sheet = db.isDailySheet();

        ToggleButton exp = new ToggleButton("↘  Expense");
        ToggleButton inc = new ToggleButton(sheet ? "↗  Given" : "↗  Income");
        exp.getStyleClass().add("seg");
        inc.getStyleClass().add("seg");
        ToggleGroup tg = new ToggleGroup();
        exp.setToggleGroup(tg);
        inc.setToggleGroup(tg);
        tg.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null && a != null)
                a.setSelected(true);
        });
        (ex != null && ex.type().equals("INCOME") ? inc : exp).setSelected(true);
        HBox seg = new HBox(8, exp, inc);
        seg.setVisible(!db.isSimple());
        seg.setManaged(!db.isSimple());

        ComboBox<String> cat = new ComboBox<>();
        cat.setMaxWidth(Double.MAX_VALUE);
        Runnable fill = () -> {
            String prev = cat.getValue();
            cat.getItems().setAll(inc.isSelected() ? INCOME_CATS : EXPENSE_CATS);
            cat.setValue(cat.getItems().contains(prev) ? prev : cat.getItems().get(0));
        };
        fill.run();
        tg.selectedToggleProperty().addListener((o, a, b) -> fill.run());
        if (ex != null)
            cat.setValue(ex.category());

        TextField amt = new TextField(ex == null ? "" : plain(ex.amount()));
        amt.setPromptText("0");
        DatePicker dp = new DatePicker(ex == null ? (sheet && page == 0 ? selectedDate : LocalDate.now()) : ex.date());
        dp.setMaxWidth(Double.MAX_VALUE);
        TextField note = new TextField(ex == null ? "" : ex.note());
        note.setPromptText("What was it for? (optional)");

        boolean fam = db.isFamily();
        List<String> memberOpts = new ArrayList<>();
        memberOpts.add("Shared");
        if (fam)
            memberOpts.addAll(db.members());
        ComboBox<String> memberBox = new ComboBox<>(FXCollections.observableArrayList(memberOpts));
        memberBox.setMaxWidth(Double.MAX_VALUE);
        if (ex != null && !ex.member().isBlank()) {
            if (!memberOpts.contains(ex.member()))
                memberBox.getItems().add(ex.member());
            memberBox.setValue(ex.member());
        } else {
            memberBox.setValue(fam && !selectedMember.equals("All Members") && memberOpts.contains(selectedMember)
                    ? selectedMember
                    : "Shared");
        }

        VBox catField = field("CATEGORY", cat);
        VBox memberField = field("MEMBER", memberBox);
        memberField.setVisible(fam);
        memberField.setManaged(fam);
        VBox noteField = field("NOTE", note);

        VBox form = new VBox(14, seg, field("AMOUNT (₹)", amt), catField, memberField, field("DATE", dp), noteField);
        form.setPrefWidth(390);
        form.setPadding(new Insets(8, 4, 4, 4));

        ButtonType save = new ButtonType("Save", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(save).disableProperty().bind(Bindings.createBooleanBinding(
                () -> parse(amt.getText()) <= 0 || dp.getValue() == null,
                amt.textProperty(), dp.valueProperty()));

        d.setResultConverter(bt -> {
            if (bt != save)
                return null;
            dp.commitValue();
            return new Txn(ex == null ? 0 : ex.id(), dp.getValue(), inc.isSelected() ? "INCOME" : "EXPENSE",
                    cat.getValue(),
                    parse(amt.getText()),
                    note.getText().trim(),
                    fam ? memberBox.getValue() : "");
        });

        Platform.runLater(amt::requestFocus);
        d.showAndWait().ifPresent(t -> {
            if (ex == null)
                db.add(t);
            else
                db.update(t);
            if (sheet) {
                selectedDate = t.date();
                month = YearMonth.from(selectedDate);
            }
            reload();
        });
    }

    private VBox field(String label, Node n) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        return new VBox(6, l, n);
    }

    // ---------------------------------------------------------------- helpers

    private static String catLabel(String cat) {
        String icon = switch (cat) {
            case "Food" -> "☕";
            case "Transport" -> "➤";
            case "Shopping" -> "◈";
            case "Bills" -> "⚡";
            case "Entertainment" -> "▶";
            case "Health" -> "✚";
            case "Education" -> "✦";
            case "Business" -> "◆";
            case "Allowance" -> "₹";
            case "Salary" -> "★";
            case "Freelance" -> "❖";
            case "Gift" -> "✧";
            case "Daily" -> "◫";
            default -> "•";
        };
        return icon + "  " + cat;
    }

    private static String catStyle(String cat) {
        return switch (cat) {
            case "Food" -> "cat-amber";
            case "Transport" -> "cat-cyan";
            case "Shopping" -> "cat-pink";
            case "Bills" -> "cat-violet";
            case "Entertainment" -> "cat-coral";
            case "Health" -> "cat-mint";
            case "Education" -> "cat-indigo";
            case "Salary", "Freelance", "Business", "Allowance", "Gift" -> "cat-mint";
            default -> "cat-slate";
        };
    }

    private void loadProfiles() {
        loadingProfiles = true;
        profileBox.getItems().setAll(db.profiles());
        for (Profile p : profileBox.getItems()) {
            if (p.id() == db.profileId())
                profileBox.setValue(p);
        }
        loadingProfiles = false;
        prefs.putLong("profile", db.profileId());
    }

    private void profilesDialog() {
        Dialog<Void> d = new Dialog<>();
        d.setTitle("Profiles");
        d.setHeaderText(null);
        styled(d);

        ListView<Profile> list = new ListView<>(FXCollections.observableArrayList(db.profiles()));
        list.setPrefSize(390, 190);
        TextField name = new TextField();
        name.setPromptText("Name, e.g. Personal or College");
        HBox.setHgrow(name, Priority.ALWAYS);
        Label msg = new Label();
        msg.getStyleClass().add("neg");

        Button add = ghost("＋  Add");
        ComboBox<String> modeBox = new ComboBox<>(FXCollections.observableArrayList(
                "Standard", "Expenses only", "Daily Balance Sheet"));
        modeBox.setValue("Standard");
        modeBox.setMaxWidth(Double.MAX_VALUE);

        CheckBox familyCheck = new CheckBox("Family profile (multiple members)");

        Button mode = ghost("⇄  Apply mode");
        mode.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        mode.setOnAction(e -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            if (p == null)
                return;
            db.setMode(p.id(), modeBox.getSelectionModel().getSelectedIndex());
            list.getItems().setAll(db.profiles());
        });

        Button toggleFamily = ghost("⇄  Family on/off");
        toggleFamily.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        toggleFamily.setOnAction(e -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            if (p == null)
                return;
            db.setFamily(p.id(), !p.family());
            list.getItems().setAll(db.profiles());
        });

        Button membersBtn = ghost("◉  Members");
        membersBtn.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            return p == null || !p.family();
        }, list.getSelectionModel().selectedItemProperty()));
        membersBtn.setOnAction(e -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            if (p != null && p.family())
                membersDialog(p, d);
        });

        Button mergeBtn = ghost("⤵  Merge into Family");
        mergeBtn.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            return p == null || p.family();
        }, list.getSelectionModel().selectedItemProperty()));
        mergeBtn.setOnAction(e -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            if (p != null && !p.family()) {
                mergeDialog(p, d);
                list.getItems().setAll(db.profiles());
            }
        });
        list.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Profile p, boolean empty) {
                super.updateItem(p, empty);
                setText(empty || p == null ? null : "◉  " + p.name() + p.modeLabel());
            }
        });
        Button rename = ghost("✎  Rename");
        Button del = ghost("×  Delete");
        rename.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        del.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());

        add.setOnAction(e -> {
            String n = name.getText().trim();
            if (n.isEmpty()) {
                msg.setText("Type a name first.");
                return;
            }
            try {
                db.addProfile(n, modeBox.getSelectionModel().getSelectedIndex(), familyCheck.isSelected());
                name.clear();
                msg.setText("");
                list.getItems().setAll(db.profiles());
            } catch (RuntimeException ex) {
                msg.setText("That name is already used.");
            }
        });
        rename.setOnAction(e -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            String n = name.getText().trim();
            if (p == null || n.isEmpty()) {
                msg.setText("Type the new name first.");
                return;
            }
            try {
                db.renameProfile(p.id(), n);
                name.clear();
                msg.setText("");
                list.getItems().setAll(db.profiles());
            } catch (RuntimeException ex) {
                msg.setText("That name is already used.");
            }
        });
        del.setOnAction(e -> {
            Profile p = list.getSelectionModel().getSelectedItem();
            if (p == null)
                return;
            if (list.getItems().size() <= 1) {
                msg.setText("Keep at least one profile.");
                return;
            }
            Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                    "Delete " + p.name() + " and all of their entries? This can't be undone.",
                    ButtonType.YES, ButtonType.NO);
            a.setHeaderText(null);
            a.initOwner(d.getDialogPane().getScene().getWindow());
            a.getDialogPane().getStylesheets().add(css);
            if (a.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                db.deleteProfile(p.id());
                msg.setText("");
                list.getItems().setAll(db.profiles());
            }
        });

        VBox form = new VBox(12, list, new HBox(8, name, add), modeBox, familyCheck,
                new HBox(8, rename, del, mode),
                new HBox(8, toggleFamily, membersBtn, mergeBtn), msg);
        form.setPadding(new Insets(8, 4, 4, 4));
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();

        db.setProfile(db.profileId());
        loadProfiles();
        reload();
    }

    private void membersDialog(Profile family, Dialog<?> owner) {
        Dialog<Void> d = new Dialog<>();
        d.setTitle("Members — " + family.name());
        d.setHeaderText(null);
        d.initOwner(owner.getDialogPane().getScene().getWindow());
        d.getDialogPane().getStylesheets().add(css);

        ListView<String> list = new ListView<>(FXCollections.observableArrayList(db.members(family.id())));
        list.setPrefSize(340, 170);
        TextField name = new TextField();
        name.setPromptText("Member name (e.g. Mom, Dad, Miheer)");
        HBox.setHgrow(name, Priority.ALWAYS);
        Label msg = new Label();
        msg.getStyleClass().add("neg");

        Button add = ghost("＋  Add");
        Button remove = ghost("×  Remove");
        remove.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());

        add.setOnAction(e -> {
            String n = name.getText().trim();
            if (n.isEmpty() || n.equalsIgnoreCase("Shared") || n.equalsIgnoreCase("All Members")) {
                msg.setText("Enter a valid member name.");
                return;
            }
            try {
                db.addMember(family.id(), n);
                name.clear();
                msg.setText("");
                list.getItems().setAll(db.members(family.id()));
            } catch (RuntimeException ex) {
                msg.setText("That member already exists.");
            }
        });
        remove.setOnAction(e -> {
            String m = list.getSelectionModel().getSelectedItem();
            if (m != null) {
                db.removeMember(family.id(), m);
                list.getItems().setAll(db.members(family.id()));
            }
        });

        VBox form = new VBox(12, list, new HBox(8, name, add), remove, msg);
        form.setPadding(new Insets(8, 4, 4, 4));
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    private void mergeDialog(Profile source, Dialog<?> owner) {
        List<Profile> families = db.profiles().stream().filter(Profile::family).collect(Collectors.toList());
        if (families.isEmpty()) {
            Alert a = new Alert(Alert.AlertType.INFORMATION,
                    "Create a Family profile first, then merge \"" + source.name() + "\" into it.");
            a.setHeaderText(null);
            a.initOwner(owner.getDialogPane().getScene().getWindow());
            a.getDialogPane().getStylesheets().add(css);
            a.showAndWait();
            return;
        }

        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Merge \"" + source.name() + "\" into Family");
        d.setHeaderText(null);
        d.initOwner(owner.getDialogPane().getScene().getWindow());
        d.getDialogPane().getStylesheets().add(css);

        ComboBox<Profile> targetBox = new ComboBox<>(FXCollections.observableArrayList(families));
        targetBox.setValue(families.get(0));
        targetBox.setMaxWidth(Double.MAX_VALUE);

        TextField memberName = new TextField(source.name());
        CheckBox deleteOriginal = new CheckBox("Delete \"" + source.name() + "\" profile after merging");

        VBox form = new VBox(14,
                field("TARGET FAMILY PROFILE", targetBox),
                field("TAG ALL ENTRIES UNDER MEMBER NAME", memberName),
                deleteOriginal);
        form.setPrefWidth(360);
        form.setPadding(new Insets(8, 4, 4, 4));

        ButtonType merge = new ButtonType("Merge", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(merge, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(merge).disableProperty().bind(Bindings.createBooleanBinding(
                () -> memberName.getText().trim().isEmpty() || targetBox.getValue() == null,
                memberName.textProperty(), targetBox.valueProperty()));

        d.showAndWait().filter(bt -> bt == merge).ifPresent(bt -> {
            db.mergeIntoFamily(source.id(), targetBox.getValue().id(),
                    memberName.getText().trim(), deleteOriginal.isSelected());
        });
    }

    private boolean matchesMember(Txn t) {
        return !familyMode || selectedMember.equals("All Members")
                || selectedMember.equalsIgnoreCase(t.member().isBlank() ? "Shared" : t.member());
    }

    private List<Txn> inMonth(YearMonth m) {
        return txns.stream()
                .filter(t -> YearMonth.from(t.date()).equals(m))
                .filter(this::matchesMember)
                .collect(Collectors.toList());
    }

    private static double total(Collection<Txn> l, String type) {
        return l.stream().filter(t -> t.type().equals(type)).mapToDouble(Txn::amount).sum();
    }

    private String fmt(double v) {
        v = Math.round(v * 100.0) / 100.0;
        int digits = v == Math.rint(v) ? 0 : 2;
        money.setMinimumFractionDigits(digits);
        money.setMaximumFractionDigits(digits);
        return money.format(v);
    }

    private String signed(Txn t) {
        if (simpleMode && t.type().equals("EXPENSE"))
            return fmt(t.amount());
        return (t.type().equals("INCOME") ? "+ " : "- ") + fmt(t.amount());
    }

    private static String plain(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static double parse(String s) {
        try {
            double v = Double.parseDouble(s.trim().replace(",", "").replace("₹", ""));
            return Double.isFinite(v) && v >= 0 ? v : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    private VBox card(String title, Node content) {
        Label l = new Label(title);
        l.getStyleClass().add("card-title");
        VBox v = new VBox(14, l, content);
        v.getStyleClass().add("card");
        v.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(v, Priority.ALWAYS);
        return v;
    }

    private Label empty(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setMinHeight(110);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        return l;
    }

    private Button ghost(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("ghost-btn");
        return b;
    }

    private void styled(Dialog<?> d) {
        d.initOwner(stage);
        d.getDialogPane().getStylesheets().add(css);
    }

    private void error(String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR, msg);
        a.setHeaderText(null);
        styled(a);
        a.showAndWait();
    }

    private static Region hspacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private static Region vgap(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        return r;
    }
}