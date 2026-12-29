---
cwd: ..
---

# Back up the frame

These steps copy the system partitions from the frame to `backup/` on the Mac.
They only read from the frame.
Make this backup before you change anything on the frame.

> [!WARNING]
> No one has tested a restore from this backup on this frame.

## 1. Copy the partitions

This step copies about 1.9 GB.
The script compares the MD5 of each file with an MD5 from the frame.
If the connection stops, run the step again.
The script skips each file that is already verified.

```sh {"name":"backup"}
mise exec -- bb scripts/backup.clj copy
```

## 2. Verify the files on the Mac

This step fails if a required file is missing, not verified, or changed.

```sh {"name":"backup-verify"}
mise exec -- bb scripts/backup.clj verify
```

## Contents

| File | Contents |
| --- | --- |
| `gpt-start.img`, `gpt-end.img` | Partition tables |
| `boot0.img`, `boot1.img` | eMMC boot areas |
| `<partition>.img` | One image for each named partition, except `userdata` |
| `system-files.tar` | All files in `/system` |

The frame uses some partitions during the copy, so two reads can differ.
The script marks these images as `hash-differs`.
`system-files.tar` gives a stable copy of the system files.

The backup does not include `userdata`, which holds photos and app data.
