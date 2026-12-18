package com.kharchik;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

public class App extends Application {

    static final List<String> EXPENSE_CATS = List.of(
            "Food", "Transport", "Shopping", "Bills", "Entertainment", "Health", "Education", "Other");
    static final List<String> INCOME_CATS = List.of(
            "Salary", "Freelance", "Business", "Allowance", "Gift", "Other");

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy");
    private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("d MMM");
    private static final DateTimeFormatter MON = DateTimeFormatter.ofPattern("MMMM yyyy");
    private static final DateTimeFormatter SHEET_DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM");
    private static final Comparator<Txn> NEWEST_FIRST = Comparator.comparing(Txn::date).thenComparing(Txn::id)
            .reversed();

    private final NumberFormat money = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"));
    private final ObservableList<Txn> txns = FXCollections.observableArrayList();
    private final String[] titles = { "Dashboard", "Transactions", "Budgets", "Settings" };

    private final Label crumbPage = new Label("Dashboard");
    private final Label pageEyebrow = new Label();
    private final Label pageTitle = new Label();
    private final Label pageDesc = new Label();
    private final Label monthLabel = new Label();

    private final StackPane body = new StackPane();
    private final ComboBox<Profile> profileBox = new ComboBox<>();
    private final ComboBox<String> memberFilter = new ComboBox<>();
    private final Button todayBtn = ghost("Today");
    private final HBox dateControls = new HBox(10);
    private final HBox subBar = new HBox(16);
    private final List<ToggleButton> navTabs = new ArrayList<>();
    private final Preferences prefs = Preferences.userNodeForPackage(App.class);

    private Database db;
    private Stage stage;
    private String css;
    private boolean loadingProfiles = false;
    private boolean loadingMembers = false;
    private boolean updatingPicker = false;
    private final DatePicker jumpPicker = new DatePicker();
    private boolean simpleMode = false;
    private boolean dailySheetMode = false;
    private boolean familyMode = false;
    private String selectedMember = "All Members";
    private YearMonth month = YearMonth.from(today());
    private LocalDate selectedDate = today();
    private int page = 0;
    private long settingsSelectedProfileId = -1;
    private boolean refocusAmount = false;
    private final Set<Long> selectedIds = new HashSet<>();
    private String searchQuery = "";
    private String typeFilter = "All types";

    public static void main(String[] args) {
        System.setProperty("prism.lcdtext", "false");
        launch(args);
    }

    @Override
    public void start(Stage s) {
        stage = s;
        css = Objects.requireNonNull(getClass().getResource("/app.css")).toExternalForm();
        try {
            db = new Database();
        } catch (Exception e) {
            new Alert(Alert.AlertType.ERROR, "Could not open the database: " + e.getMessage()).showAndWait();
            Platform.exit();
            return;
        }

        // Fonts bundled in src/main/resources/ (Inter is used for all text, so it looks
        // the same on every PC)
        for (String f : new String[] { "Inter_18pt-Regular", "Inter_18pt-Bold" }) {
            try (var in = getClass().getResourceAsStream("/" + f + ".ttf")) {
                if (in != null)
                    Font.loadFont(in, 14);
            } catch (java.io.IOException ignored) {
            }
        }

        db.setProfile(prefs.getLong("profile", 1));
        settingsSelectedProfileId = db.profileId();
        loadProfiles();
        txns.setAll(db.all());

        // Row 1: Stacked Top Nav (brand + horizontal pill tabs — exact Figma layout)
        StackPane brandTile = new StackPane(Icons.icon("wallet", 22));
        brandTile.getStyleClass().add("brand-tile");
        Label brandName = new Label("Kharchik");
        brandName.getStyleClass().add("brand-name");
        Label brandDot = new Label(".");
        brandDot.getStyleClass().add("brand-dot");
        Label tagline = new Label("Personal finance");
        tagline.getStyleClass().add("muted");
        HBox brand = new HBox(12, brandTile, new VBox(2, new HBox(0, brandName, brandDot), tagline));
        brand.setAlignment(Pos.CENTER_LEFT);

        HBox navRow = new HBox(6);
        navRow.setAlignment(Pos.CENTER_LEFT);
        ToggleGroup nav = new ToggleGroup();
        String[] navIconNames = { "grid", "arrows", "target", "settings" };
        for (int i = 0; i < titles.length; i++) {
            ToggleButton b = new ToggleButton(titles[i]);
            b.getStyleClass().add("pill-tab");
            b.setGraphic(Icons.icon(navIconNames[i], 18));
            b.setToggleGroup(nav);
            final int idx = i;
            b.setOnAction(e -> switchPage(idx));
            if (i == 0)
                b.setSelected(true);
            navTabs.add(b);
            navRow.getChildren().add(b);
        }
        nav.selectedToggleProperty().addListener((o, old, now) -> {
            if (now == null && old != null)
                old.setSelected(true);
        });

        TitleBar titleBar = TitleBar.create(s, brand, navRow);
        VBox topNav = titleBar.topNav();

        // Row 2: Breadcrumb + Profile + New transaction
        Label crumbRoot = new Label("Workspace");
        crumbRoot.getStyleClass().add("muted");
        crumbPage.getStyleClass().add("crumb-active");
        HBox crumbs = new HBox(8, crumbRoot, Icons.icon("right", 14), crumbPage);
        crumbs.setAlignment(Pos.CENTER_LEFT);

        profileBox.getStyleClass().add("profile-combo");
        profileBox.setPrefWidth(195);
        profileBox.setOnAction(e -> {
            Profile p = profileBox.getValue();
            if (loadingProfiles || p == null || p.id() == db.profileId())
                return;
            db.setProfile(p.id());
            settingsSelectedProfileId = db.profileId();
            prefs.putLong("profile", db.profileId());
            selectedIds.clear();
            reload();
        });

        Button newTxn = new Button("New transaction");
        newTxn.setGraphic(Icons.icon("plus", 18));
        newTxn.getStyleClass().add("primary-btn");
        newTxn.setOnAction(e -> editDialog(null));

        HBox headerBar = new HBox(12, crumbs, hspacer(), profileBox, newTxn);
        headerBar.setAlignment(Pos.CENTER_LEFT);
        headerBar.getStyleClass().add("header-bar");

        // Shared sub-header (placed inside scroll view so it scrolls with content)
        Button prev = ghost("");
        prev.setGraphic(Icons.icon("left", 16));
        prev.getStyleClass().add("date-arrow");
        prev.setOnAction(e -> stepPeriod(-1));

        Button next = ghost("");
        next.setGraphic(Icons.icon("right", 16));
        next.getStyleClass().add("date-arrow");
        next.setOnAction(e -> stepPeriod(1));

        todayBtn.setOnAction(e -> {
            selectedDate = today();
            month = YearMonth.from(selectedDate);
            refresh();
        });

        monthLabel.getStyleClass().add("month-label");
        monthLabel.setGraphic(Icons.icon("calendar", 16));
        monthLabel.setGraphicTextGap(8);
        monthLabel.setMinWidth(148);
        monthLabel.setAlignment(Pos.CENTER);
        monthLabel.setCursor(Cursor.HAND);
        monthLabel.setTooltip(new Tooltip("Click to jump to any date"));

        jumpPicker.setOpacity(0);
        jumpPicker.setMouseTransparent(true);
        jumpPicker.setFocusTraversable(false);
        jumpPicker.setPrefWidth(148);
        jumpPicker.setMaxHeight(40);
        jumpPicker.setOnAction(e -> {
            if (updatingPicker)
                return;
            LocalDate picked = jumpPicker.getValue();
            if (picked == null)
                return;
            selectedDate = picked;
            month = YearMonth.from(picked);
            selectedIds.clear();
            refresh();
        });

        monthLabel.setOnMouseClicked(e -> {
            updatingPicker = true;
            jumpPicker.setValue(dailySheetMode && page == 0 ? selectedDate : month.atDay(1));
            updatingPicker = false;
            jumpPicker.show();
        });

        StackPane dateTrigger = new StackPane(jumpPicker, monthLabel);
        dateTrigger.setAlignment(Pos.CENTER);

        HBox datePill = new HBox(2, prev, dateTrigger, next);
        datePill.setAlignment(Pos.CENTER);
        datePill.getStyleClass().add("date-pill");
        datePill.setMinHeight(44);
        datePill.setPrefHeight(44);
        datePill.setMaxHeight(44);

        memberFilter.getStyleClass().add("profile-combo");
        memberFilter.setPrefWidth(160);
        memberFilter.setOnAction(e -> {
            String m = memberFilter.getValue();
            if (loadingMembers || m == null || m.equals(selectedMember))
                return;
            selectedMember = m;
            selectedIds.clear();
            refresh();
        });

        dateControls.getChildren().setAll(memberFilter, todayBtn, datePill);
        dateControls.setAlignment(Pos.CENTER_RIGHT);
        dateControls.setFillHeight(false);

        pageEyebrow.getStyleClass().add("eyebrow-accent");
        pageTitle.getStyleClass().add("page-title");
        pageDesc.getStyleClass().add("muted");
        subBar.getChildren().setAll(new VBox(3, pageEyebrow, pageTitle, pageDesc), hspacer(), dateControls);
        subBar.setAlignment(Pos.BOTTOM_LEFT);
        subBar.setFillHeight(false);

        // .content-wrap keeps headerBar at index 0 and body at index 1 (required by
        // Motion.java)
        VBox.setVgrow(body, Priority.ALWAYS);
        VBox mainCol = new VBox(headerBar, body);
        mainCol.getStyleClass().add("content-wrap");
        VBox.setVgrow(mainCol, Priority.ALWAYS);

        StackPane shell = new StackPane(new VBox(topNav, mainCol));
        shell.getStyleClass().add("app-shell");
        Platform.runLater(() -> Motion.attach(shell));

        Scene scene = new Scene(shell, 1080, 820);
        scene.getStylesheets().add(css);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN),
                () -> editDialog(null));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.LEFT, KeyCombination.SHORTCUT_DOWN),
                () -> stepPeriod(-1));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.RIGHT, KeyCombination.SHORTCUT_DOWN),
                () -> stepPeriod(1));

        var icon32 = getClass().getResourceAsStream("/icon-32.png");
        var iconFull = getClass().getResourceAsStream("/icon.png");
        if (icon32 != null)
            s.getIcons().add(new Image(icon32));
        if (iconFull != null)
            s.getIcons().add(new Image(iconFull));
        s.setTitle("Kharchik 1.0.3");
        s.setScene(scene);
        s.setMinWidth(780);
        s.setMinHeight(620);
        titleBar.attach(scene, shell);
        s.show();

        Theme.install(shell);
        UndoBar.install(shell);
        MacMenu.install(s, shell, this::refresh, this::exportCsv, () -> switchPage(3), () -> editDialog(null));
        refresh();
    }

    private void switchPage(int idx) {
        page = idx;
        selectedIds.clear();
        if (idx < navTabs.size())
            navTabs.get(idx).setSelected(true);
        refresh();
    }

    private void stepPeriod(int delta) {
        if (page == 3)
            return;
        selectedIds.clear();
        if (dailySheetMode && page == 0) {
            selectedDate = selectedDate.plusDays(delta);
            month = YearMonth.from(selectedDate);
        } else {
            month = month.plusMonths(delta);
        }
        refresh();
    }

    static LocalDate today() {
        return java.time.LocalDateTime.now().minusHours(4).toLocalDate();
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

    private Profile activeProfile() {
        return db.profiles().stream()
                .filter(p -> p.id() == db.profileId())
                .findFirst()
                .orElse(db.profiles().get(0));
    }

    private void refresh() {
        Profile active = activeProfile();
        simpleMode = active.simple();
        dailySheetMode = active.dailySheet();
        familyMode = active.family();

        crumbPage.setText(titles[page]);

        dateControls.setVisible(page != 3);
        dateControls.setManaged(page != 3);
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
        pageEyebrow.setText(page == 0 && !dailySheetMode && !simpleMode ? "YOUR MONEY AT A GLANCE"
                : page == 3 ? "WORKSPACE PREFERENCES" : active.name().toUpperCase());
        pageTitle.setText(page == 0
                ? (dailySheetMode ? "Daily passbook" : simpleMode ? "Spending overview" : "Monthly overview")
                : titles[page]);
        pageDesc.setText(switch (page) {
            case 0 -> dailySheetMode ? "Review each day’s entries and see how your balance carries forward."
                    : simpleMode ? "Track daily spending without logging income."
                            : "A clear view of what came in, what went out, and what’s left.";
            case 1 -> "Find, edit, and export entries in your ledger.";
            case 2 -> "Set category limits and see how much you’ve used.";
            default -> "Manage your profiles, family members, and appearance.";
        });
        boolean showToday = dayNav && !selectedDate.equals(today());
        todayBtn.setVisible(showToday);
        todayBtn.setManaged(showToday);

        Node content = switch (page) {
            case 0 -> dailySheetMode ? dailySheetDashboard() : dashboard();
            case 1 -> transactionsPage();
            case 2 -> budgetsPage();
            default -> settingsPage();
        };

        Label footer = new Label("Stored locally on this computer · ~/.kharchik/kharchik.db");
        footer.getStyleClass().add("footer-note");
        footer.setMaxWidth(Double.MAX_VALUE);

        VBox scrollBody = new VBox(20, subBar, content, footer);
        scrollBody.setPadding(new Insets(24, 28, 28, 28));
        ScrollPane sp = new ScrollPane(scrollBody);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        body.getChildren().setAll(sp);
    }

    // -------------------------------------------------------------- dashboard

    private Node dashboard() {
        List<Txn> list = inMonth(month);
        double inc = total(list, "INCOME");
        double exp = total(list, "EXPENSE");
        double bal = inc - exp;

        String pillText = simpleMode
                ? list.size() + (list.size() == 1 ? " expense logged" : " expenses logged")
                : (inc > 0 && bal >= 0 ? Math.round(bal / inc * 100) + "% of income remaining"
                        : bal < 0 ? "Spending exceeds income" : "Income minus expenses");

        // 1. Full-width pine hero card
        StackPane wallet = walletHero(
                simpleMode ? "Spent this month" : "Available balance",
                fmt(simpleMode ? exp : bal),
                pillText);

        // 2. Two equal stat cards side-by-side underneath hero
        VBox stat1, stat2;
        if (simpleMode) {
            int days = Math.max(1, month.equals(YearMonth.from(today()))
                    ? today().getDayOfMonth()
                    : month.lengthOfMonth());
            String top = list.stream().filter(t -> t.type().equals("EXPENSE"))
                    .collect(Collectors.groupingBy(Txn::category, Collectors.summingDouble(Txn::amount)))
                    .entrySet().stream().max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey).orElse("None yet");
            stat1 = statCard("Daily average", fmt(exp / days), false,
                    "Across " + days + (days == 1 ? " day" : " days"));
            stat2 = statCard("Top category", top, false, "By amount spent");
        } else {
            long incCount = list.stream().filter(t -> t.type().equals("INCOME")).count();
            long expCount = list.stream().filter(t -> t.type().equals("EXPENSE")).count();
            stat1 = statCard("Total income", fmt(inc), true,
                    incCount + (incCount == 1 ? " entry" : " entries") + " this month");
            stat2 = statCard("Total expenses", fmt(exp), false,
                    expCount + (expCount == 1 ? " entry" : " entries") + " this month");
        }
        stat1.setPrefWidth(0);
        stat2.setPrefWidth(0);
        HBox.setHgrow(stat1, Priority.ALWAYS);
        HBox.setHgrow(stat2, Priority.ALWAYS);
        HBox statsRow = new HBox(16, stat1, stat2);

        // 3. Quick add bar
        HBox quickAdd = quickAddBar(false);

        // 4. Full-width Cash flow stacked above full-width Spending breakdown
        XYChart.Series<String, Number> sInc = new XYChart.Series<>();
        XYChart.Series<String, Number> sExp = new XYChart.Series<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth m = month.minusMonths(i);
            List<Txn> l = inMonth(m);
            String lbl = m.format(DateTimeFormatter.ofPattern("MMM"));
            sInc.getData().add(new XYChart.Data<>(lbl, total(l, "INCOME")));
            sExp.getData().add(new XYChart.Data<>(lbl, total(l, "EXPENSE")));
        }
        Map<String, Double> byCat = list.stream()
                .filter(t -> t.type().equals("EXPENSE"))
                .collect(Collectors.groupingBy(Txn::category, Collectors.summingDouble(Txn::amount)));

        VBox cashFlow = Charts.cashFlowCard(sInc.getData(), sExp.getData(), !simpleMode);
        VBox spending = Charts.spendingCard(byCat, fmt(exp));

        // 5. Full-width Recent transactions card
        Label rTitle = new Label("Recent transactions");
        rTitle.getStyleClass().add("card-title");
        Label rSub = new Label("The latest entries in your ledger");
        rSub.getStyleClass().add("muted");
        Button viewAll = ghost("View all");
        viewAll.setGraphic(Icons.icon("right", 16));
        viewAll.setContentDisplay(ContentDisplay.RIGHT);
        viewAll.setOnAction(e -> switchPage(1));
        HBox rHead = new HBox(12, new VBox(2, rTitle, rSub), hspacer(), viewAll);
        rHead.setAlignment(Pos.CENTER_LEFT);

        VBox recent = new VBox(2);
        list.stream().sorted(NEWEST_FIRST).limit(5).forEach(t -> recent.getChildren().add(entryRow(t, false)));
        if (recent.getChildren().isEmpty())
            recent.getChildren().add(empty("No transactions match this view."));
        VBox recentCard = new VBox(12, rHead, recent);
        recentCard.getStyleClass().add("card");

        return new VBox(16, wallet, statsRow, quickAdd, cashFlow, spending, recentCard);
    }

    // ---------------------------------------------------- daily balance sheet

    private Node dailySheetDashboard() {
        List<Txn> visible = txns.stream().filter(this::matchesMember).toList();
        double opening = visible.stream().filter(t -> t.date().isBefore(selectedDate))
                .mapToDouble(t -> t.type().equals("INCOME") ? t.amount() : -t.amount()).sum();
        List<Txn> dayTxns = visible.stream().filter(t -> t.date().equals(selectedDate))
                .sorted(Comparator.comparingLong(Txn::id).reversed()).toList();
        double given = total(dayTxns, "INCOME");
        double spent = total(dayTxns, "EXPENSE");

        HBox summaryRow = new HBox(16,
                miniSummaryCard("Opening balance", fmt(opening)),
                miniSummaryCard("Given", fmt(given)),
                miniSummaryCard("Spent", fmt(spent)));

        HBox quickAdd = quickAddBar(true);

        // Selected day entries
        Label dTitle = new Label(selectedDate.format(SHEET_DAY));
        dTitle.getStyleClass().add("card-title");
        Label dSub = new Label("Entries for the selected day");
        dSub.getStyleClass().add("muted");
        Button copyDay = ghost("Copy day");
        copyDay.setDisable(dayTxns.isEmpty());
        copyDay.setOnAction(e -> {
            copyForWhatsApp(dayTxns);
            copyDay.setText("Copied");
            PauseTransition pt = new PauseTransition(Duration.seconds(1.5));
            pt.setOnFinished(ev -> copyDay.setText("Copy day"));
            pt.play();
        });
        HBox dHead = new HBox(12, new VBox(2, dTitle, dSub), hspacer(), copyDay);
        dHead.setAlignment(Pos.CENTER_LEFT);
        VBox dayList = new VBox(2);
        if (dayTxns.isEmpty())
            dayList.getChildren().add(empty("No entries on this day."));
        else
            dayTxns.forEach(t -> dayList.getChildren().add(entryRow(t, false)));
        VBox dayCard = new VBox(12, dHead, dayList);
        dayCard.getStyleClass().add("card");

        // Month by day
        YearMonth ym = YearMonth.from(selectedDate);
        double running = visible.stream().filter(t -> t.date().isBefore(ym.atDay(1)))
                .mapToDouble(t -> t.type().equals("INCOME") ? t.amount() : -t.amount()).sum();
        TreeMap<LocalDate, Double> byDay = new TreeMap<>();
        double monthSpent = 0;
        for (Txn t : visible) {
            if (!YearMonth.from(t.date()).equals(ym))
                continue;
            byDay.merge(t.date(), t.type().equals("INCOME") ? t.amount() : -t.amount(), Double::sum);
            if (t.type().equals("EXPENSE"))
                monthSpent += t.amount();
        }
        VBox mRows = new VBox(4);
        for (var e : byDay.entrySet()) {
            running += e.getValue();
            LocalDate day = e.getKey();
            Label dl = new Label(day.format(SHORT_DAY));
            Label bl = new Label(fmt(running));
            HBox r = new HBox(12, dl, hspacer(), bl);
            r.setAlignment(Pos.CENTER_LEFT);
            r.getStyleClass().add(day.equals(selectedDate) ? "day-active" : "sheet-row");
            r.setPadding(new Insets(10, 12, 10, 12));
            r.setCursor(Cursor.HAND);
            r.setOnMouseClicked(ev -> {
                selectedDate = day;
                refresh();
            });
            mRows.getChildren().add(0, r);
        }
        if (mRows.getChildren().isEmpty())
            mRows.getChildren().add(empty("No activity this month."));

        Label mTitle = new Label("Month by day");
        mTitle.getStyleClass().add("card-title");
        Label mSub = new Label(fmt(monthSpent) + " spent in " + ym.format(DateTimeFormatter.ofPattern("MMM")));
        mSub.getStyleClass().add("muted");
        VBox monthCard = new VBox(12, new VBox(2, mTitle, mSub), mRows);
        monthCard.getStyleClass().add("card");

        return new VBox(16, Passbook.header(visible, selectedDate, d -> {
            selectedDate = d;
            month = YearMonth.from(d);
            refresh();
        }), summaryRow, quickAdd, dayCard, monthCard);
    }

    private VBox miniSummaryCard(String label, String value) {
        Label l = new Label(label);
        l.getStyleClass().add("stat-label");
        Label v = new Label(value);
        v.getStyleClass().add("summary-val");
        VBox c = new VBox(6, l, v);
        c.getStyleClass().add("card");
        c.setPrefWidth(0);
        c.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(c, Priority.ALWAYS);
        return c;
    }

    private HBox quickAddBar(boolean sheetMode) {
        StackPane bolt = new StackPane(Icons.icon("bolt", 19));
        bolt.getStyleClass().add("quick-bolt");
        Label qt = new Label("Quick add");
        qt.getStyleClass().add("row-note");
        LocalDate targetDate = sheetMode ? selectedDate
                : (month.equals(YearMonth.from(today())) ? today() : month.atDay(1));
        Label qd = new Label(targetDate.format(SHORT_DAY));
        qd.getStyleClass().add("muted");
        HBox left = new HBox(10, bolt, new VBox(1, qt, qd));
        left.setAlignment(Pos.CENTER_LEFT);
        left.setMinWidth(Region.USE_PREF_SIZE);

        ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList(
                "Expense", sheetMode ? "Given" : "Income"));
        typeBox.setValue("Expense");
        typeBox.setMinWidth(104);
        typeBox.setVisible(!simpleMode);
        typeBox.setManaged(!simpleMode);

        TextField amtField = new TextField();
        amtField.setPromptText(sheetMode ? "Amounts, e.g. 12 + 40" : "₹ Amount");
        amtField.setPrefWidth(sheetMode ? 175 : 115);
        amtField.setMinWidth(95);

        ComboBox<String> catBox = new ComboBox<>(FXCollections.observableArrayList(EXPENSE_CATS));
        catBox.setValue("Food");
        catBox.setMinWidth(122);
        typeBox.setOnAction(e -> {
            boolean isInc = !typeBox.getValue().equals("Expense");
            catBox.getItems().setAll(isInc ? INCOME_CATS : EXPENSE_CATS);
            catBox.setValue(isInc ? (sheetMode ? "Allowance" : "Salary") : "Food");
        });

        List<String> memberOpts = new ArrayList<>();
        memberOpts.add("Shared");
        if (familyMode)
            memberOpts.addAll(db.members());
        ComboBox<String> memberBox = new ComboBox<>(FXCollections.observableArrayList(memberOpts));
        memberBox.setValue(familyMode && !selectedMember.equals("All Members") && memberOpts.contains(selectedMember)
                ? selectedMember
                : "Shared");
        memberBox.setMinWidth(110);
        memberBox.setVisible(familyMode);
        memberBox.setManaged(familyMode);

        TextField noteField = new TextField();
        noteField.setPromptText("Note (optional)");
        noteField.setMinWidth(110);
        HBox.setHgrow(noteField, Priority.ALWAYS);

        Button addBtn = new Button("Add entry");
        addBtn.setGraphic(Icons.icon("plus", 16));
        addBtn.getStyleClass().add("primary-btn");
        addBtn.setMinWidth(Region.USE_PREF_SIZE);

        Runnable submit = () -> {
            List<Double> vals = parseMany(amtField.getText());
            if (vals == null || (!sheetMode && vals.size() > 1)) {
                amtField.requestFocus();
                return;
            }
            String type = (!simpleMode && !typeBox.getValue().equals("Expense")) ? "INCOME" : "EXPENSE";
            refocusAmount = true;
            for (double v : vals) {
                db.add(new Txn(0, targetDate, type, catBox.getValue(), v, noteField.getText().trim(),
                        familyMode ? memberBox.getValue() : ""));
            }
            reload();
        };
        addBtn.setOnAction(e -> submit.run());
        amtField.setOnAction(e -> submit.run());
        noteField.setOnAction(e -> submit.run());

        HBox bar = new HBox(10, left, typeBox, amtField, catBox, memberBox, noteField, addBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("quick-bar");
        if (refocusAmount) {
            refocusAmount = false;
            Platform.runLater(amtField::requestFocus);
        }
        return bar;
    }

    private StackPane walletHero(String title, String value, String subtitle) {
        Label t = new Label(title);
        t.setGraphic(Icons.icon("wallet", 18));
        t.setGraphicTextGap(8);
        t.getStyleClass().add("wallet-label");
        Label v = new Label(value);
        v.getStyleClass().add("wallet-value");
        Label s = new Label(subtitle);
        s.getStyleClass().add("wallet-pill");

        VBox text = new VBox(8, t, v, s);
        text.setAlignment(Pos.CENTER_LEFT);
        text.setMaxWidth(520);
        StackPane.setAlignment(text, Pos.CENTER_LEFT);

        Node coin = Engraving.node();
        StackPane box = new StackPane(coin, text);
        box.getStyleClass().add("wallet-hero");

        Rectangle clip = new Rectangle();
        clip.setArcWidth(32);
        clip.setArcHeight(32);
        clip.widthProperty().bind(box.widthProperty());
        clip.heightProperty().bind(box.heightProperty());
        box.setClip(clip);

        Fx.countUp(v);
        return box;
    }

    private VBox statCard(String label, String value, boolean income, String detail) {
        StackPane ic = new StackPane(Icons.icon(income ? "incoming" : "outgoing", 19));
        ic.getStyleClass().addAll("stat-icon", income ? "icon-mint" : "icon-coral");
        Label l = new Label(label);
        l.getStyleClass().add("stat-label");
        HBox top = new HBox(12, ic, l);
        top.setAlignment(Pos.CENTER_LEFT);

        Label v = new Label(value);
        v.getStyleClass().add("stat-value");
        Label d = new Label(detail);
        d.getStyleClass().add("muted");

        Region grow = new Region();
        VBox.setVgrow(grow, Priority.ALWAYS);
        VBox card = new VBox(8, top, grow, new VBox(2, v, d));
        card.getStyleClass().addAll("card", "stat-card");
        return card;
    }

    private HBox entryRow(Txn t, boolean selectable) {
        boolean inc = t.type().equals("INCOME");
        StackPane chip = new StackPane(Icons.icon(inc ? "incoming" : catIcon(t.category()), 17));
        chip.getStyleClass().addAll("row-icon", inc ? "cat-amber" : catStyle(t.category()));

        Label note = new Label(t.note().isBlank() ? t.category() : t.note());
        note.getStyleClass().add("row-note");
        VBox who = new VBox(2, note);
        if (familyMode) {
            Label mem = new Label(t.member().isBlank() ? "Shared" : t.member());
            mem.getStyleClass().add("muted");
            who.getChildren().add(mem);
        }
        HBox left = new HBox(12, chip, who);
        left.setAlignment(Pos.CENTER_LEFT);

        Label cat = new Label(t.category());
        cat.getStyleClass().add("muted");
        cat.setPrefWidth(125);
        cat.setMinWidth(95);
        Label date = new Label(t.date().format(SHORT_DAY));
        date.getStyleClass().add("muted");
        date.setPrefWidth(76);
        date.setMinWidth(68);
        Label amt = new Label(signed(t));
        amt.getStyleClass().add(inc ? "pos" : "neg");
        amt.setPrefWidth(110);
        amt.setMinWidth(95);
        amt.setAlignment(Pos.CENTER_RIGHT);

        HBox clickArea = new HBox(14, left, hspacer(), cat, date, amt);
        clickArea.setAlignment(Pos.CENTER_LEFT);
        clickArea.getStyleClass().add("activity-row");
        clickArea.setOnMouseClicked(e -> editDialog(t));
        HBox.setHgrow(clickArea, Priority.ALWAYS);

        if (!selectable)
            return clickArea;

        CheckBox cb = new CheckBox();
        cb.setSelected(selectedIds.contains(t.id()));
        cb.setOnAction(e -> {
            if (cb.isSelected())
                selectedIds.add(t.id());
            else
                selectedIds.remove(t.id());
            refresh();
        });
        HBox wrap = new HBox(8, cb, clickArea);
        wrap.setAlignment(Pos.CENTER_LEFT);
        return wrap;
    }

    // ----------------------------------------------------------- transactions

    private Node transactionsPage() {
        List<Txn> current = inMonth(month).stream().sorted(NEWEST_FIRST).toList();

        TextField search = new TextField(searchQuery);
        search.setPromptText(familyMode
                ? "Search notes, categories, dates, or members"
                : "Search notes, categories, or dates (e.g. 18 Dec, 18/12)");
        HBox.setHgrow(search, Priority.ALWAYS);
        HBox searchWrap = new HBox(8, Icons.icon("search", 17), search);
        searchWrap.setAlignment(Pos.CENTER_LEFT);
        searchWrap.getStyleClass().add("search-wrap");
        HBox.setHgrow(searchWrap, Priority.ALWAYS);

        ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(
                "All types", "Expense", dailySheetMode ? "Given" : "Income"));
        type.setValue(typeFilter);
        type.setVisible(!simpleMode);
        type.setManaged(!simpleMode);

        Button export = ghost("Export CSV");
        export.setGraphic(Icons.icon("download", 17));
        export.setOnAction(e -> exportCsv());

        HBox tools = new HBox(10, searchWrap, type, export);
        tools.setAlignment(Pos.CENTER_LEFT);

        Label countLbl = new Label();
        countLbl.getStyleClass().add("muted");
        HBox sub = new HBox(10, countLbl, hspacer());
        sub.setAlignment(Pos.CENTER_LEFT);
        VBox rows = new VBox(2);

        Runnable renderList = () -> {
            String q = searchQuery.toLowerCase().trim();
            List<Txn> filtered = current.stream().filter(t -> (simpleMode || typeFilter.equals("All types")
                    || (typeFilter.equals("Expense") && t.type().equals("EXPENSE"))
                    || (!typeFilter.equals("Expense") && t.type().equals("INCOME")))
                    && (q.isEmpty() || t.note().toLowerCase().contains(q)
                            || t.category().toLowerCase().contains(q)
                            || t.member().toLowerCase().contains(q)
                            || matchesDate(t.date(), q)))
                    .toList();
            List<Txn> selRows = filtered.stream().filter(t -> selectedIds.contains(t.id())).toList();

            countLbl.setText(filtered.size() + (filtered.size() == 1 ? " transaction" : " transactions")
                    + (selRows.isEmpty() ? "" : " · " + selRows.size() + " selected"));
            sub.getChildren().setAll(countLbl, hspacer());
            if (!selRows.isEmpty()) {
                Button copy = ghost("Copy selected");
                copy.setOnAction(e -> {
                    copyForWhatsApp(selRows);
                    copy.setText("Copied");
                    PauseTransition pt = new PauseTransition(Duration.seconds(1.5));
                    pt.setOnFinished(ev -> copy.setText("Copy selected"));
                    pt.play();
                });
                Button del = ghost("Delete selected");
                del.getStyleClass().add("ghost-clay");
                del.setOnAction(e -> confirmDeleteMany(selRows));
                sub.getChildren().addAll(copy, del);
            }
            rows.getChildren().clear();
            if (filtered.isEmpty())
                rows.getChildren().add(empty("No transactions match this view."));
            else
                filtered.forEach(t -> rows.getChildren().add(entryRow(t, true)));
        };

        search.textProperty().addListener((o, a, b) -> {
            searchQuery = b;
            selectedIds.clear();
            renderList.run();
        });
        type.setOnAction(e -> {
            typeFilter = type.getValue();
            selectedIds.clear();
            renderList.run();
        });
        renderList.run();

        VBox card = new VBox(14, tools, sub, rows);
        card.getStyleClass().add("card");
        return card;
    }

    // ---------------------------------------------------------------- budgets

    private Node budgetsPage() {
        Map<String, Double> budgets = db.budgets();
        List<Txn> list = inMonth(month);
        double planned = EXPENSE_CATS.stream().mapToDouble(c -> budgets.getOrDefault(c, 0.0)).sum();
        double tracked = list.stream()
                .filter(t -> t.type().equals("EXPENSE") && budgets.getOrDefault(t.category(), 0.0) > 0)
                .mapToDouble(Txn::amount).sum();

        Label heroCap = new Label("Total category limits used");
        heroCap.getStyleClass().add("wallet-label");
        Label heroVal = new Label(fmt(tracked));
        heroVal.getStyleClass().add("budget-hero-val");
        Label heroOf = new Label(" of " + fmt(planned));
        heroOf.getStyleClass().add("budget-hero-of");
        HBox heroLine = new HBox(4, heroVal, heroOf);
        heroLine.setAlignment(Pos.BASELINE_LEFT);
        VBox hero = new VBox(6, heroCap, heroLine);
        hero.getStyleClass().add("budget-hero");

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(16);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50);
        grid.getColumnConstraints().addAll(c1, c2);

        for (int i = 0; i < EXPENSE_CATS.size(); i++) {
            String cat = EXPENSE_CATS.get(i);
            double spent = list.stream().filter(t -> t.type().equals("EXPENSE") && t.category().equals(cat))
                    .mapToDouble(Txn::amount).sum();
            double limit = budgets.getOrDefault(cat, 0.0);
            boolean over = limit > 0 && spent > limit;

            StackPane ic = new StackPane(Icons.icon(catIcon(cat), 18));
            ic.getStyleClass().addAll("row-icon", catStyle(cat));
            Label name = new Label(cat);
            name.getStyleClass().addAll("card-title", "card-title-sm");
            Button btn = ghost(limit > 0 ? "Edit limit" : "Set limit");
            btn.setOnAction(e -> budgetDialog(cat, limit));
            HBox top = new HBox(12, ic, name, hspacer(), btn);
            top.setAlignment(Pos.CENTER_LEFT);

            String statusText = limit > 0
                    ? fmt(spent) + " spent of " + fmt(limit) + (over ? " · " + fmt(spent - limit) + " over limit" : "")
                    : fmt(spent) + " spent · No limit set";
            Label status = new Label(statusText);
            status.getStyleClass().add(over ? "clay-text" : "muted");

            VBox card = new VBox(12, top, status);
            if (limit > 0) {
                ProgressBar pb = new ProgressBar(Math.min(1.0, spent / limit));
                pb.setMaxWidth(Double.MAX_VALUE);
                if (over)
                    pb.getStyleClass().add("over");
                card.getChildren().add(pb);
            }
            card.getStyleClass().add("card");
            grid.add(card, i % 2, i / 2);
        }

        return new VBox(16, hero, grid);
    }

    // --------------------------------------------------------------- settings

    private Node settingsPage() {
        List<Profile> all = db.profiles();
        Profile selected = all.stream().filter(p -> p.id() == settingsSelectedProfileId).findFirst()
                .orElse(activeProfile());
        settingsSelectedProfileId = selected.id();

        Label pTitle = new Label("Ledger profiles");
        pTitle.getStyleClass().add("card-title");
        Label pSub = new Label("Keep independent ledgers or share one with family.");
        pSub.getStyleClass().add("muted");
        Button newProfBtn = ghost("New profile");
        newProfBtn.setGraphic(Icons.icon("plus", 16));
        newProfBtn.setOnAction(e -> newProfileDialog());
        HBox pHead = new HBox(12, new VBox(2, pTitle, pSub), hspacer(), newProfBtn);
        pHead.setAlignment(Pos.TOP_LEFT);

        VBox pList = new VBox(8);
        for (Profile p : all) {
            Label nm = new Label(p.name());
            nm.getStyleClass().add("row-note");
            String modeTxt = (p.dailySheet() ? "Daily balance sheet" : p.simple() ? "Expenses only" : "Standard")
                    + (p.family() ? " · Family" : "");
            Label md = new Label(modeTxt);
            md.getStyleClass().add("muted");
            HBox item = new HBox(12, Icons.icon(p.family() ? "people" : "wallet", 19), new VBox(2, nm, md), hspacer());
            if (p.id() == db.profileId()) {
                Label act = new Label("Active");
                act.getStyleClass().add("active-pill");
                item.getChildren().add(act);
            }
            item.setAlignment(Pos.CENTER_LEFT);
            item.getStyleClass().addAll("profile-item", p.id() == selected.id() ? "profile-item-selected" : "");
            item.setOnMouseClicked(e -> {
                settingsSelectedProfileId = p.id();
                refresh();
            });
            pList.getChildren().add(item);
        }

        TextField nameFld = new TextField(selected.name());
        ComboBox<String> modeBox = new ComboBox<>(FXCollections.observableArrayList(
                "Standard", "Expenses only", "Daily balance sheet"));
        modeBox.getSelectionModel().select(selected.mode());
        modeBox.setMaxWidth(Double.MAX_VALUE);
        CheckBox famChk = new CheckBox("Family ledger with multiple members");
        famChk.setSelected(selected.family());
        Label err = new Label();
        err.getStyleClass().add("clay-text");
        Button saveProf = new Button("Save profile");
        saveProf.getStyleClass().add("primary-btn");
        saveProf.setOnAction(e -> {
            String n = nameFld.getText().trim();
            if (n.isEmpty()) {
                err.setText("Enter a unique profile name.");
                return;
            }
            try {
                if (!n.equals(selected.name()))
                    db.renameProfile(selected.id(), n);
                db.setMode(selected.id(), modeBox.getSelectionModel().getSelectedIndex());
                db.setFamily(selected.id(), famChk.isSelected());
                loadProfiles();
                reload();
            } catch (RuntimeException ex) {
                err.setText("That name is already used.");
            }
        });

        VBox profilesCard = new VBox(16, pHead, pList,
                field("Profile name", nameFld), field("Ledger mode", modeBox), famChk, err, saveProf);

        if (selected.family()) {
            Label fmTitle = new Label("Family members");
            fmTitle.getStyleClass().add("row-note");
            Label fmDesc = new Label("Shared entries aren’t assigned to one member.");
            fmDesc.getStyleClass().add("muted");
            VBox fmList = new VBox(8);
            for (String m : db.members(selected.id())) {
                Button rem = ghost("Remove");
                rem.setOnAction(e -> {
                    db.removeMember(selected.id(), m);
                    refresh();
                });
                HBox mr = new HBox(10, new Label(m), hspacer(), rem);
                mr.setAlignment(Pos.CENTER_LEFT);
                fmList.getChildren().add(mr);
            }
            TextField newMem = new TextField();
            newMem.setPromptText("Member name");
            HBox.setHgrow(newMem, Priority.ALWAYS);
            Button addMem = ghost("Add member");
            addMem.setOnAction(e -> {
                String m = newMem.getText().trim();
                if (m.isEmpty() || m.equalsIgnoreCase("Shared") || m.equalsIgnoreCase("All Members"))
                    return;
                try {
                    db.addMember(selected.id(), m);
                    refresh();
                } catch (RuntimeException ignored) {
                }
            });
            profilesCard.getChildren().addAll(new Separator(), fmTitle, fmDesc, fmList, new HBox(8, newMem, addMem));
        }

        HBox actions = new HBox(10);
        if (selected.id() != db.profileId()) {
            Button sw = ghost("Switch to ledger");
            sw.setOnAction(e -> {
                db.setProfile(selected.id());
                prefs.putLong("profile", db.profileId());
                loadProfiles();
                reload();
            });
            actions.getChildren().add(sw);
        }
        if (!selected.family() && all.stream().anyMatch(Profile::family)) {
            Button merge = ghost("Merge into family");
            merge.setOnAction(e -> mergeDialog(selected));
            actions.getChildren().add(merge);
        }
        if (all.size() > 1) {
            Button del = ghost("Delete profile");
            del.getStyleClass().add("ghost-clay");
            del.setOnAction(e -> {
                Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                        "Delete " + selected.name() + ", its entries, and its budget limits? This cannot be undone.",
                        ButtonType.YES, ButtonType.NO);
                a.setHeaderText(null);
                styled(a);
                if (a.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
                    db.deleteProfile(selected.id());
                    settingsSelectedProfileId = db.profileId();
                    loadProfiles();
                    reload();
                }
            });
            actions.getChildren().add(del);
        }
        if (!actions.getChildren().isEmpty())
            profilesCard.getChildren().addAll(new Separator(), actions);
        profilesCard.getStyleClass().add("card");

        Label aTitle = new Label("Appearance");
        aTitle.getStyleClass().add("card-title");
        Label aSub = new Label("Choose how Kharchik looks.");
        aSub.getStyleClass().add("muted");
        HBox themeBtns = new HBox(8);
        String curTheme = Theme.getMode();
        for (String opt : new String[] { "Light", "Dark", "Auto" }) {
            Button b = ghost(opt);
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
            if (opt.equals(curTheme))
                b.getStyleClass().add("seg-active");
            b.setOnAction(e -> {
                Theme.setMode(opt);
                refresh();
            });
            themeBtns.getChildren().add(b);
        }
        Label aNote = new Label("Auto uses dark mode from 6 pm to 6 am, local time.");
        aNote.getStyleClass().add("muted");
        VBox appearanceCard = new VBox(12, new VBox(2, aTitle, aSub), themeBtns, aNote);
        appearanceCard.getStyleClass().add("card");

        Label prTitle = new Label("Privacy & data");
        prTitle.getStyleClass().add("card-title");
        Label prBody = new Label(
                "Your entries are stored locally on this computer in ~/.kharchik/kharchik.db with automatic daily backups (last 7 kept). Nothing is uploaded.");
        prBody.getStyleClass().add("muted");
        prBody.setWrapText(true);
        VBox privacyCard = new VBox(8, prTitle, prBody);
        privacyCard.getStyleClass().add("card");

        return new VBox(16, profilesCard, appearanceCard, privacyCard);
    }

    // --------------------------------------------------------------- dialogs

    private void newProfileDialog() {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("New ledger profile");
        d.setHeaderText(null);
        styled(d);
        TextField name = new TextField();
        name.setPromptText("e.g. College expenses");
        ComboBox<String> modeBox = new ComboBox<>(FXCollections.observableArrayList(
                "Standard", "Expenses only", "Daily balance sheet"));
        modeBox.setValue("Standard");
        modeBox.setMaxWidth(Double.MAX_VALUE);
        CheckBox fam = new CheckBox("Family ledger with multiple members");
        VBox form = new VBox(14, field("Profile name", name), field("Ledger mode", modeBox), fam);
        form.setPrefWidth(360);
        ButtonType create = new ButtonType("Create profile", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(create, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(create).disableProperty().bind(
                Bindings.createBooleanBinding(() -> name.getText().trim().isEmpty(), name.textProperty()));
        Platform.runLater(name::requestFocus);
        d.showAndWait().filter(bt -> bt == create).ifPresent(bt -> {
            try {
                db.addProfile(name.getText().trim(), modeBox.getSelectionModel().getSelectedIndex(), fam.isSelected());
                loadProfiles();
                refresh();
            } catch (RuntimeException ex) {
                error("That profile name is already used.");
            }
        });
    }

    private void mergeDialog(Profile source) {
        List<Profile> families = db.profiles().stream().filter(Profile::family).toList();
        if (families.isEmpty())
            return;
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Merge \"" + source.name() + "\" into Family");
        d.setHeaderText(null);
        styled(d);
        ComboBox<Profile> targetBox = new ComboBox<>(FXCollections.observableArrayList(families));
        targetBox.setValue(families.get(0));
        targetBox.setMaxWidth(Double.MAX_VALUE);
        TextField memberName = new TextField(source.name());
        CheckBox delOrig = new CheckBox("Delete the source profile after copying");
        VBox form = new VBox(14, field("Family ledger", targetBox), field("Assign to member", memberName), delOrig);
        form.setPrefWidth(360);
        ButtonType merge = new ButtonType("Merge entries", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(merge, ButtonType.CANCEL);
        d.getDialogPane().lookupButton(merge).disableProperty().bind(Bindings.createBooleanBinding(
                () -> memberName.getText().trim().isEmpty() || targetBox.getValue() == null,
                memberName.textProperty(), targetBox.valueProperty()));
        d.showAndWait().filter(bt -> bt == merge).ifPresent(bt -> {
            db.mergeIntoFamily(source.id(), targetBox.getValue().id(), memberName.getText().trim(),
                    delOrig.isSelected());
            settingsSelectedProfileId = targetBox.getValue().id();
            loadProfiles();
            reload();
        });
    }

    private void budgetDialog(String cat, double current) {
        TextInputDialog d = new TextInputDialog(current > 0 ? plain(current) : "");
        d.setTitle(cat + " monthly limit");
        d.setHeaderText("Limit in rupees. Enter 0 to remove it.");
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

    private void editDialog(Txn ex) {
        Dialog<Txn> d = new Dialog<>();
        d.setTitle(ex == null ? "Add transaction" : "Edit transaction");
        d.setHeaderText(null);
        styled(d);
        boolean sheet = db.isDailySheet();

        ToggleButton exp = new ToggleButton("Expense");
        exp.setGraphic(Icons.icon("outgoing", 16));
        ToggleButton inc = new ToggleButton(sheet ? "Given" : "Income");
        inc.setGraphic(Icons.icon("incoming", 16));
        exp.getStyleClass().add("ghost-btn");
        inc.getStyleClass().add("ghost-btn");
        exp.setMaxWidth(Double.MAX_VALUE);
        inc.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(exp, Priority.ALWAYS);
        HBox.setHgrow(inc, Priority.ALWAYS);
        ToggleGroup tg = new ToggleGroup();
        exp.setToggleGroup(tg);
        inc.setToggleGroup(tg);
        Runnable styleSeg = () -> {
            exp.getStyleClass().remove("seg-active");
            inc.getStyleClass().remove("seg-active");
            (inc.isSelected() ? inc : exp).getStyleClass().add("seg-active");
        };
        tg.selectedToggleProperty().addListener((o, a, b) -> {
            if (b == null && a != null)
                a.setSelected(true);
            styleSeg.run();
        });
        (ex != null && ex.type().equals("INCOME") ? inc : exp).setSelected(true);
        styleSeg.run();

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
        amt.setPromptText("0.00");
        DatePicker dp = new DatePicker(ex == null ? (sheet && page == 0 ? selectedDate : today()) : ex.date());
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
        VBox memberField = field("Member", memberBox);
        memberField.setVisible(fam);
        memberField.setManaged(fam);

        VBox form = new VBox(14, seg, field("Amount (₹)", amt),
                new HBox(10, field("Category", cat), field("Date", dp)),
                field("Note", note), memberField);
        form.setPrefWidth(400);

        ButtonType save = new ButtonType("Save entry", ButtonBar.ButtonData.OK_DONE);
        ButtonType delete = new ButtonType("Delete", ButtonBar.ButtonData.LEFT);
        d.getDialogPane().setContent(form);
        if (ex != null)
            d.getDialogPane().getButtonTypes().addAll(delete, save, ButtonType.CANCEL);
        else
            d.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        d.getDialogPane().lookupButton(save).disableProperty().bind(Bindings.createBooleanBinding(
                () -> parse(amt.getText()) <= 0 || dp.getValue() == null,
                amt.textProperty(), dp.valueProperty()));

        d.setResultConverter(bt -> {
            if (bt == delete && ex != null) {
                Platform.runLater(() -> confirmDeleteMany(List.of(ex)));
                return null;
            }
            if (bt != save)
                return null;
            dp.commitValue();
            return new Txn(ex == null ? 0 : ex.id(), dp.getValue(), inc.isSelected() ? "INCOME" : "EXPENSE",
                    cat.getValue(), parse(amt.getText()), note.getText().trim(), fam ? memberBox.getValue() : "");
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

    private void confirmDeleteMany(List<Txn> items) {
        if (items == null || items.isEmpty())
            return;
        Alert a = new Alert(Alert.AlertType.CONFIRMATION,
                items.size() == 1 ? "Delete this entry? You can undo right after."
                        : "Delete " + items.size() + " selected entries? You can undo right after.",
                ButtonType.YES, ButtonType.NO);
        a.setTitle("Delete");
        a.setHeaderText(null);
        styled(a);
        a.showAndWait().filter(b -> b == ButtonType.YES).ifPresent(b -> {
            long pid = db.profileId();
            for (Txn t : items)
                db.delete(t.id());
            selectedIds.clear();
            UndoBar.offer(items.size() == 1 ? "Transaction deleted." : items.size() + " transactions deleted.", () -> {
                for (Txn t : items)
                    db.restore(t, pid);
                reload();
            });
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
        StringBuilder sb = new StringBuilder(activeProfile().name() + " · " + month.format(MON) + "\n");
        double net = 0;
        for (Txn t : items) {
            net += t.type().equals("INCOME") ? t.amount() : -t.amount();
            sb.append(t.date().format(SHORT_DAY)).append(" · ")
                    .append(t.note().isBlank() ? t.category() : t.note())
                    .append(familyMode ? " (" + (t.member().isBlank() ? "Shared" : t.member()) + ")" : "")
                    .append(" · ").append(signed(t)).append("\n");
        }
        sb.append("Net: ").append(fmt(net));
        ClipboardContent cc = new ClipboardContent();
        cc.putString(sb.toString());
        Clipboard.getSystemClipboard().setContent(cc);
    }

    // ---------------------------------------------------------------- helpers

    private void loadProfiles() {
        loadingProfiles = true;
        profileBox.getItems().setAll(db.profiles());
        for (Profile p : profileBox.getItems())
            if (p.id() == db.profileId())
                profileBox.setValue(p);
        loadingProfiles = false;
        prefs.putLong("profile", db.profileId());
    }

    private boolean matchesMember(Txn t) {
        return !familyMode || selectedMember.equals("All Members")
                || selectedMember.equalsIgnoreCase(t.member().isBlank() ? "Shared" : t.member());
    }

    private static boolean matchesDate(LocalDate d, String q) {
        return d.toString().contains(q)
                || d.format(DAY).toLowerCase().contains(q)
                || d.format(SHEET_DAY).toLowerCase().contains(q)
                || d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")).contains(q)
                || d.format(DateTimeFormatter.ofPattern("d/M/yyyy")).contains(q)
                || d.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")).contains(q);
    }

    private List<Txn> inMonth(YearMonth m) {
        return txns.stream().filter(t -> YearMonth.from(t.date()).equals(m)).filter(this::matchesMember).toList();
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
        return (t.type().equals("INCOME") ? "+" : "−") + fmt(t.amount());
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

    private static String catIcon(String cat) {
        return switch (cat) {
            case "Food" -> "food";
            case "Transport" -> "transport";
            case "Shopping" -> "bag";
            case "Bills", "Education" -> "receipt";
            case "Entertainment" -> "spark";
            case "Health" -> "plus";
            default -> "wallet";
        };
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
            default -> "cat-slate";
        };
    }

    private VBox field(String label, Node n) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        VBox v = new VBox(6, l, n);
        HBox.setHgrow(v, Priority.ALWAYS);
        return v;
    }

    private Label empty(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setMinHeight(90);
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
}