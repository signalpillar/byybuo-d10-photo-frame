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

## 2. Remove the saved networks

Frameo saved an open public hotspot on 29 December 2026, and joined it again after a restart.
This step removes all saved networks, so that the frame has nothing to join.

```sh {"name":"wifi-forget"}
mise exec -- bb scripts/wifi.clj forget
```

## 3. Confirm the result

This step fails if Wi-Fi is on.

```sh {"name":"wifi-status"}
mise exec -- bb scripts/wifi.clj status
```

> [!WARNING]
> This is a setting, not a lock.
> Frameo turned Wi-Fi on again after a restart.
> Check the state after each restart.
> Do not enter a Wi-Fi password on the frame.

## Undo

```sh {"name":"wifi-enable"}
mise exec -- bb scripts/wifi.clj enable
```
