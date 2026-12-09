# Equate Extend

Equate Extend is an open source unit converting calculator for Android. Do arithmetic and convert between units in one go: type a value, pick a unit, then pick the unit you want it in.

It is a fork of [Equate](https://github.com/EvanRespaut/Equate) by Evan Respaut, with a redesigned interface, a theme selector, and a reworked currency rate system.

## Features

- Unit conversions for length, weight, temperature, area, volume, time, and more
- Live currency rates from several public providers
- Choose which currency providers are used and in what order
- Light, dark, and system theme
- Calculation history with recall
- Smart parentheses and order of operations
- Customizable unit keys

## Install

Download the latest APK from the [Releases](../../releases) page and open it on your device. You may need to allow installation from your browser or file manager.

F-Droid listing: coming soon.

## Build

Requirements: JDK 17 and the Android SDK (compile SDK 34).

```sh
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

## Privacy

Equate Extend has no ads, no accounts, and no analytics. See [PrivacyPolicy](PrivacyPolicy) for details.

## Credits

- Original Equate by Evan Respaut
- Equate Extend by the Equate Extend contributors

## License

Equate Extend is distributed under the license in [LICENSE](LICENSE). Check that file for the exact terms.
