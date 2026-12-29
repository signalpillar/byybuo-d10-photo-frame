---
cwd: ..
---

# Disable the adware loader and Bluetooth

These steps stop the loader `com.android.system.tracelog` and the Bluetooth apps.
They do not delete the apps, and they do not change `/system`.
First, [back up the frame](backup.md).

> [!WARNING]
> The frame is not safe for a network after these steps.
> `srtd`, SuperSU and the Adups updater stay on the frame.
> A factory reset enables the loader and Bluetooth again.

## 1. Disable the loader

This step first verifies the backup, and stops if the backup is not complete.
Android writes the new setting to disk after some seconds.
The step waits for that, because an earlier restart loses the setting.

```sh {"name":"loader-disable"}
mise exec -- bb scripts/packages.clj disable loader
```

## 2. Restart the frame

```sh {"name":"restart"}
mise exec -- adb reboot
```

If ADB does not become ready after the restart, disconnect the USB cable and connect it again.

## 3. Confirm the result

This step fails if the package is enabled or if one of its processes runs.

```sh {"name":"loader-status"}
mise exec -- bb scripts/packages.clj status loader
```

## 4. Disable Bluetooth

The frame does not need Bluetooth, and its last security patch is from May 2016.

```sh {"name":"bluetooth-disable"}
mise exec -- bb scripts/packages.clj disable bluetooth
```

```sh {"name":"bluetooth-status"}
mise exec -- bb scripts/packages.clj status bluetooth
```

## Undo

```sh {"name":"loader-enable"}
mise exec -- bb scripts/packages.clj enable loader
```

```sh {"name":"bluetooth-enable"}
mise exec -- bb scripts/packages.clj enable bluetooth
```
