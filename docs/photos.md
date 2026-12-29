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

## 2. Copy the photos

[Connect the frame](check.md#connect-the-frame) with ADB Access on, then run this step.
It makes smaller copies in `prepared/`, at most 1280 x 800 pixels, and removes metadata such as the location.
It then copies them to `DCIM/Camera` on the frame and compares the MD5 of each file.
You can run it again: it skips photos that are already on the frame.

```sh {"name":"photos"}
mise exec -- bb scripts/photos.clj send
```

## 3. Show the photos

On the frame, open Settings → Manage photos → Import photos.
This step is not tested yet.
