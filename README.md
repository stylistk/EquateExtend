# Equate Extend

**Multifunction Unit Conversion Calculator**

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="180" alt="Main calculator screen" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="180" alt="Settings sidebar" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="180" alt="Currency selection" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="180" alt="Unit search and display" />
</p>

Equate Extend is an open source unit converting calculator designed for efficiency and simplicity. Do arithmetic and convert between units in one go: type a value, pick a unit, then pick the unit you want it in.

For example, to convert 1/4 cup into tablespoons, type 1÷4, tap cup, and then tap tbsp. To convert BTC to USD, type your value, tap BTC, and then tap USD.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="180" alt="Equate Extend screenshot 5" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="180" alt="Equate Extend screenshot 6" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="180" alt="Equate Extend screenshot 7" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="180" alt="Equate Extend screenshot 8" />
</p>

This is a fork of [Equate](https://github.com/EvanRespaut/Equate) by Evan Respaut, with a redesigned interface, consolidated functions, a theme selector, and a fixed and improved currency rate system. Rates refresh at most every 90 minutes, or on demand by switching to the currency category or swiping down on the keypad.

## Features

- 15 different unit types, including 148 currencies
- Over 130 units to convert between
- Instant result preview
- Customizable unit buttons
- Semi-scientific calculator with math and trigonometry functions
- Order of operations
- Operation history, with recall, and a portrait history viewer
- Smart parentheses
- Bill splitting with proportional currency conversion
- Multi-dimension price comparison
- Live currency rates from several public providers
- Choose which currency providers are used and in what order
- Home currency setting for history timestamps and formatting
- Light, dark, and system-based theme options, in Material and Edge visual styles

## Install

Download the latest APK from the [Releases](https://github.com/stylistk/EquateExtend/releases) page and open it on your device. You may need to allow installation from your browser or file manager.

F-Droid listing: requested in [RFP #4977](https://gitlab.com/fdroid/rfp/-/work_items/4977).

## Build

Requirements:

- JDK 17
- Android SDK with platform 37 (`compileSdk`/`targetSdk` 37, `minSdk` 21)

Gradle 9.6.0 and Android Gradle Plugin 9.5.3 are pinned in the repo (wrapper and `build.gradle`), so no separate Gradle install is needed.

```sh
./gradlew assembleDebug      # debug APK
./gradlew assembleRelease    # release APK, signed if keystore.properties exists
./gradlew testDebugUnitTest  # unit tests
```

APKs are written to `app/build/outputs/apk/` and named `equateextend-<versionCode>.apk`.

Release signing is read from `keystore.properties` in the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without that file the release build is unsigned.

The version lives in `version.properties` (`versionCode`, `versionName`), so local builds and F-Droid read the same values without running Gradle.

## Changelog

### 2.2.0

- Currency converting proportional bill splitting tool
- Multi-dimension price comparison tool
- Math functions
- Trigonometry functions
- Home currency setting
- Additional visual style
- Portrait mode history viewer

### 2.1.0

- Currency rate fetching fixed
- Currency provider selection added
- Merged unit search and display dialog
- Full aesthetic overhaul
- Theme selection added

## Privacy

Equate Extend has no ads, no accounts, and no analytics. It only needs internet access to fetch currency rates, which you can tweak or even disable entirely. See [PrivacyPolicy](PrivacyPolicy) for details.

## Credits

- Original Equate by Evan Respaut
- Equate Extend by stylistk

## License

Equate Extend is distributed under the license in [LICENSE](LICENSE). Check that file for the exact terms.
