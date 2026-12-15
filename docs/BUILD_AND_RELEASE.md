# Build, install and release

## Branches and builds

| Branch | App | Workflow | Release tag | App ID |
| --- | --- | --- | --- | --- |
| `main` | Kotlin app (full features) | Build APK | `build-N` | `app.finance` |
| `flutter` | Flutter app (foundation, in progress) | Build Flutter APK | `flutter-N` | `app.mizan` |

The two apps have different IDs, so they install side by side. Both are signed with the same committed debug key, so updates install over earlier builds of the same app.

Documentation-only changes do not trigger builds.

## Install on an Android phone

1. Open the repository's Releases page on the phone and download the latest `app-debug.apk`.
2. Allow installs from the browser or file manager when asked.
3. If Play Protect blocks the install, turn off scanning temporarily, install, then turn it back on.
4. Open the app and sign in with the account created in Supabase.
5. For automatic capture, open Settings in the app and enable notification access. On Android 13 or newer, if the toggle is blocked: Settings, Apps, the app, three-dot menu, Allow restricted settings.

## Set up the backend

1. Create a Supabase project and run `supabase/schema.sql` in the SQL editor. This script recreates the tables, so use it only on an empty project until migration files exist.
2. Authentication, Users: add a user with email and password and auto-confirm.
3. Put the project URL and publishable key in `supabase.properties`. The build reads them from there.

## What the Flutter pipeline does

1. Generates the Android platform files with `flutter create`.
2. Imports the shared signing key as the debug key.
3. Runs `flutter pub get`, `flutter analyze`, and `flutter test`. A failure stops the release.
4. Builds the APK with the project URL and key passed as build-time values.
5. Publishes a release containing the APK.

If a build fails with an HTTP 429 from a package repository, re-run the failed job; it is a temporary rate limit.

## Notes

- Debug builds are large (about 150 MB for Flutter). Release and per-architecture builds will be much smaller and are planned for the store build.
- For Google Play, the store build will be an Android App Bundle signed with a separate upload key, not the shared debug key.
- Before changing the database, write a migration file; never drop and recreate tables on data that matters.
