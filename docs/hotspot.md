---
cwd: ..
---

# Test the frame's own Wi-Fi network

The frame can make its own Wi-Fi network, without a router or a Raspberry Pi.
A phone can join it, and the network has no internet access.

## Result

The test on 29 December 2026 passed.

| Check | Result |
| --- | --- |
| Network start | The first state check, after 1 second, showed the network on |
| Address of the frame | `192.168.43.1` |
| Phone | Joined the network and got an address |
| Internet route on the frame | None |
| Network stop | Normal Wi-Fi stayed off after the test |

## Run the test again

1. [Connect the frame](check.md#connect-the-frame) with ADB Access on.
2. [Turn Wi-Fi off](wifi.md).
3. Build the test tool.

   ```sh {"name":"hotspot-build"}
   mise exec -- bb scripts/hotspot.clj build
   ```

4. Show the password for the network `PhotoFrameTest`.

   ```sh {"name":"hotspot-password"}
   mise exec -- bb scripts/hotspot.clj password
   ```

5. Start the network for 90 seconds, and join it with your phone.

   ```sh {"name":"hotspot-test"}
   mise exec -- bb scripts/hotspot.clj test
   ```

The tool needs `android-sdk@23.0` in mise, with build tools 36.0.0 and the `android-36` platform.
It uses hidden functions of Android 6.0.
