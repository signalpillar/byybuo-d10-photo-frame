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

## Change between apps

The frame has no Back or Home button.

- To leave the app, touch the screen, then touch **Open Frameo** or **Android settings**.
- To come back, touch the round button in the bottom right corner.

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
