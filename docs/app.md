---
cwd: ..
---

# Photo Frame app

The app shows the photos in `DCIM`, and lets you add photos from a phone.
It needs no internet, no router and no cable.

## Add photos from a phone

1. Touch the screen of the frame, then touch **Add photos**.
2. Scan the first QR code to join the Wi-Fi network `PhotoFrame`.
3. Scan the second QR code to open the upload page.
4. Choose the photos.
   The new photos come next in the slideshow.
5. Touch **Stop** on the frame.

The network stops automatically after 15 minutes.

> [!TIP]
> If the page does not open, turn mobile data and VPN off on your phone.
> The network has no internet, so the phone can send the request through mobile data.

## Settings

Touch the screen, then touch **Settings**.
Touch a setting to select its next value.

| Setting | Values |
| --- | --- |
| Time for each photo | 5, 10, **15** or 30 seconds, 1 or 5 minutes |
| Photo size | **Full photo with blurred edges**, full photo with black edges, or fill the screen |
| Order | **Random** or newest first |
| Clock | **Off** or on |
| Screen off at | **Never**, 20:00, 21:00, 22:00, 23:00 or 00:00 |
| Screen on at | 05:00, 06:00, **07:00**, 08:00 or 09:00 |

The standard values are bold.
"Fill the screen" cuts the edges of photos that have a different shape from the screen.

At night, the screen is black at the lowest brightness.
Touch it to wake it for two minutes.
The screen does not turn off fully, because the frame has no button to turn it on again.

## Change between apps

The frame has no Back or Home button.

- To leave the app, touch the screen, then touch **Open Frameo** or **Android settings**.
- To come back, touch the round button in the bottom right corner.

## Connect to the Mac

Touch the screen, then touch **Connect to Mac**.
The app turns USB debugging on, and sends the unlock signal that the firmware waits for.
The USB debugging switch in the Android settings is not sufficient, because it does not send that signal.
This button needs SuperSU, which is still on the frame.

## Find out why a session stopped

The app writes the reason to the Android log: the Stop button, the time limit, too many wrong PINs, or an app start.

```sh {"name":"app-log"}
mise exec -- adb shell "logcat -d -v time | grep PhotoFrame"
```

The time limit was tested in two parts on 29 December 2026.
The alarm was set for 15 minutes after the start, and an early call of the same alarm code stopped the network.

## Protection

| Item | Protection |
| --- | --- |
| Wi-Fi network | Is on only during a session. It has a random password and no internet route. |
| Normal Wi-Fi | The app turns it off each time that Android or another app turns it on. |
| Upload page | Needs a PIN that is new for each session. After 10 wrong PINs, the session stops. |
| Photos | The phone sends a smaller copy without location data. The frame makes a new JPEG from it. |
| Files | The page can read and delete only photos directly in `DCIM`. |

The page uses HTTP, so only the Wi-Fi password protects the photos during the transfer.
Do not give that password to other people.

## Build and install

The build uses the Android SDK tools directly, without Gradle.
It creates a signing key in `signing/` one time.
Git ignores that folder, so keep a copy of it: an update of the app needs the same key.

```sh {"name":"app-build"}
mise exec -- bb scripts/app.clj build
```

[Connect the frame](check.md#connect-the-frame) with ADB Access on, then install the app.

```sh {"name":"app-install"}
mise exec -- bb scripts/app.clj install
```

```sh {"name":"app-open"}
mise exec -- bb scripts/app.clj open
```

## Start the app with the frame

This step makes the app the start screen, then disables Frameo.
Your photos and the Frameo data stay on the frame.

```sh {"name":"app-home"}
mise exec -- bb scripts/app.clj home
```

To go back to Frameo from the Mac, run this step.

```sh {"name":"app-home-undo"}
mise exec -- bb scripts/app.clj home-undo
```

To go back without the Mac, touch the screen, then open Android settings → Apps → Frameo → Enable.

## Test the upload page

Touch **Add photos** on the frame first.
The test uploads one image over USB, checks it, and deletes it.
It needs ImageMagick.

```sh {"name":"app-test"}
mise exec -- bb scripts/app.clj test
```

## Remove the app

This step enables Frameo again first.
The photos stay on the frame.

```sh {"name":"app-uninstall"}
mise exec -- bb scripts/app.clj uninstall
```
