<p align="center"><img src="docs/banner.png" alt="ziptv" width="640"></p>

# ziptv

An IPTV player for Android TV, phones and tablets. Add your provider's M3U link or Xtream Codes login: ziptv lists
your channels with a TV guide, plays them with Media3 (ExoPlayer) and, for Xtream accounts, also browses the
provider's movies and shows.

ziptv doesn't come with any channels. You need a playlist from an IPTV provider.

## Screenshots

On a TV: channels with a live preview, the TV guide, the player and movies. The group menu stays on the left. Live TV
lists the group's channels in the middle, each with what's on now (a name too long for its row scrolls while you're on
it), and the picture of the channel that's on at the
right, with its programme, the time, a short description and what's next. Pick a channel to watch it there, and select
the picture for full screen. The guide button opens the programme grid, and pressing it again, or Back, returns to the
channels.

<p align="center">
  <img src="docs/screenshots/tv-channels.jpg" width="49%" alt="The group's channels with what's on, a long name scrolling, and the picture">
  <img src="docs/screenshots/tv-guide.jpg" width="49%" alt="The TV guide, opened with the guide button">
  <img src="docs/screenshots/tv-player.jpg" width="49%" alt="The player, showing the programme and what's next">
  <img src="docs/screenshots/tv-movies.jpg" width="49%" alt="Movies, with posters and ratings">
</p>

On a phone: channels, the TV guide and movies.

<p align="center">
  <img src="docs/screenshots/phone-channels.jpg" width="30%" alt="Channels on a phone, with the player above">
  <img src="docs/screenshots/phone-guide.jpg" width="30%" alt="The TV guide on a phone">
  <img src="docs/screenshots/phone-movies.jpg" width="30%" alt="Movies on a phone">
</p>

The screenshots use the test server in `.devtest/`, so the channels, posters and video are placeholders.

## Features

- **Live TV** from an M3U/M3U8 link or an Xtream Codes account, with favorites, recently watched, search, channels
  in the provider's order, A–Z, the last watched first or an order of your own, and groups you can reorder, hide or
  block behind a PIN. Adult groups start blocked. Adult movie and show categories also start hidden.
- **Channel updates** leave your menu as you set it. When the provider changes its list, a message sums up what changed
  in the groups you show, and groups it adds start hidden. **Settings → What changed** lists the last update: first the
  channels added and removed in your groups, by name (OK opens the group); then new groups, each with a switch to show
  it; renamed groups, which stay hidden or blocked if they were; and last, how many channels changed in groups you've
  hidden or blocked. On a phone, **See** on the message opens the same list.
- **TV guide** from XMLTV: what's on now and next for each channel, and a full guide grid. The guide comes from the
  playlist or the Xtream server unless you set your own. Android checks channels on startup unless updated in the
  last 15 minutes. Choose **Watch now** to start watching while the guide updates in the background.
  You can turn off **Auto-refresh channels** and **Auto-refresh TV guide** in Settings.
- **Shorter channel names**: when most channels in a group start with the same tag or the group's own name, such as
  “UK: News 3” or “La Liga 05: …” in “LIVE | LA LIGA SHOW”, the list shows the name without it. **Shorter channel
  names**, in Settings, turns that off to show names as the provider wrote them.
- **Catch-up** for past programmes on channels whose provider keeps an archive.
- **Channel lists of your own**, such as Kids, next to Favorites, Recent and the groups in the menu. Choose **New
  list** in the menu (or **Settings → Channel lists**) and name it; on a TV, OK opens the keyboard. To put a channel in
  a list, hold OK on it (long-press on a phone) and choose **Add to “Kids”**, or use the list button beside the star
  under the picture. A channel can be in several lists, and the same menu takes it out again. Hold OK on a list in the
  menu to move it up or down, give it an icon (kids, sports, news, film, music and more) or delete it; its channels
  stay in the playlist. **Settings → Channel lists** has the same: the arrows move a list, OK on its row picks the
  icon. Your order and icons show wherever the lists do, and are kept in backups. Lists keep channels by group and
  name, so they survive a new server address or password.
- **Movies and shows** from Xtream accounts, with details, seasons, episodes and Continue watching. To keep a
  title in **Saved**, at the top of the Movies or Shows menu, hold OK on its poster (long-press on a phone) and choose
  **Save**, or use **Save** beside Play on its details. The same menu, or **Saved** beside Play, takes it off again;
  saved posters show a bookmark. The sort button at the top of a category lists its titles in the provider's order,
  **Top rated**, **Recently added** (shows by their latest episode) or **A–Z**; search results follow the same order.
- **Made for the remote** on Android TV and Google TV, and for touch on phones and tablets. **Search** is the first
  row of the menu on the left; choose it and the search field opens there, with the keyboard. Press the remote's
  microphone button and say a channel or title: the TV's own voice input types it into the field. On a phone, search
  is the magnifier at the top, or the same row in the menu.
- **Playback** with audio and subtitle tracks, zoom, a sleep timer, picture-in-picture from the player, background audio
  with media controls, and Chromecast. **Float video when leaving the app**, in Settings, is off until you turn it on;
  then pressing Home with a channel or video playing keeps it going in a small window over the home screen and other
  apps. **Larger buffer for channels that stall**, in Settings, is off until you turn it on; then only a channel that
  keeps stalling waits for more video before playing, up to 15 seconds, for the rest of the session.
- **Home theater** options: match the TV's refresh rate to the video, and send Dolby and DTS sound to an AV receiver
  or soundbar. Sound the device can't decode is decoded with FFmpeg. HDR channels switch the TV into HDR in full
  screen only, so browsing past one doesn't make the TV go dark for a moment.
- **Backup** of favorites, channel lists, saved titles, channel order, groups and viewing progress (and, if you
  choose, the login) to a file you can restore on another device.

## Install

ziptv isn't on Google Play: you download its app file, `ziptv.apk`, and install it.

**Phone or tablet**

1. On the phone or tablet, open the [latest release](https://github.com/sdaza/ziptv/releases/latest) and tap
   **ziptv.apk** to download it.
2. Open the download and tap **Install**. The first time, Android asks you to let your browser install apps: tap
   **Settings**, turn on **Allow from this source**, go back and tap **Install**.

**Android TV or Google TV**

1. On the TV, install the free [Downloader](https://play.google.com/store/apps/details?id=com.esaba.downloader) app
   from Google Play.
2. Open Downloader, type `github.com/sdaza/ziptv/releases/latest/download/ziptv.apk` and select **Go**.
3. When the download finishes, select **Install**. The first time, the TV asks you to let Downloader install apps:
   turn it on, go back and select **Install**. On Google TV, if that option is missing, first turn on developer
   options: in **Settings → System → About**, select **Android TV OS build** seven times.

Then open ziptv and add your playlist. If Google Play Protect warns that it doesn't know the app, choose to install it
anyway: ziptv isn't on Google Play, so Play Protect hasn't seen it.

**Mac**

On a Mac, ziptv is a desktop app with live TV and the guide, plus movies and shows with an Xtream account. It needs a
Mac with Apple silicon (M1 or later) and [VLC](https://www.videolan.org/) for playback (`brew install --cask vlc`).

1. Download [`ziptv-mac.dmg`](https://github.com/sdaza/ziptv/releases/latest/download/ziptv-mac.dmg) from the latest
   release, open it and drag ziptv to Applications. A newer one replaces the old app and keeps your channels and
   settings.
2. ziptv isn't notarized by Apple, so the first time macOS refuses to open it. Open **System Settings → Privacy &
   Security**, scroll down and choose **Open Anyway** next to ziptv. Or run
   `xattr -dr com.apple.quarantine /Applications/ziptv.app` once.

To run it from source, with JDK 17:

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17   # or: /usr/libexec/java_home -v 17
./gradlew :desktop:run
```

`./gradlew :desktop:packageDmg` builds the disk image in `desktop/build/compose/binaries/main/dmg/`. The packager
rejects Homebrew's JDK, so use a Temurin 17 `JAVA_HOME` or add `-Pcompose.desktop.packaging.checkJdkVendor=false`.

<p align="center">
  <img src="docs/screenshots/mac-live.jpg" width="640" alt="Live TV on a Mac, with the channel list and the player">
</p>

Chromecast, picture-in-picture, matching the display's refresh rate and sending Dolby or DTS straight to a receiver
stay on the Android app. The Mac app stores the playlist sign-in, favorites and watch progress in
`~/Library/Application Support/ziptv`.

To update from ziptv 3.1 on, choose **Settings → Check for updates**: ziptv downloads the newest release from GitHub,
checks it against its SHA-256 and opens Android's installer. The first time, Android asks you to let ziptv install
apps: turn it on and go back, and on a TV select **Install** in ziptv again. Or install the new `ziptv.apk` the same
way as the first one. Either way, your channels and settings stay. ziptv needs Android 8.0 or later on an ARM device,
which covers nearly every TV, TV box, phone and tablet.

<details>
<summary>Installing from a computer, and checking a download</summary>

With [adb](https://developer.android.com/tools/adb), after turning on developer options and USB or network debugging
on the device:

```sh
adb connect <tv-ip-address>   # for network debugging
adb install -r ziptv.apk
```

Each release lists the APK's SHA-256 and includes it as `ziptv.apk.sha256`:

```sh
shasum -a 256 -c ziptv.apk.sha256   # sha256sum -c on Linux
```

Releases are signed with the certificate whose SHA-256 is
`d4e860b918212b6b34b2b8fd4a500f0cc55bfc9409e86c43a271eb99bcddcef4`, which `apksigner verify --print-certs` shows.

</details>

## Adding a playlist

- **M3U link:** paste the playlist URL. Leave the guide URL empty to use the one the playlist names (`url-tvg` or
  `x-tvg-url`).
- **Xtream Codes:** the server address with its port, such as `http://provider.example:8080`, and your username and
  password. Channels, guide, catch-up, movies and shows all come from the account, and Settings → Subscription shows
  when it expires.
- **Advanced options:** a name for the playlist, a user agent for providers that require one, and Live TV only to skip
  a playlist's movies and series.
- **On a TV,** the microphone beside each field fills it in from what you say, through the TV's own voice input. Spaces
  drop out of addresses, usernames and passwords, and a spoken password shows so you can check it.

## Building from source

You need JDK 17 and the Android SDK with platform 35; Android Studio comes with both.

```sh
git clone https://github.com/sdaza/ziptv.git
cd ziptv
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew assembleRelease` signs with the release key in `signing/iptv.keystore` if you have it, and with your debug
key otherwise. Android only updates an app with an APK signed by the same key, so to replace a release with your own
build, back up its settings, uninstall it and restore them.

### Testing without a provider

`.devtest/` has the tools used during development:

- `xtream_server.py` is a mock Xtream Codes server on port 8799 with about 15,500 generated channels, movies, shows
  and a guide. From the Android emulator it's at `http://10.0.2.2:8799`, username `demo`, password `demo`. Run
  `make_xtream.py` first to build its media; it needs `ffmpeg`.
- `make_fixtures.py` writes a small M3U playlist and guide for the same server.
- `ui.py` and `audio.py` drive and check the emulator over adb.

### Baseline profile

Release builds include a baseline profile, so the code ziptv runs as it opens, lists channels and shows the guide is
compiled when the app is installed instead of on first use. `app/src/release/generated/baselineProfiles/` holds it.
To record it again after larger changes, start an emulator (Android 9 or later) and `xtream_server.py`, then run:

```sh
./gradlew :app:generateReleaseBaselineProfile
```

## Releases

GitHub Actions builds every release ([`release.yml`](.github/workflows/release.yml)):

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and commit.
2. Tag the commit with the version and push both:
   ```sh
   git tag v2.9.3
   git push origin main v2.9.3
   ```
3. The workflow runs the unit tests, builds the APK with the release key, checks its certificate and publishes the
   release with the APK, its checksum and the commits since the previous tag. **Check for updates** in the app reads
   the latest release through GitHub's API and needs those two files to keep their names, `ziptv.apk` and
   `ziptv.apk.sha256`. A second job builds the Mac disk image on a Mac and adds `ziptv-mac.dmg` and its checksum to
   the same release.

The release key comes from the `RELEASE_KEYSTORE_BASE64` repository secret, which you can set with
`base64 -i signing/iptv.keystore | gh secret set RELEASE_KEYSTORE_BASE64`. Every push to `main` and every pull
request also runs the unit tests, lint and both builds ([`ci.yml`](.github/workflows/ci.yml)).

## License

ziptv is free software under the [GNU General Public License v3.0](LICENSE). It decodes sound with FFmpeg through
Jellyfin's [media3-ffmpeg-decoder](https://github.com/jellyfin/jellyfin-androidx-media) (GPL-3.0), builds on
AndroidX Media3, OkHttp, Coil, Gson and Reorderable (Apache 2.0), and casts with Google Play services.

ziptv is only a player. It doesn't provide, host or link to any channels and isn't affiliated with any IPTV
provider.
