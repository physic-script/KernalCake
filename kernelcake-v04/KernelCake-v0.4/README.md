# KernelCake 0.4 — research prototype

KernelCake 0.4 is an experimental Android app shell for Meta Quest. It includes same-headset Wireless ADB pairing, firmware checks, a terminal over ADB, and a firmware-gated integration build for FuguQuest.

## Exact bundled target

- Device: Meta Quest 3 (not Quest 3S)
- Build: `52433670036000520`
- Kernel: `5.10.246-gd7102a837402`
- Upstream engine: [Henry1887/FuguQuest](https://github.com/Henry1887/fuguquest), pinned commit `48821c972712025c8986f1c6f45310ff3f7053bf`
- Upstream licence: MIT; its licence is copied by the build workflow.

The FuguQuest README describes this build as vulnerable to DirtyFrag (CVE-2026-43284), and says the primitive was fixed at security patch level 2026-06-04. This is a historical research target. Do not downgrade a headset or block security updates to obtain it. The app refuses to launch the engine unless both the incremental build and kernel string match exactly.

## What this prototype does

- Pair with the headset's own Wireless debugging service using a six-digit pairing code.
- Connect to the local ADB daemon over loopback.
- Run a firmware and kernel preflight.
- Transfer the pinned FuguQuest binary and its exact Quest 3 target files into `/data/local/tmp/kernelcake`.
- Invoke FuguQuest from an ADB shell (`--local --adb-root`) only after exact target matching.
- Verify the result by checking a newly opened ADB shell for `uid=0`.
- Provide an ADB terminal and a reboot recovery action.

## Important limitations

- This is not a universal Quest root tool. The bundled target is one old Quest 3 build only.
- Temporary `--adb-root` root applies to new ADB shell sessions, not to the KernelCake APK process.
- The FuguQuest `--adb-root` mode leaves SELinux permissive until reboot. Reboot is the recovery path for this temporary mode.
- This build does not install Magisk, `su`, a persistent root service, or a Superuser permission manager.
- It does not modify boot, recovery, vbmeta, system or vendor partitions directly. The upstream exploit does manipulate kernel memory and can crash the headset; no no-brick guarantee is possible.
- Wireless debugging is required. This first prototype is not a one-tap offline APK exploit.
- The source has not been built or tested on a physical headset in this development session. Treat the first APK as an experimental build.

## Build without a PC

1. Upload this source folder to a GitHub repository.
2. Open **Actions** → **Build KernelCake 0.4 APK** → **Run workflow**.
3. Download the `KernelCake-0.4-debug-apk` artifact.
4. Install the APK on a compatible Quest 3 research device.

## Pairing

1. On the Quest, open Settings → System → Developer.
2. Enable Wireless debugging.
3. Choose **Pair device with pairing code** and keep the dialog open.
4. Enter the six-digit code in KernelCake and tap Pair.
5. Tap Scan headset. The root button stays locked unless the exact target matches.

## Recovery

If the temporary root mode succeeds, use **Reboot / clear temporary root**. A normal reboot clears the RAM-only adbd credential patch and restores the normal boot-time SELinux state. If the headset crashes or reboots during an attempt, allow it to boot normally. This prototype does not have a persistent-root uninstaller because it does not install persistent root.
