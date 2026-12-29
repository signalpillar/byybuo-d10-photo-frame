---
cwd: ..
---

# Set up the Mac

Run `runme run setup` in the project folder to do all three steps.

## Before you start

| Tool | Purpose |
| --- | --- |
| [mise](https://mise.jdx.dev) | Installs the pinned versions of the other tools |
| [runme](https://runme.dev) | Runs the commands in these documents |
| ImageMagick (`brew install imagemagick`) | Makes smaller copies of photos |
| `android-sdk@23.0` in mise | Builds the app, with build tools 36.0.0 and the `android-36` platform |

`mise.toml` does not pin ImageMagick or the Android SDK.

## 1. Install the tools

`mise.toml` pins the version of each tool.
It also pins the `adb` archive by SHA-256.

```sh {"name":"tools"}
mise trust mise.toml && mise install http:platform-tools babashka java aqua:runmedev/runme
```

## 2. Check the adb version

This step fails if `adb` is not the pinned version.

```sh {"name":"doctor"}
mise exec -- bb scripts/frame.clj doctor
```

## 3. Test the scripts

The tests do not need the frame.

```sh {"name":"test"}
mise exec -- bb test/frame_test.clj && mise exec -- bb test/procedure_test.clj && mise exec -- bb test/night_test.clj
```
