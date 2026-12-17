# Compose demo for iOS

The iOS host of the Compose Multiplatform demo. The demo starts with the main menu, which opens its
sections. The "Demo" section loads a card by a link or from a JSON, which can be pasted from the
clipboard, reloads it and shows the errors of loading and parsing. The "Testing" section shows the
catalog of regression scenarios from `public/test_data/regression_test_data` for the platform it runs
on: a list with a search and a scenario screen, where the steps and the expected result open from the
round button. The "Settings" section keeps the theme of the demo and the layout direction of the card
between launches. DivKit cards are not rendered yet. They will be rendered with the Kotlin
Multiplatform Compose renderer (`public/client/android/compose`) once it has an entry point in common
code.

Everything the app shows lives in the Kotlin module `public/client/android/compose-demo-common` and is
shared with the Android host `public/client/android/compose-demo-android`:

- `MainView` is the UI.
- `MainView.swift` wraps the `ComposeUIViewController` returned by `MainViewController()` and gives
  the theme of the demo to SwiftUI, which the status bar follows.

## Requirements

- Xcode with an iOS Simulator runtime. Only Apple silicon simulators are supported: the Kotlin
  module has no `iosX64` target.
- A JDK 17 or newer in `JAVA_HOME`, and the Android SDK in `ANDROID_HOME` or in
  `public/client/android/local.properties`. The Gradle build configures the Android modules too.

The `Build Kotlin Framework` phase of the app target runs
`./gradlew :compose-demo-common:embedAndSignAppleFrameworkForXcode` in `public/client/android`. It builds
the static framework `DivKitComposeDemo`, so there is no separate Gradle step.

## Launch

Run from this directory. Replace `iPhone 17` with a device from `xcrun simctl list devices available`.

```bash
xcodebuild build \
  -project ComposeDemo.xcodeproj \
  -scheme ComposeDemo \
  -destination 'platform=iOS Simulator,name=iPhone 17' \
  -derivedDataPath .DerivedData
```

```bash
xcrun simctl bootstatus 'iPhone 17' -b
```

```bash
xcrun simctl install 'iPhone 17' .DerivedData/Build/Products/Debug-iphonesimulator/ComposeDemo.app
```

```bash
xcrun simctl launch 'iPhone 17' tech.divkit.compose.demo
```

`open -a Simulator` shows the device window.

## Android host

Run from `public/client/android`:

```bash
./gradlew :compose-demo-android:assembleDebug
```
