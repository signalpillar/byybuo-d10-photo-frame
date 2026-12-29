# Photo frame check

This project checks a Byybuo D10 photo frame for reported adware and root access.
The checks only read information from the frame.

> [!WARNING]
> Keep the frame off every network, including guest Wi-Fi, until the check is complete.
> Do not accept a firmware update or a Frameo update.

The indicators come from a [public report on one D10 unit](https://github.com/michaelowens/photo-frame-dashboard/blob/9da6ff69e0ef58f871ab276b0fe6a03980869860/docs/byybuo-d10-sc8830.md).

## Quick start

You need macOS, [mise](https://mise.jdx.dev), [runme](https://runme.dev), and a USB-A to USB-C data cable.

```sh {"name":"setup"}
runme run tools doctor test
```

Then connect the frame and run `runme run watch`.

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
mise exec -- bb test/frame_test.clj
```

## Check the frame

1. Connect the frame to its own power adapter.
2. Connect the frame to the Mac with the data cable.
3. On the frame, open Settings → About → Beta Program → ADB Access, and set it to on.

### See the connected devices

```sh {"name":"status"}
mise exec -- bb scripts/frame.clj status
```

### Watch a restart

Start this step, then restart the frame.
It prints each USB and ADB change for 15 minutes.
If ADB becomes ready, it runs the checks immediately.

```sh {"name":"watch"}
mise exec -- bb scripts/frame.clj watch
```

### Run the checks

This step writes a full report to `reports/`.
Git ignores that folder, because a report contains the serial number.

```sh {"name":"check"}
mise exec -- bb scripts/frame.clj check
```

### Compare the loader hash

Run this step only if the checks find the loader.
It copies the APK to `pulled/` and does not run it.

```sh {"name":"loader"}
mise exec -- bb scripts/frame.clj loader
```

## Read the result

| Result | Meaning |
| --- | --- |
| Adware indicators found | Strong evidence that this unit has the reported loader. |
| Other risks found | The loader was not found, but root access or the Adups updater is present. |
| Incomplete | One or more checks did not finish, so there is no conclusion. |
| No known indicators | Not proof of safety. Other firmware can use other names. |

## Results

**This frame has the reported adware loader.**
The check ran on 29 December 2026 over USB, with read-only commands.

| Item | Result |
| --- | --- |
| Firmware | `D10_Byybuo_Frameo1.27_202508211526_V1` |
| Chipset | `sc8830` |
| Android | 6.0, security patch 2016-05-01 |
| Loader APK | Present, and its SHA-256 matches the report |
| Loader processes | `com.android.system.tracelog` and `com.android.onego.w` are running |
| `srtd` | Running as root, with a world-writable socket |
| SuperSU | `su` is present and `daemonsu` is running |
| Adups updater | Present. The first `pm path` command did not finish, but a second one found it. |

The firmware is a different build from the build in the report.
On this frame, ADB became ready without an extra app or a root command.
