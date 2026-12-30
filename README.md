<img src="logo/logo.png" width="96" alt="A pixel dog with headphones">

# Dog on Loop TV

A new home screen for Android TV and Google TV. Live wallpapers, lyrics, what to watch tonight, one row to continue everything, YouTube without sponsor parts, and your phone as the remote. Free, no account, no ads, and your old home screen comes back whenever you want it.

![The home screen on a TV in a dark living room](logo/tv.jpg)

**[See it and install it: tv.dogonloop.com](https://tv.dogonloop.com)** · [Docs](https://tv.dogonloop.com/docs/)

## Install

| | |
|---|---|
| **Phone** (easiest) | Get the [phone app](https://github.com/dogonloop/dog-on-loop-tv/releases/latest/download/dog-on-loop-phone.apk), tap "Put it on my TV", tap your TV |
| **Windows** | [Download](https://github.com/dogonloop/dog-on-loop-tv/releases/latest/download/dog-on-loop-tv-windows.zip), unpack, open "Install on a TV" |
| **Your AI** | Paste: *Put Dog on Loop on my Android TV. Read https://tv.dogonloop.com/install.md and follow it.* |
| **Any computer** | `npx github:dogonloop/dog-on-loop-tv` (needs Node.js 18) |
| **USB stick or TV alone** | [dog-on-loop-tv.apk](https://github.com/dogonloop/dog-on-loop-tv/releases/latest/download/dog-on-loop-tv.apk). The Home button then keeps opening your old home screen |

Your TV needs Android 6 or newer. It has been used every day on an older Sony Bravia with Android 8 and tested on virtual TVs with Android 6, 8, 9, 11, 12, 14 and 16. **Yours isn't one of them? [Tell us how it went](https://github.com/dogonloop/dog-on-loop-tv/issues/new/choose).** That helps the most right now.

## What it does to your TV

It adds one app and gives it the Home button. The TV's own home screen is switched off, never deleted, and only after the new one has opened and stayed open. If anything breaks in between, the TV switches its own one on again by itself. To go back: Quick panel, "Original TV".

## What it connects to

No account, no ads, and no statistics sent to us. Your name, your photos and what you watched stay on your TV and your phone. The apps ask these services directly, and they see your internet address like any website does:

| Service | What for |
|---|---|
| Open-Meteo | Weather, air quality and the city search. Gets the place you chose |
| LRCLIB | Lyrics. Gets the song, the artist and the length |
| Cinemeta, MetaHub, WatchHub, AniList | Films, series and anime, their pictures, also as wallpapers, and which app has them |
| Wallhaven | The wallpaper search. Gets the words you search for |
| OpenSubtitles, through Stremio | Subtitles. Gets the film or episode |
| YouTube | Free episodes, trailers and searches. Once you connect it, also what plays on this TV and where, to skip sponsors and ads |
| SponsorBlock | Which parts of a YouTube video are sponsors. Gets four letters of a scrambled number, not the video |
| IntroDB, AniSkip | Where an intro is, for videos sent from your phone. Get the show and the episode |
| GamerPower | Free PC games. Gets nothing about you |
| GitHub, jsDelivr | Updates, wallpapers, and your level if you enter a GitHub name |

The phone app has a web browser. It opens the pages you go to and searches with Google. Speaking to it uses the speech recognition of your phone, which is usually Google's. The remote, your photos, your calendar and "this phone is ringing" (the last two are off until you turn them on) go from the phone to the TV over your own Wi-Fi.

What the TV app is allowed to do, and why:

- **Notification access:** to know which song is playing.
- **Record audio:** Android's name for reading the TV's own sound, for the beat and for listening with headphones. It doesn't use a microphone.
- **Install apps:** for its own updates and the phone app.
- **Change settings:** for switching home screens and the screensaver.
- **Draw over other apps:** for brightness, the night look and the timer in every app.
- **See the Wi-Fi:** whether the TV is online and how strong the signal is. The password stays unknown.
- **TV channels:** for its own row on the original home screen, so there is a way back.
- **Debugging, which its owner allows on the TV:** for switching home screens, and for a small helper that presses the phone's buttons in other apps and, on Android 12 or newer, passes the sound on to the phone. It listens only on the TV itself and only to this app.
- **Start at boot:** so it's there when the TV is.

## What is in here

| Folder | |
|---|---|
| `tv-app` | The home screen. Plain Java, OpenGL ES 2, no framework |
| `phone-app` | The remote, the browser that sends videos to the TV, and the two-tap installer |
| `install-anywhere` | The installer for any computer, also as an MCP server. Node.js without dependencies |
| `installer` | The one for Windows. PowerShell |
| `logo` | The dog, and the script that draws him in every size |

The wallpapers live in [their own project](https://github.com/dogonloop/dog-on-loop-walls).

## Build it yourself

You need Python 3, a JDK 17, and the Android SDK with build-tools and one platform (34 or newer). There is no Gradle. The scripts are written for Windows.

```
python tv-app/get-libs.py
python phone-app/get-libs.py
python get-walls.py
python phone-app/build.py
python tv-app/build.py light
```

The first build makes a signing key of its own in `tv-app/signing.keystore`. An app signed with your key can't update one signed with ours: remove the old one from the TV first.

## Help

Bugs, ideas and TVs that behave oddly: [open an issue](https://github.com/dogonloop/dog-on-loop-tv/issues). Pull requests are welcome. Run `python api-check.py tv-app 23` before you send one: it finds calls that old TVs don't know.

## License

The code is under the [GPL 3.0](LICENSE): use it, change it, share it, keep it open. The wallpapers, app logos and characters are not part of that and belong to their owners. Everything else we use is in [CREDITS.md](CREDITS.md).

Dog on Loop isn't connected to Google, Sony, or any of the apps and series you see in it.
