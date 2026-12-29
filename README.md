# Photo frame check

This project makes a Byybuo D10 photo frame safer to use offline.
**The frame has a preinstalled adware loader.**
The [check results](docs/check.md#results) give the details.

> [!WARNING]
> Keep the frame off every network, including guest Wi-Fi.
> Do not accept a firmware update or a Frameo update.

## Quick start

You need macOS, [mise](https://mise.jdx.dev), [runme](https://runme.dev), and a USB-A to USB-C data cable.

```sh {"name":"setup"}
runme run tools doctor test
```

## Procedures

Run each cell from the project folder with `runme run <name>`.

| Document | Purpose | Changes the frame |
| --- | --- | --- |
| [Check](docs/check.md) | Find the reported adware and root access | No |
| [Back up](docs/backup.md) | Copy the system partitions to the Mac | No |
| [Disable packages](docs/packages.md) | Stop the adware loader and Bluetooth without deleting them | Yes, with an undo step |
| [Turn Wi-Fi off](docs/wifi.md) | Keep the frame off every network | Yes, with an undo step |
| [Set the clock](docs/clock.md) | Copy the time and time zone from the Mac | Yes |
| [Test the frame's own Wi-Fi](docs/hotspot.md) | Find out if a phone can connect directly to the frame | For 90 seconds only |
| [Photo Frame app](docs/app.md) | Add photos from a phone, without a cable or internet | Yes, you can remove the app |
| [Copy photos](docs/photos.md) | Send photos over USB, without a network | Adds photos only |

The indicators come from a [public report on one D10 unit](https://github.com/michaelowens/photo-frame-dashboard/blob/9da6ff69e0ef58f871ab276b0fe6a03980869860/docs/byybuo-d10-sc8830.md).

## Setup steps

### 1. Install the tools

`mise.toml` pins each tool version.
It also pins the `adb` archive by SHA-256.

```sh {"name":"tools"}
mise trust mise.toml && mise install http:platform-tools babashka aqua:runmedev/runme
```

### 2. Check the adb version

This step fails if `adb` is not the pinned version.

```sh {"name":"doctor"}
mise exec -- bb scripts/frame.clj doctor
```

### 3. Test the script

The tests use fixtures, so they do not need the frame.

```sh {"name":"test"}
mise exec -- bb test/frame_test.clj && mise exec -- bb test/procedure_test.clj && mise exec -- bb test/night_test.clj
```
