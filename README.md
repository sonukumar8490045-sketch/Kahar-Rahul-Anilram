# Khel Arena

**Khel Arena** is a multi-game Android arcade app built with Kotlin, Jetpack Compose, Material 3, and Firebase.

## Features

- **6 Interactive Games:** Ludo, Rummy, Teen Patti, Fish Hunter, Slots, and Aviator (live multiplier betting)
- **Welcome Bonus:** ₹20 bonus credited on first sign-in
- **Score Sharing Rewards:** Share game scores with friends to earn ₹5 bonus rewards
- **Wallet & Transactions:**
  - Deposit support via UPI ID and QR code
  - Fast withdrawal options via UPI ID or Bank Account Number + IFSC code
  - Complete transaction and game history
- **Audio & Sound Effects:** Synthesized background music and interactive game sound effects
- **Profile & Cloud Sync:** Google Sign-In with Firebase Firestore persistence

## Download the Android APK

When this repository is pushed to the `main` branch (or triggered manually via **Actions → Build and Publish Debug APK → Run workflow**), GitHub Actions automatically builds the debug APK and publishes it to **Releases**:

1. Open the **Releases** section on the right side of this GitHub repository (or `/releases/latest`).
2. Expand **Assets** on the latest **Debug APK Build** release.
3. Download the `<repo>-debug-build-<run>.apk` file directly to your Android phone.
4. Open the downloaded `.apk` file and allow installation from your browser/file manager if prompted.

> A backup copy of `app-debug.apk` is also saved in each workflow run's **Artifacts** (`app-debug-apk`).

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose (Material 3)
- **Backend & Auth:** Firebase Authentication (Google Sign-In via Credential Manager), Cloud Firestore
- **Build System:** Gradle 9.3.1, Android Gradle Plugin 9.1.1, Java 17
