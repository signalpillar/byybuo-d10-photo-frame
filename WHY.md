# Why this setup is a joy to use

One gift with adware in its firmware, one USB cable, and one evening.
At the end, the frame has its own app, its own Wi-Fi network and no connection to the internet.

This page is a thank-you note to the person and the tools that made that possible.

```mermaid
flowchart TD
    RE["🔍 Public report<br/>tells us where to look"] --> BB
    MI["🧰 mise<br/>installs the tools"] --> RU["📖 runme<br/>runs the documents"]
    RU --> BB["⭐ Babashka<br/>does the work"]
    BB --> AD["🔌 adb<br/>talks to the frame"]
    BB --> AN["📱 Android build tools<br/>make the app"]
    BB --> ED["📄 EDN file<br/>settings and indicators"]
    AD --> FR["🖼️ An offline photo frame"]
    AN --> FR
```

## First of all: thank you, Michael Owens

[Michael Owens](https://github.com/michaelowens) took a D10 frame apart before us, and [wrote everything down](https://github.com/michaelowens/photo-frame-dashboard/blob/9da6ff69e0ef58f871ab276b0fe6a03980869860/docs/byybuo-d10-sc8830.md).

| The report gave us | What it saved us |
|---|---|
| The name, the folder and the SHA-256 of the adware loader | We knew where to look, and could prove that our frame has the same file. |
| The reason why ADB disappears | The firmware waits for an "unlocked" signal from a lock screen that does not exist. |
| The one command that sends this signal | It is now the **Connect to Mac** button in our app. |
| A list of what did not work | We did not have to find out again. |

> [!TIP]
> Do you have a different cheap photo frame?
> Look at [photo-frame-dashboard](https://github.com/michaelowens/photo-frame-dashboard).
> It has reports on more frames.

## Babashka: the star of the show

[Babashka](https://babashka.org) is Clojure for scripts, in one small binary.
Eight scripts with fewer than 800 lines check the frame, back it up, disable the adware, set the clock, send photos, and build an Android app.

| We need | In a Bash script | In Babashka |
|---|---|---|
| Test the upload page | `curl` and a cookie file | `babashka.http-client`, built in |
| Read JSON from the frame | install `jq` | `cheshire`, built in |
| Compare a SHA-256 | cut the text output of a tool | Java's own classes, built in |
| A list of indicators | text with quotes in quotes | EDN: plain data |
| Tests | another tool | `clojure.test`, built in |
| Start time | fast | **0.02 seconds** |

### 📄 The adware check is data

Each indicator is one line in `config.edn`.
Here are three of them:

```clojure
[[:loader-package "pm path com.android.system.tracelog"]
 [:loader-folder  "ls -l /system/priv-app/nonpoisonous"]
 [:srtd-binary    "ls -l /system/xbin/srtd"]]
```

To look for one more thing, you add one line and no code.

### 📱 An Android app without Gradle

The build is one Babashka function that calls five Android and Java tools in sequence.
There is no build server, no plugin and no wrapper.
The result is an app of about 260 KB, with a web server, QR codes, a slideshow and a night mode.

> [!TIP]
> Thank you, [Michiel Borkent](https://github.com/borkdude) and all contributors.
> If Babashka saves you an evening too, [support the work](https://github.com/sponsors/borkdude).

## mise: the same tools, every time

[mise](https://mise.jdx.dev) installs the tools that `mise.toml` names, and only for this folder.

This matters more than usual here, because `adb` has full control of the frame.
So we pin the `adb` archive itself, by version and by checksum:

```toml
[tools."http:platform-tools"]
version = "37.0.1"
url = "https://dl.google.com/android/repository/platform-tools_r37.0.1-darwin.zip"
checksum = "sha256:ee39ad5967e95c2a07f04dbcbde96b1a0c916ba376096db5d2f498b7727a5d1d"
```

No plugin was necessary for that: a URL and a checksum are sufficient.

> [!TIP]
> Thank you, [Jeff Dickey](https://github.com/jdx) and all contributors.

## The supporting cast

| Tool | What it does here | Why we like it |
|---|---|---|
| 📖 [runme](https://runme.dev) | Runs the code cells of the README and the guides | The guide is the program, so the two cannot drift apart. |
| 🔌 [adb](https://developer.android.com/tools/adb) | Talks to the frame over USB | It still speaks to Android 6.0, ten years later. |
| 🔳 [ZXing](https://github.com/zxing/zxing) | Draws the two QR codes | You scan, and never type a password. |
| 🖼️ [ImageMagick](https://imagemagick.org) | Makes smaller copies of photos | It also removes the location from each photo. |
| 🧜 [Mermaid](https://mermaid.js.org) | Draws the diagrams | A picture that you can read in a diff. |
| 🌳 Git | Shows each step, the wrong turns included | The adware came back once after a restart, and the history shows how we fixed that. |

## What we like most

- 🔁 **You can undo it.** The scripts disable packages and do not delete them.
- 🔍 **You can check it.** The first step only reads, and shows the evidence.
- 🔒 **It needs no trust in a cloud.** There is no account, no server and no internet.
- 🎁 **The gift is a gift again.** It shows family photos, and the adware loader stays off.

Small tools, plain data, and a stranger who took the time to write a good report.
That is a good way to rescue a photo frame.
