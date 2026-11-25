# RPN Calculator

A small, offline RPN (reverse Polish notation) calculator for Android, modelled on the
HP-12C family: a four-level stack, digit entry, memory registers and the five time-value-of-money
keys. One screen, no permissions, no network access, no analytics.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

## Features

- Four-level RPN stack (X, Y, Z, T) with HP-style stack lift, `LSTx` and `R↓` / `x⇄y`
- Arithmetic, `√x`, `1/x`, `yˣ`, `%`, `Δ%` (long-press `%` for `%T`)
- Ten memory registers, `STO` / `RCL` (press `STO` or `RCL`, then a digit)
- Time value of money: `n`, `i`, `PV`, `PMT`, `FV`
  - type a number and press the key to store it
  - press the key without typing to solve for that variable (`i` is solved numerically)
  - end-of-period payments; cash-flow sign convention as on the HP-12C
- State (stack, registers, TVM values) is restored when the app is reopened
- No permissions at all: the manifest declares none

## Building

Requirements: JDK 17 and the Android SDK with platform 35 and build-tools 35.0.0.

```sh
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew assembleRelease     # APK in app/build/outputs/apk/release/
./gradlew test                # JVM unit tests for the calculator engine
./gradlew lint                # Android lint
```

The release build is not signed with a project key: F-Droid signs the APK it builds itself.
To install a self-built release APK, add your own signing config or use `assembleDebug`.

## Project layout

```
app/src/main/java/io/github/rpncalc/RpnEngine.kt    stack machine, TVM math, number formatting
app/src/main/java/io/github/rpncalc/MainActivity.kt UI: display, keypad, state persistence
app/src/test/java/io/github/rpncalc/RpnEngineTest.kt 32 JVM unit tests
fastlane/metadata/android/                          store listing used by F-Droid
```

The engine is plain Kotlin with no Android dependencies, so the whole calculator can be tested on
the JVM.

## License

Copyright (C) 2026 RPN Calculator contributors

This program is free software: you can redistribute it and/or modify it under the terms of the GNU
General Public License as published by the Free Software Foundation, either version 3 of the
License, or (at your option) any later version.

See [LICENSE](LICENSE) for the full text.
