<p align="center">
  <img src="repo/banner.png" alt="Quota for Android — your budget, one day at a time" width="100%" />
</p>

# Quota for Android

**Source Available · [PolyForm Noncommercial 1.0.0](LICENSE) · Android 12+ · English / Русский**

**How much can I spend today?** Give Quota a starting balance and an end date. It sets aside recurring payments, divides the rest across the days left, and updates today's amount as you log purchases.

[Download the latest APK](https://github.com/spgsroot/Quota/releases/latest/download/Quota.apk) · [Website](https://peachyproject.org/quota/) · [Screenshots](#screenshots) · [Build from source](#build)

> The download requires repository access while Quota is private. Read the [upgrade notes for debug installations](docs/releases/0.0.2.md) before uninstalling. You can also [build locally](#build).

## What Quota does

- **Daily budget.** See today's allowance and the balance for the whole period. Carry yesterday's leftover into today or spread it over the remaining days.
- **Split expenses.** Pick several categories for a single purchase. A total of 1,001 across Food, Transport and Shopping becomes 334, 334 and 333. The first categories selected get the extra units. The account is charged once.
- **Accounts and subscriptions.** Choose the account you paid from and reserve money for recurring payments.
- **Savings goals.** Set a target and track contributions toward it.
- **Analytics.** Compare spending by category and account, or review daily, weekly and monthly trends.

## Screenshots

<p align="center">
  <a href="repo/screenshots/home.png"><img src="repo/screenshots/home.png" width="31%" alt="Daily budget: 3,000 available today from 96,000 over 32 days" /></a>
  <a href="repo/screenshots/split.png"><img src="repo/screenshots/split.png" width="31%" alt="Expense split across Food, Transport and Shopping" /></a>
  <a href="repo/screenshots/analytics.png"><img src="repo/screenshots/analytics.png" width="31%" alt="Category totals of 334, 334 and 333 from a single expense" /></a>
</p>

## Privacy

Quota stores budget records locally with Android DataStore. No sign-in or bank connection is required. Android system backups may include app data, depending on your device settings.

The optional LLM export prepares a text report on your device. Review it before copying or sharing: it can include balances, subscriptions, transaction history and notes.

## Download

Quota requires Android 12 (API 31) or newer. The [direct APK link](https://github.com/spgsroot/Quota/releases/latest/download/Quota.apk) follows the latest stable release. Check the version and checksum in the [release notes](https://github.com/spgsroot/Quota/releases) before installing.

## Build

Use JDK 17 and Android SDK Platform 35. Open the repository in Android Studio or use the included Gradle wrapper:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest lintDebug
```

On Windows, use `gradlew.bat` instead of `./gradlew`. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Tech stack

Kotlin, Jetpack Compose, Material 3, Coroutines, Flow, DataStore and Kotlin Serialization. The interface uses [Onest](app/src/main/assets/onest-license.txt).

## License and contributions

Quota is **Source Available** under the [PolyForm Noncommercial License 1.0.0](LICENSE). You may study, modify and share the software for permitted purposes under those terms. Commercial use outside the license requires separate permission. Include the terms and required notices with copies. Third-party components retain their own licenses, including Onest (SIL OFL 1.1) and the Gradle wrapper (Apache-2.0).

[Contributing](CONTRIBUTING.md) · [Release checklist](RELEASE.md) · [Source](https://github.com/spgsroot/Quota)
