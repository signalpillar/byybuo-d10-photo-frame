# Byybuo D10 photo frame: from adware to a safe offline frame

**This photo frame came with adware in its firmware.**
**This project finds the adware, disables it, and replaces the photo app, so that the frame works without internet.**

## The problem

The Byybuo D10 is a cheap 10-inch Android photo frame that runs the Frameo app.
We checked one frame that was a gift, and found this:

| What we found | Why it is a problem |
| --- | --- |
| An adware loader, `com.android.system.tracelog` | It can install apps silently and run commands from its server. |
| `srtd` and SuperSU | They can give any app on the frame full control. |
| Android 6.0 with a security patch from May 2016 | Later security faults are not repaired. |
| Frameo turns Wi-Fi on at each start | The frame can join a network again without a question. |

The loader is in the system partition, so a factory reset does not remove it.
[Michael Owens](https://github.com/michaelowens) wrote a [public report](https://github.com/michaelowens/photo-frame-dashboard/blob/9da6ff69e0ef58f871ab276b0fe6a03980869860/docs/byybuo-d10-sc8830.md) that analysed the same loader on a different D10.
The file on our frame has the same SHA-256.

## The solution

The loader needs the internet to get its commands.
So we keep the frame off every network, and send photos to it directly.

1. **Check** the frame over USB with commands that only read.
2. **Back up** the system partitions.
3. **Disable** the loader and Bluetooth, with an undo step for each.
4. **Replace** Frameo with a small app that shows the photos and keeps Wi-Fi off.

To add photos, a phone joins a Wi-Fi network that the frame makes itself.
That network has no internet, and it stops after 15 minutes.

```mermaid
flowchart LR
    phone["Your phone"] -->|"Wi-Fi of the frame"| page["Upload page<br/>needs a PIN"]
    subgraph frame["Photo frame"]
        page --> photos[("Photo folder<br/>DCIM")]
        photos --> slides["Slideshow"]
    end
    mac["Mac"] -->|"USB cable"| photos
```

<img src="docs/images/upload-page.png" alt="The upload page on a phone, with sample photos" width="240">

## Is your frame affected?

> [!WARNING]
> Keep the frame off every network until you know the result.
> If you can return the frame, return it.

You need a Mac, [mise](https://mise.jdx.dev), [runme](https://runme.dev) and a USB data cable.

1. Get the project, and open its folder.
2. Install the tools and run the tests.

   ```sh {"name":"setup"}
   runme run tools doctor test
   ```

3. Follow [Check the frame](docs/check.md).

A clean result is not proof of safety, because other firmware can use other names.

## Do the same on your frame

> [!CAUTION]
> We tested this on one frame, with firmware `D10_Byybuo_Frameo1.27_202508211526_V1`.
> Frames with the same name can have different hardware.
> No one has tested a restore from the backup.

Do these steps in order.

| Step | Guide | Changes the frame |
| --- | --- | --- |
| 1. Find the adware | [Check](docs/check.md) | No |
| 2. Copy the system partitions | [Back up](docs/backup.md) | No |
| 3. Disable the loader and Bluetooth | [Disable packages](docs/packages.md) | Yes, with an undo step |
| 4. Turn Wi-Fi off | [Wi-Fi](docs/wifi.md) | Yes, with an undo step |
| 5. Test the Wi-Fi network of the frame | [Own Wi-Fi](docs/hotspot.md) | For 90 seconds only |
| 6. Install the app and make it the start screen | [App](docs/app.md) | Yes, with an undo step |
| 7. Set the clock | [Clock](docs/clock.md) | Yes |

## What this does not solve

- The loader is disabled, not deleted.
  A factory reset enables it again.
- `srtd`, SuperSU and the Adups updater are still active.
- There can be other bad software that we did not find.

For these reasons, the frame must stay offline.

## All documents

| Document | Read it to |
| --- | --- |
| [Use the photo frame](docs/use.md) | Add photos, and change the settings or the night mode |
| [Set up the Mac](docs/setup.md) | Install the tools |
| [Copy photos](docs/photos.md) | Send a folder of photos over USB |
| [Connection problems](docs/check.md#if-the-frame-does-not-connect) | Get the USB connection back |
| [App](docs/app.md) | Build, install and test the app |

> [!IMPORTANT]
> If you build the app, keep a copy of the `signing/` and `backup/` folders.
> Git ignores both, and an app update needs the key in `signing/`.

## Thanks

This project stands on the work of [Michael Owens](https://github.com/michaelowens).
The [report on the D10](https://github.com/michaelowens/photo-frame-dashboard/blob/9da6ff69e0ef58f871ab276b0fe6a03980869860/docs/byybuo-d10-sc8830.md) gave us the adware indicators, and the reason why ADB disappears.
It told us where to look.

We also like our tools very much: read [why this setup is a joy to use](WHY.md).
