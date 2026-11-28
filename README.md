<div align="center">

# ◈ Kharchik

**A fast, private, offline desktop expense tracker — built for everyone.**

No accounts. No subscriptions. No Java installation required.

[![Download Latest Release](https://img.shields.io/badge/Download-Latest%20Release-7c5cff?style=for-the-badge&logo=github)](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)
[![Platform](https://img.shields.io/badge/Platform-Windows%20%7C%20macOS-00c6ff?style=for-the-badge)](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)
[![Java 21](https://img.shields.io/badge/Built%20With-Java%2021%20%2B%20JavaFX-2ee59d?style=for-the-badge)](https://openjfx.io/)

</div>

---

## ✨ Preview

<p align="center">
  <img src="screenshots/dashboard.png" alt="Kharchik Dashboard" width="90%" />
</p>

<p align="center">
  <img src="screenshots/daily-sheet.png" alt="Daily Balance Sheet Mode" width="44%" />
  &nbsp;&nbsp;
  <img src="screenshots/budgets.png" alt="Monthly Budgets" width="44%" />
</p>

---

## 🚀 Why Kharchik?

- **⚡ 2-Second Quick Add:** Log an expense or income directly from the Dashboard without opening a single popup.
- **🎨 Aurora Bento UI:** Clean dark glassmorphic interface with subtle ambient motion, color-coded category badges, and large, easy-to-read typography.
- **🔀 3 Flexible Tracking Modes:**
  - **Standard:** Full income vs. expenses, 6-month trends, and category breakdowns.
  - **Expenses Only:** Minimalist view focused purely on daily average and top spending categories.
  - **Daily Balance Sheet:** Day-by-day ledger where your remaining balance carries forward automatically—great for daily cash or allowance tracking.
- **👥 Multiple Profiles:** Keep personal, college, or family finances completely separate on the same PC.
- **🔒 100% Offline & Private:** All data is stored locally in a single SQLite database. Your finances never leave your device, and updating the app never deletes your data.
- **📤 One-Click CSV Export:** Export your full transaction history anytime for Excel or Google Sheets.

---

## 📥 Download & Install (No Java Needed)

### Windows (Windows 10 / 11, 64-bit)

1. Go to the **[Latest Release](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)** and download **`Kharchik-Windows.zip`**.
2. Right-click the downloaded zip and select **Extract All**.
3. Open the extracted `Kharchik` folder and double-click **`Kharchik.exe`**.

> **First-time launch note:** Because Kharchik is a free, open-source indie app without a paid Microsoft signing certificate, Windows SmartScreen will show a one-time blue prompt. Click **More info → Run anyway** to launch it.

### macOS

1. Download **`Kharchik-macOS.zip`** from the **[Latest Release](https://github.com/Bombay-CodeCraft/Kharchik/releases/latest)** and unzip it.
2. **Right-click `Kharchik.app` → Open → Open** on the first launch (macOS Gatekeeper prompt for unsigned open-source apps).

---

## ⌨️ Keyboard Shortcuts

| Shortcut       | Action                                         |
| :------------- | :--------------------------------------------- |
| `Ctrl + N`     | Open the Add Transaction dialog                |
| `Double-click` | Edit any transaction in the Transactions table |
| `Delete`       | Delete the selected transaction                |

---

## 🛠️ Build From Source (Developers)

Requires **JDK 21** and **Maven**:

```bash
git clone [https://github.com/Bombay-CodeCraft/Kharchik.git](https://github.com/Bombay-CodeCraft/Kharchik.git)
cd Kharchik
mvn clean package
java -jar target/kharchik-all.jar
```
