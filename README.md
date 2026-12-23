<img src="assets/icon.svg" width="72" height="72" alt="Disk Visualizer icon">

# Disk Visualizer

**See what is really using your storage.** A fast disk space analyzer for Android, in the spirit of
[WizTree](https://diskanalyzer.com/), built with Jetpack Compose and Material 3 Expressive (with dynamic
color on Android 12+).

**Website:** [choicezero.github.io/disk-visualizer](https://choicezero.github.io/disk-visualizer/)

[![CI](https://github.com/ChoiceZero/disk-visualizer/actions/workflows/ci.yml/badge.svg)](https://github.com/ChoiceZero/disk-visualizer/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/ChoiceZero/disk-visualizer?include_prereleases&label=latest%20APK)](https://github.com/ChoiceZero/disk-visualizer/releases)

<img src="assets/screenshots/results.png" width="260" alt="Treemap and folder tree"> <img src="assets/screenshots/home.png" width="260" alt="Home screen"> <img src="assets/screenshots/results-dark.png" width="260" alt="Treemap in dark theme">

## Features

| Feature | |
|---|---|
| **Treemap** | Every file is a square whose area matches its size, colored by file type and shaded with cushions so nested folders stand out. The main folders of the current view get a rounded, colored border with their name, in a gap of their own so it hides no files (both can be turned off in Settings). Tap a tile to identify it, double-tap to zoom into its folder, long-press for actions. Breadcrumbs and Back zoom out |
| **Tree** | The folder tree with sizes, share of the parent folder and file counts. Sort by size, name, file count or date. Search finds folders by name (`cache`, `*backup*`, `/DCIM/`) and opens the tree down to them. Selecting in the treemap expands and scrolls the tree to the item |
| **Files** | A sheet with every file, largest first, with search: substrings (`whatsapp`), wildcards (`*.mp4`, `IMG_????.jpg`) and paths (`/DCIM/`) |
| **Types** | Space used per file extension with its treemap color. Tap one to highlight its files in the treemap |
| **Actions** | Open, share, copy path, rescan a folder, delete files and folders (totals update in place) |
| **Export** | Save the whole scan as CSV (path, type, size, size on disk, modified, file and folder counts) |
| **Themes** | System, light or dark, in your wallpaper's colors (Android 12+) or one of eight palettes: violet, blue, teal, green, amber, red, pink or mono |
| **Volumes** | Internal storage, SD cards and USB drives, or any single folder |
| **Languages** | English, Spanish, French, German, Italian, Portuguese, Russian, Japanese and Chinese. Follows the device by default; Settings has a drop-down to pick one |
| **Apps** | With usage access, scans of internal storage add an *Installed apps* folder: every app's code, data and cache, which live where no app can list files. An **Apps** tab, and an *Installed apps* screen on the home screen, list them in rows or a grid with icon, size and share of used storage, to search, filter (installed or system), sort and long-press for details and **Open in settings**, where data and cache can be cleared |
| **Licenses** | About &rarr; Legal lists the open source libraries in the app with their license texts |
| **Updates** | About (in the ⋮ menu) checks GitHub for a newer release. An "Include pre-releases" switch picks the channel; it starts on for pre-release installs and off for stable ones. [Obtainium](#download) works too |

A floating toolbar switches between Tree, Files and Types, with Rescan as its side button. The
layout adapts to the screen: treemap above the panel in portrait, side by side in landscape and on
tablets.

## Screenshots

| Home | Two volumes | Scanning |
|:---:|:---:|:---:|
| <img src="assets/screenshots/home.png" width="240" alt="Home screen with storage card and grouped scan options"> | <img src="assets/screenshots/home-volumes.png" width="240" alt="Home screen with internal storage, an SD card and Scan everything"> | <img src="assets/screenshots/scanning.png" width="240" alt="Scanning screen with loading indicator and live counts"> |
| **Results** | **Selection** | **Details** |
| <img src="assets/screenshots/results.png" width="240" alt="Treemap with folder borders and the folder tree"> | <img src="assets/screenshots/selection.png" width="240" alt="A selected file in the treemap and tree"> | <img src="assets/screenshots/details.png" width="240" alt="Details sheet with actions"> |
| **Types** | **Scan everything** | **Settings** |
| <img src="assets/screenshots/types.png" width="240" alt="Space per file type"> | <img src="assets/screenshots/scan-everything.png" width="240" alt="All volumes in one tree"> | <img src="assets/screenshots/settings.png" width="240" alt="Settings dialog"> |
| **About** | **Home, dark** | **Results, dark** |
| <img src="assets/screenshots/about.png" width="240" alt="About screen"> | <img src="assets/screenshots/home-dark.png" width="240" alt="Home screen in dark theme"> | <img src="assets/screenshots/results-dark.png" width="240" alt="Results in dark theme"> |

<img src="assets/screenshots/landscape.png" width="530" alt="Landscape layout">

## Download

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522dev.diskvisualizer%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252FChoiceZero%252Fdisk-visualizer%2522%252C%2522author%2522%253A%2522ChoiceZero%2522%252C%2522name%2522%253A%2522Disk%2520Visualizer%2522%252C%2522preferredApkIndex%2522%253A0%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522includePrereleases%255C%2522%253Afalse%257D%2522%257D"><img src="assets/badges/obtainium.png" height="62" alt="Get it on Obtainium"></a>

With [Obtainium](https://github.com/ImranR98/Obtainium), the badge above adds Disk Visualizer and keeps it
up to date from the GitHub releases. It follows stable releases; to get pre-releases as well, add it with
[this link](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522dev.diskvisualizer%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252FChoiceZero%252Fdisk-visualizer%2522%252C%2522author%2522%253A%2522ChoiceZero%2522%252C%2522name%2522%253A%2522Disk%2520Visualizer%2522%252C%2522preferredApkIndex%2522%253A0%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522includePrereleases%255C%2522%253Atrue%257D%2522%257D) instead. Release tags match the app's version (`v0.0.2` is version `0.0.2`) and every
release holds a single APK, so Obtainium needs no extra settings.

Or get the latest APK from the [Releases](https://github.com/ChoiceZero/disk-visualizer/releases) page
and install it on a device running **Android 8.0 (API 26) or newer**. Releases are signed with a
permanent key, so newer versions install over older ones. Its certificate's SHA-256 fingerprint is

```
B9:AE:78:41:5B:4E:0D:63:2F:BC:8B:12:0F:45:A0:7D:4E:3C:31:15:36:03:7F:EB:4B:5C:3D:58:FA:A7:E0:22
```

and CI refuses to publish an APK signed with any other key.

## Permissions and privacy

To measure every folder, the app needs **All files access** (Android 11+) or the storage permission
(Android 8–10). Since Android 11, `Android/data` and `Android/obb` stay private to the apps that own
them, even with All files access; the tree header shows how much space they and the system take.

To scan them too, run [Shizuku](https://shizuku.rikka.app/) and tap **Allow** on the Shizuku card
of the home screen. Scans then go through a small service that Shizuku starts as the shell user,
which can read those folders. If Shizuku stops, scans fall back to the app's own access.

With Shizuku connected the home screen also lists **Through Shizuku** shortcuts: `Android/data` and
`Android/obb` of every volume, the system partitions (`/system`, `/vendor`, `/product`, the kernel
module partitions, `/oem`, …) and any other partition the device mounts at the top level (such as an
OEM's `/my_product` or `/prism`), the shell's `/data/local/tmp`, the ANR traces in `/data/anr`, and
all of `/data` when Shizuku runs as root. Only folders that turn out
to be readable on your device are shown. **Scan a folder** can open these folders too, and
rescanning or deleting inside them goes through Shizuku as well.

Apps keep most of their bytes in `/data/app` and `/data/data`, which no app can list, not even with
Shizuku. Android reports each app's totals to apps with **usage access**, so tap **Allow** on *Include
installed apps* on the home screen: with Shizuku connected it turns usage access on right away (through
the shell's `appops`), otherwise it opens the usage access settings. Scans of internal storage, and
*Scan everything*, then show an **Installed apps** folder with each app's *App* (APKs and compiled
code), *Data* and *Cache*, plus an **Apps** tab; *Installed apps* on the home screen lists them
without a scan. What the scan already counted in the app's `Android/data` and `Android/media` folders
is left out, so nothing is counted twice. The app also asks to see all installed apps
(`QUERY_ALL_PACKAGES`) for this list.

Scans, statistics and exports all stay on the device. The app goes online only when you tap
**Check for updates** on the About screen, to read the release list from GitHub.

## How it works

Scanning lists folders in parallel on a work-stealing pool and uses `lstat` for the real size on
disk (`st_blocks`), so tens of thousands of files take well under a second. Symlinks are reported
but never followed.

Sizes are formatted with binary multiples, like other disk tools: `1.5 GB` means 1.5 × 1024³ bytes.
The treemap uses a squarified layout; files too small to draw are grouped into a single tile per
folder so the tile count stays bounded.

## Build

Needs JDK 17+ and the Android SDK (compile SDK 37.2).

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

Unit tests cover the treemap layout and rendering, scanner, file-type analysis, search, CSV export,
tree edits, the installed apps' storage and the app list's search, filters and order:

```sh
./gradlew :app:testDebugUnitTest
```

A local release build needs the permanent release key. There is no debug-key fallback, because a
release APK signed with another key can't be updated by the published releases:

```sh
export ANDROID_KEYSTORE_PATH=/path/to/release.jks ANDROID_KEYSTORE_PASSWORD=… ANDROID_KEY_ALIAS=… ANDROID_KEY_PASSWORD=…
./gradlew :app:assembleRelease -PappVersionName=0.0.0 -PappVersionCode=1
```

## Project layout

```
app/src/main/java/dev/diskvisualizer/
├── scan/       parallel scanner, volume discovery, lstat and NIO listers, installed apps' storage
├── shizuku/    Shizuku connection and the list service it runs (Android/data, Android/obb)
├── model/      node tree and size formatting
├── analysis/   file-type stats, search, CSV export, tree edits, app list
├── treemap/    squarified layout and cushion shading
├── update/     release version ordering and the GitHub update check
└── ui/         Compose screens, treemap view, details sheet, apps views, settings, about
```

## Releases

Two manual workflows (Actions → *Run workflow*) build a signed APK and publish it as a GitHub
release:

| Workflow | Version | Release notes list the PRs merged since |
|---|---|---|
| **Release** | `x.x.y`, starting at `0.0.1` | the last stable release |
| **Pre-release** | `x.x.x.y`, numbered builds of the next stable version (`0.0.2.1`, `0.0.2.2`, …) | the last pre-release |

Version logic lives in `.github/scripts/next-version.sh` (tested by `test-next-version.sh`).
Pull requests run the version tests, unit tests and the same signed release build through `ci.yml`.

Releases are signed with a permanent key, so new versions install over old ones. CI fails unless
the APK's certificate matches the fingerprint pinned in `build.yml` (`RELEASE_CERT_SHA256`), so
neither a debug key nor a replaced keystore can slip through. Repository secrets:

| Secret | Purpose |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 release.jks`: the release keystore |
| `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Its credentials |

## Website

The marketing site in `site/` is a small Vite page: a live demo treemap of a sample phone, the
screenshots from `assets/screenshots`, and colors generated from a seed with Material's
color utilities, as Android does from a wallpaper.

```sh
cd site
npm ci
npm run dev     # local preview
npm run build   # site/dist
```

The build reads the newest release (pre-releases included) from the GitHub API so the download
buttons link straight to its APK. Without network access it links the releases page instead.

| Workflow | Runs on | Does |
|---|---|---|
| **Build site** (`site-build.yml`) | pull requests that touch `site/`, `assets/` or these workflows | builds the site and uploads it as a Pages artifact |
| **Deploy site** (`site-deploy.yml`) | pushes to `main` that touch them, every finished Release or Pre-release run, or by hand | builds and publishes to GitHub Pages |
