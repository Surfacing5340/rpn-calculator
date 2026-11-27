# Publishing to F-Droid

Everything that F-Droid requires from the source tree is already in place. What is left needs your
accounts: creating the public repository, pushing it, and opening the merge request.

## What is already done

| Requirement | Where |
| --- | --- |
| Free software licence | `LICENSE` (GPL-3.0-or-later), headers in every source file |
| Builds from source, no binaries | Gradle project, `./gradlew assembleRelease` |
| No proprietary dependencies | Framework APIs only; the sole dependency is `junit` for tests |
| No tracking, no ads, no network | Manifest declares no permissions |
| Stable versioning | `versionCode 1`, `versionName "1.0.0"` in `app/build.gradle.kts` |
| Store listing | `fastlane/metadata/android/en-US/` (title, short and full description, changelog) |
| F-Droid build recipe | `fdroiddata/io.github.rpncalc.yml` |

## 1. Choose the package and author details

- Package `io.github.rpncalc` — change `namespace` and `applicationId` in `app/build.gradle.kts`
  and rename the source directory `app/src/main/java/io/github/rpncalc/` if it collides with an
  existing app. Check with a search on f-droid.org first.
- The author name and email in `fdroiddata/io.github.rpncalc.yml` are already set to `bob_bobson` / the address on your GitLab account; change them there if you want something else (the email is public in the listing).

## 2. Publish the source on GitHub

Create an empty public repository named `rpn-calculator` (no README, no .gitignore), then:

```sh
cd rpn-calculator
git init -b main
git add .
git commit -m "RPN Calculator 1.0.0"
git remote add origin git@github.com:Surfacing5340/rpn-calculator.git
git push -u origin main
git tag -a v1.0.0 -m "1.0.0"
git push origin v1.0.0
```

The tag `v1.0.0` must exist before the merge request: F-Droid builds that exact commit.

## 3. Submit the app

F-Droid accepts new apps as a merge request against the metadata repository:

1. Create a free account on <https://gitlab.com>.
2. Fork <https://gitlab.com/fdroid/fdroiddata>.
3. Copy `fdroiddata/io.github.rpncalc.yml` from this project to `metadata/io.github.rpncalc.yml`
   in the fork, with every `YOUR_*` placeholder replaced.
4. Optionally run the linter locally: `pip install fdroidserver`, then `fdroid lint
   io.github.rpncalc` from the fork's root.
5. Commit with the message `New app: RPN Calculator` and open a merge request titled
   `New app: RPN Calculator`.
6. In the MR description, paste one line describing the app and confirm you are the author and
   that the app contains no proprietary code or tracking.

A reviewer replies within days to a couple of weeks and asks for changes in review comments. Once
merged, the app is built by F-Droid's build server and appears in the repository, usually within a
week, after which it is auto-updated from your tags (`UpdateCheckMode: Tags`).

## 4. Optional but recommended

- **Screenshots.** Add two or three to `fastlane/metadata/android/en-US/images/phoneScreenshots/`
  named `1.png`, `2.png`, … Taken from a real device or emulator. F-Droid does not require them,
  but the listing looks bare without them.
- **Signing.** Do not add a release keystore. F-Droid signs the APK it builds; if you later want
  users to be able to verify your own builds too, keep your key out of the repository and add the
  certificate fingerprint to the metadata as `AllowedAPKSigningKeys`.
- **Reproducible builds.** The project already avoids timestamps and generated `BuildConfig`
  fields, which is what usually prevents byte-identical rebuilds.

## Releasing an update

Bump `versionCode` and `versionName` in `app/build.gradle.kts`, add
`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, commit, tag `vX.Y.Z`, push the tag.
F-Droid picks up the new tag automatically; no merge request is needed after the first one.
