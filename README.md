<img src="assets/icon.svg" width="64" height="64" alt="">

# Disk Visualizer

A disk space analyzer for Android, in the spirit of [WizTree](https://diskanalyzer.com/), built with
Jetpack Compose and Material 3 (with dynamic color on Android 12+).

<img src="assets/screenshots/treemap.png" width="260" alt="Treemap and folder tree"> <img src="assets/screenshots/types-dark.png" width="260" alt="File types in dark theme">

<img src="assets/screenshots/landscape.png" width="530" alt="Landscape layout">

| Feature | |
|---|---|
| **Treemap** | Every file is a square whose area matches its size, colored by file type and shaded with cushions so nested folders stand out. Tap a tile to identify it, double-tap to zoom into its folder, long-press for actions. Breadcrumbs and Back zoom out |
| **Tree** | The folder tree with sizes, share of the parent folder and file counts. Sort by size, name, file count or date. Selecting in the treemap expands and scrolls the tree to the item |
| **Files** | Every file, largest first, with search: substrings (`whatsapp`), wildcards (`*.mp4`, `IMG_????.jpg`) and paths (`/DCIM/`) |
| **Types** | Space used per file extension with its treemap color. Tap one to highlight its files in the treemap |
| **Actions** | Open, share, copy path, rescan a folder, delete files and folders (totals update in place) |
| **Export** | Save the whole scan as CSV (path, type, size, size on disk, modified, file and folder counts) |
| **Volumes** | Internal storage, SD cards and USB drives, or any single folder |

Scanning lists folders in parallel and uses `lstat` for the real size on disk, so tens of
thousands of files take well under a second.

The app needs **All files access** (Android 11+) or the storage permission (Android 8–10) to
measure every folder. Folders that Android keeps private to other apps (`Android/data`, `Android/obb`)
can't be read; the tree header shows how much space they and the system take.

## Build

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Needs JDK 17+ and the Android SDK (compile SDK 37.2). Unit tests cover the treemap layout,
rendering, scanner, file-type analysis, search, CSV export and tree edits.

## Releases

Two manual workflows (Actions → *Run workflow*) build a signed APK and publish it as a GitHub
release:

| Workflow | Version | Release notes list the PRs merged since |
|---|---|---|
| **Release** | `x.x.y`, starting at `0.0.1` | the last stable release |
| **Pre-release** | `x.x.x.y`, numbered builds of the next stable version (`0.0.2.1`, `0.0.2.2`, …) | the last pre-release |

Version logic lives in `.github/scripts/next-version.sh` (tested by `test-next-version.sh`).
Pull requests run the version tests, unit tests and the same signed release build through `ci.yml`.

Releases are signed with a permanent key, so new versions install over old ones. CI fails
rather than fall back to a debug key. Repository secrets:

| Secret | Purpose |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 release.jks`: the release keystore |
| `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Its credentials |
