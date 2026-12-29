---
cwd: ..
---

# Turn Wi-Fi off

The frame must stay off every network, because it still has open root access.
[Connect the frame](check.md#connect-the-frame) with ADB Access on before you run these steps.

> [!TIP]
> The [Photo Frame app](app.md) keeps Wi-Fi off automatically.
> You need these steps only if the app is not on the frame.

## 1. Turn Wi-Fi off

```sh {"name":"wifi-disable"}
mise exec -- bb scripts/wifi.clj disable
```

## 2. Remove the saved networks

Android and Frameo each keep a copy of the network name.
When Frameo starts, it turns Wi-Fi on and adds its own copy to Android again.
On 29 December 2026, the frame joined an open public hotspot two times in this way.

1. On the frame, open Settings → Wi-Fi, and remove the saved network there.
2. Run this step to remove the copy in Android.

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
> Frameo turns Wi-Fi on each time it starts.
> Check the state after each restart.
> Do not enter a Wi-Fi password on the frame.

## Undo

This step has no effect while the Photo Frame app is on the frame.

```sh {"name":"wifi-enable"}
mise exec -- bb scripts/wifi.clj enable
```
