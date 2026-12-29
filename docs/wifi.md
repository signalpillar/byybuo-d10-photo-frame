---
cwd: ..
---

# Turn Wi-Fi off

The frame must stay off every network, because it still has open root access.
[Connect the frame](check.md#connect-the-frame) with ADB Access on before you run these steps.

## 1. Turn Wi-Fi off

```sh {"name":"wifi-disable"}
mise exec -- bb scripts/wifi.clj disable
```

## 2. Confirm the result

This step fails if Wi-Fi is on.

```sh {"name":"wifi-status"}
mise exec -- bb scripts/wifi.clj status
```

> [!WARNING]
> This is a setting, not a lock.
> An app on the frame, or a person who uses its Wi-Fi menu, can turn Wi-Fi on again.
> Do not enter a Wi-Fi password on the frame.

## Undo

```sh {"name":"wifi-enable"}
mise exec -- bb scripts/wifi.clj enable
```
