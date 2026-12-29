---
cwd: ..
---

# Copy photos to the frame

This procedure copies photos over USB, without a network.
You need ImageMagick (`brew install imagemagick`), which mise does not pin here.
The test used version 7.1.2-39.

## 1. Choose the photos

Put copies of your photos in the `photos/` folder of this project.
Git ignores that folder.
The script sends all photos in it, so do not put private documents there.
If you delete a photo on the frame, remove it from `photos/` too, or the next run sends it again.

## 2. Copy the photos

1. [Connect the frame](check.md#connect-the-frame) with ADB Access on.
2. Run this step.

It makes smaller copies in `prepared/`, at most 1280 x 800 pixels, and removes metadata such as the location.
It then copies them to `DCIM` on the frame and compares the MD5 of each file.
You can run it again: it skips photos that are already on the frame.

```sh {"name":"photos"}
mise exec -- bb scripts/photos.clj send
```

## 3. Confirm the result

The Photo Frame app shows the new photos next.

<details>
<summary>If you use Frameo for the slideshow</summary>

Before you copy the photos, open Settings → Manage photos → Transfer from computer.
Set "Enable transfer from computer" to on, and keep that screen open.
Frameo finds new photos only while that screen is open.

Frameo also shows "2 unsupported files".
These are the folders `Camera` and `.thumbnails` in `DCIM`, so you can ignore them.

</details>
