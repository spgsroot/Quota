# Contributing to Quota

Quota is **Source Available**. Read the [PolyForm Noncommercial License 1.0.0](LICENSE) before using or changing the code. By submitting a patch you agree to offer your contribution under those terms. Only include code and assets you have the right to contribute.

Use JDK 17 and Android SDK 35. Work on a branch and run `./gradlew testDebugUnitTest lintDebug assembleRelease` before opening a pull request. Describe the user-visible change and the steps you tested. Add regression tests for changes to balances, expense splits or stored data. For UI changes include both Russian and English screenshots using fictional amounts.

For bug reports, include the app version, Android version, expected result and minimal steps. Never attach a real budget export, device identifier, account name or signing key. Report sensitive issues privately to the maintainer, not in a public issue.
