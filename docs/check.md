---
cwd: ..
---

# Check the frame

These steps only read information from the frame.

## Connect the frame

1. Connect the frame to its own power adapter.
2. Connect the frame to the Mac with the data cable.
3. On the frame, open Settings → About → Beta Program → ADB Access, and set it to on.

## See the connected devices

```sh {"name":"status"}
mise exec -- bb scripts/frame.clj status
```

## Watch a restart

Start this step, then restart the frame.
It prints each USB and ADB change for 15 minutes.
If ADB becomes ready, it runs the checks immediately.

```sh {"name":"watch"}
mise exec -- bb scripts/frame.clj watch
```

## Run the checks

This step writes a full report to `reports/`.
Git ignores that folder, because a report contains the serial number.

```sh {"name":"check"}
mise exec -- bb scripts/frame.clj check
```

## Compare the loader hash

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
