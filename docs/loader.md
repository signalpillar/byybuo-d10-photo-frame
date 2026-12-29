---
cwd: ..
---

# Disable the adware loader

These steps stop the loader `com.android.system.tracelog`.
They do not delete it, and they do not change `/system`.
First, [back up the frame](backup.md).

> [!WARNING]
> The frame is not safe for a network after these steps.
> `srtd`, SuperSU and the Adups updater stay on the frame.
> A factory reset enables the loader again.

## 1. Disable the package

This step first verifies the backup, and stops if the backup is not complete.
Android writes the new setting to disk after some seconds.
The step waits for that, because an earlier restart loses the setting.

```sh {"name":"loader-disable"}
mise exec -- bb scripts/loader.clj disable
```

## 2. Restart the frame

```sh {"name":"restart"}
mise exec -- adb reboot
```

If ADB does not become ready after the restart, disconnect the USB cable and connect it again.

## 3. Confirm the result

This step fails if the package is enabled or if one of its processes runs.

```sh {"name":"loader-status"}
mise exec -- bb scripts/loader.clj status
```

## Undo

```sh {"name":"loader-enable"}
mise exec -- bb scripts/loader.clj enable
```
