---
cwd: ..
---

# Set the clock

The frame has no network, so it cannot get the time by itself.
[Connect the frame](check.md#connect-the-frame) with ADB Access on before you run these steps.

## 1. Set the time and the time zone

This step copies both values from the Mac.

```sh {"name":"clock-set"}
mise exec -- bb scripts/clock.clj set
```

## 2. Compare the clock with the Mac

This step fails if the difference is more than 5 seconds.

```sh {"name":"clock-status"}
mise exec -- bb scripts/clock.clj status
```
