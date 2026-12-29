# Photo Frame

**A Byybuo D10 photo frame that works without internet, with photos that you send directly from your phone.**

The frame came with a preinstalled adware loader.
This project disables the loader and replaces the Frameo app with a small slideshow app.

> [!WARNING]
> Never connect the frame to a Wi-Fi network, and never do a factory reset.
> The adware loader is disabled, not deleted, and a factory reset enables it again.

## Quick start: add photos

1. Touch the screen of the frame, then touch **Add photos**.
2. Scan the first code to join the Wi-Fi network of the frame.
3. Scan the second code to open the upload page, then choose your photos.
4. Touch **Stop** on the frame when you finish.

New photos come next in the slideshow.

> [!TIP]
> If the page does not open, turn mobile data and VPN off on your phone.

<img src="docs/images/upload-page.png" alt="The upload page on a phone, with sample photos" width="280">

## Use the frame

Touch the screen to open the panel.

| You want to | Touch |
| --- | --- |
| Add or delete photos | **Add photos** |
| Change the photo time, photo size, order, clock or night mode | **Settings** |
| Connect the frame to the Mac | **Connect to Mac** |
| Return from another app | The round purple button in the bottom right corner |

The [app guide](docs/app.md) explains each setting.

## How it works

```mermaid
flowchart LR
    phone["Your phone"] -->|"Wi-Fi of the frame"| page["Upload page<br/>needs a PIN"]
    subgraph frame["Photo frame"]
        page --> photos[("Photo folder<br/>DCIM")]
        photos --> slides["Slideshow"]
    end
    mac["Mac"] -->|"USB cable"| photos
```

The frame makes its own Wi-Fi network only while you add photos.
The network stops after 15 minutes if you do not touch **Stop**.
It has no connection to the internet or to your home network.

## What is on the frame

This table shows the state on 29 December 2026.

| Item | State | Can it come back? |
| --- | --- | --- |
| Adware loader | Disabled | Yes, after a factory reset |
| Frameo app | Disabled | Yes, you can enable it in the Android settings |
| Bluetooth | Disabled | Yes, after a factory reset |
| Normal Wi-Fi | Off | The app turns it off each time |
| `srtd`, SuperSU, Adups updater | **Still active** | - |

The last row is the reason to keep the frame off every network.
The [check results](docs/check.md#results) give the evidence.

## Work on the frame from the Mac

You need macOS, [mise](https://mise.jdx.dev), [runme](https://runme.dev), ImageMagick and a USB data cable.
The [setup guide](docs/setup.md) gives the details.

1. Install the tools and run the tests.

   ```sh {"name":"setup"}
   runme run tools doctor test
   ```

2. Connect the cable, then touch **Connect to Mac** on the frame.
3. Run `runme run status` to see the connection.

| Task | Command | Guide |
| --- | --- | --- |
| Send a folder of photos | `runme run photos` | [Copy photos](docs/photos.md) |
| Install a new version of the app | `runme run app-build app-install` | [App](docs/app.md) |
| Check that the adware loader is off | `runme run loader-status` | [Disable packages](docs/packages.md) |
| Correct the time | `runme run clock-set` | [Clock](docs/clock.md) |
| Fix a connection problem | - | [Connection table](docs/check.md#if-the-frame-does-not-connect) |

> [!CAUTION]
> `runme run photos` sends every photo in `photos/`, also the photos that you deleted on the frame.
> Remove those photos from `photos/` first.

> [!IMPORTANT]
> Copy the folders `signing/` and `backup/` to another disk.
> Git ignores both.
> An app update needs the key in `signing/`.

<details>
<summary>Prepare another D10 frame from the start</summary>

Do these steps in order.
Read each guide before you run its commands.

| Step | Commands | Guide |
| --- | --- | --- |
| 1. Find the adware | `check`, `loader` | [Check](docs/check.md) |
| 2. Back up the system | `backup`, `backup-verify` | [Back up](docs/backup.md) |
| 3. Disable the loader and Bluetooth | `loader-disable`, `bluetooth-disable` | [Disable packages](docs/packages.md) |
| 4. Turn Wi-Fi off | `wifi-disable`, `wifi-forget` | [Wi-Fi](docs/wifi.md) |
| 5. Test the Wi-Fi network of the frame | `hotspot-build`, `hotspot-test` | [Own Wi-Fi](docs/hotspot.md) |
| 6. Install the app and make it the start screen | `app-build`, `app-install`, `app-home` | [App](docs/app.md) |
| 7. Set the clock | `clock-set` | [Clock](docs/clock.md) |

Run each command with `runme run <name>`.

</details>

## Source

The adware indicators come from a [public report on one D10 unit](https://github.com/michaelowens/photo-frame-dashboard/blob/9da6ff69e0ef58f871ab276b0fe6a03980869860/docs/byybuo-d10-sc8830.md).
