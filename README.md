# ◈ Kharchik

**A fast, private, offline desktop expense tracker — built for individuals and families.**

No accounts. No subscriptions. No Java installation required.

[![Download Latest Release](https://img.shields.io/badge/Download-Latest%20Release-7c5cff?style=for-the-badge&logo=github)](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Windows%20%7C%20macOS-00c6ff?style=for-the-badge)](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)
[![Java 21](https://img.shields.io/badge/Built%20With-Java%2021%20%2B%20JavaFX-2ee59d?style=for-the-badge)](https://openjfx.io/)

---

## ✨ Preview

![Kharchik Dashboard](screenshots/dashboard.png)

![Daily Balance Sheet Mode](screenshots/daily-sheet.png)
![Monthly Budgets](screenshots/budgets.png)

---

## 🚀 Why Kharchik?

- **⚡ 2-Second Quick Add:** Log an expense or income straight from the Dashboard without opening a popup. In Daily Balance Sheet mode you can add several amounts at once, like `12 12 40` or `12+12+40`.
- **🎨 Clean, Calm Design:** A pale-paper and deep-pine-green interface with a top navigation bar, large readable numbers, colour-coded category icons, and a Light, Dark or Auto theme (Auto switches to dark from 6 pm to 6 am).
- **🔀 3 Flexible Tracking Modes:**
  - **Standard:** Income vs. expenses, a 6-month cash-flow chart, and a category spending breakdown.
  - **Expenses Only:** A minimal view focused on your daily average and top spending category.
  - **Daily Balance Sheet:** A day-by-day ledger where your balance carries forward automatically, with a month balance chart, a day slider, and a clickable "month by day" summary.
- **💬 WhatsApp-Ready Table Copy:** Select rows in the Transactions tab (or click **Copy day** in Daily Balance Sheet mode) to copy a neatly aligned monospace table with totals, ready to paste into WhatsApp.
- **👨‍👩‍👧‍👦 Family Profiles & Merging:** Turn any mode into a **Family** profile to add members, tag entries by person (or `Shared`), and filter every page by member. Already tracking on a personal profile? Merge it into a Family profile in one click without losing history.
- **👥 Multiple Profiles:** Keep personal, college and family money completely separate on the same PC.
- **🔎 Search & Jump:** Search by note, category, member or date (for example `18 Dec` or `18/12`), and click the date in the header to jump to any day.
- **🔒 100% Offline, Private & Auto-Backed Up:** Everything stays on your computer in SQLite (`~/.kharchik/kharchik.db`), with a rolling 7-day backup in `~/.kharchik/backups/`. Updating the app never deletes your data.
- **📤 CSV Export & Bulk Actions:** Export your full history (including member tags) for Excel or Google Sheets, or multi-select rows to copy or delete in bulk. Deleted something by mistake? Press **Undo** or `Ctrl/Cmd + Z`.

---

## 📥 Download & Install (No Java Needed)

### Windows (Windows 10 / 11, 64-bit)

1. Go to the **[Latest Release](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)** and download **`Kharchik-Windows.zip`**.
2. Right-click the downloaded zip and choose **Extract All**.
3. Open the extracted `Kharchik` folder and double-click **`Kharchik.exe`**.

> **First-time launch note:** Kharchik is a free, open-source indie app without a paid Microsoft signing certificate, so Windows SmartScreen shows a one-time blue prompt. Click **More info → Run anyway**.

### macOS (Apple Silicon)

1. Go to the **[Latest Release](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)** and download **`Kharchik-1.0.3.dmg`**.
2. Open the `.dmg` and drag **Kharchik** into your **Applications** folder.
3. Because Kharchik is an unsigned open-source app, macOS Gatekeeper blocks it on first launch. Open **Terminal** and run this once:

   ```bash
   xattr -cr /Applications/Kharchik.app
   ```

---

## ⌨️ Keyboard Shortcuts

| Action | Windows | macOS |
| --- | --- | --- |
| New transaction | `Ctrl + N` | `Cmd + N` |
| Previous / next day or month | `Ctrl + ←` / `Ctrl + →` | `Cmd + ←` / `Cmd + →` |
| Undo a deletion | `Ctrl + Z` | `Cmd + Z` |
| Export CSV | – | `Cmd + E` |
| Dashboard / Transactions / Budgets | – | `Cmd + 1` / `2` / `3` |

---

## 🛡️ Your Data

- Entries live only on your computer in `~/.kharchik/kharchik.db`.
- A backup is made when the app opens (at most once a day) and the last 7 are kept in `~/.kharchik/backups/`.
- The database and exported CSV files are **not encrypted**, so anyone who can use your computer account can read them.

---

## 🛠️ Build From Source

Requires JDK 21 and Maven.

```bash
git clone https://github.com/Bombay-CodeCraft/Kharchik.git
cd Kharchik
mvn clean javafx:run
```

> Check `pom.xml` for the exact run and packaging goals used by the release workflow in `.github/workflows`.

---

## 📝 What's New in v1.0.3

See [RELEASE_NOTES_v1.0.3.md](RELEASE_NOTES_v1.0.3.md) or the [Releases page](https://github.com/Bombay-CodeCraft/Kharchik/releases).

---

*Made with ♥ by Bombay CodeCraft.*
