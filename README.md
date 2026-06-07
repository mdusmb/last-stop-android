# Last Stop

A package delivery tracker inspired by fast live-status apps. Last Stop ships as **two separate native apps** that share no code:

- **iOS** — SwiftUI (`Last Stop/`, `Last Stop.xcodeproj`)
- **Android** — Kotlin + Jetpack Compose (`app/`, Gradle)

Both live in this one working folder but are published to two separate GitHub repositories:

| Platform | Repo |
| --- | --- |
| iOS | [`last-stop`](https://github.com/mdusmb/last-stop) |
| Android | [`last-stop-android`](https://github.com/mdusmb/last-stop-android) |

## Build

**iOS**

```sh
xcodebuild -project "Last Stop.xcodeproj" -scheme "Last Stop" -configuration Debug -destination "generic/platform=iOS Simulator" build
```

**Android**

```sh
./gradlew :app:assembleDebug
```

## Working with the two repos

This folder is tracked by two git directories that share the one working tree:

- `git-ios …` → the iOS repo (`last-stop`)
- `git-android …` → the Android repo (`last-stop-android`)

Use the `./git-ios` and `./git-android` wrapper scripts in place of `git` for each repo, e.g. `./git-ios status` or `./git-android push`.

## Configuration (not committed)

Secrets are kept out of version control:

- `local.properties` — Android SDK path + `aftership.api.key`
- `api_key.json` — AfterShip API key/secret
- `Last-Stop-Info.plist` — iOS Info.plist containing `AFTERSHIP_API_KEY` and the Google OAuth client ID

Provide these locally before building.
