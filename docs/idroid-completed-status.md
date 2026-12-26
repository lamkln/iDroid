# iDroid Completed — status (honest checklist)

This tree is **iDroid Completed**, a GPL-3.0-or-later fork of
[tiann/iDroid](https://github.com/tiann/iDroid). It does **not** claim that iOS,
iPadOS, or the other guests are “fully complete.” Upstream remains a large,
ongoing C++/Android project; this document records what this fork changed and
what still needs hardware, firmware, or Mac/Xcode tooling.

## Done in this fork (verified where noted)

| Area | What | Verified how |
| --- | --- | --- |
| Branding | App label **iDroid Completed**, package `dev.idroidcompleted.panel`, checkmark logo (not upstream’s apple mark), README / TRADEMARKS / site attribution to `tiann/iDroid` | `python3 scripts/check-translations.py`; `unittest` for `scripts.test_check_pr_hygiene`, `scripts.test_build_site`, `scripts.test_run_args` |
| Background GPU waste | Pause Home Screen clock icon ticks when no panel client is attached (`kern.idroid.panel_visible` / `.wait`, `gpu/bundle/clock_icon_ticks.m`, `tests/host/panelvistest.cpp`) | Conflict-resolved onto current `main`; host test registered in `scripts/test-host.sh`. **Not** executed on this x86_64 VM (ikernel / host tests need arm64 + NDK as in CI) |
| Haptics crash mitigation | Skip vendor RichTap on Xiaomi when `SDK_INT >= 37`; fall back to public Android effects (#2181 class) | Code review; existing `RichTapWorkerTest` still covers the worker fallback path |
| Shared Android folder | Skip 0-byte `read` frames so `FolderLink` does not treat them as EOF | `FolderStreamTest` on the host JVM |
| Wi-Fi / torch sockets | `shutdownInput`/`shutdownOutput` before `LocalSocket.close` so a blocked reader wakes | `tests/host/test_wifi_link.py` (WifiLink stop/reconnect). TorchLink uses the same close helper; no Camera2 replay on this VM |
| macOS Spotlight writer | Disable `com.apple.metadata.mdwrite` and bump the launchd prune stamp to `mac-17` so existing roots re-prune | `tools/fwprep` tests, including the macOS launchd upgrade fixture |
| POSIX AIO wait | Publish `location_wait` around `aio_suspend` / prior-op waits so a guest signal can wake the futex | `tests/host/aiotest.cpp` (needs arm64 host-test build; not run on this x86_64 VM) |

## Still open / incomplete (follow-up)

- **Full guest boot & ABI:** `scripts/test-guest.sh`, `scripts/test-abi.sh`, and `IDROID_TARGET=local` host tests need arm64 Linux (or Android device) + NDK 29 + prepared firmware. Not run in this environment.
- **APK / ikernel builds:** `scripts/build.sh` and `scripts/build-apk.sh` need Android SDK platform 37, build-tools, and NDK. Not installed here.
- **GPU stack:** `scripts/gpu-sources.sh` / `scripts/build-gpu.sh` need Rust nightly, device-specific Vulkan drivers, and often a phone. Hardware-dependent.
- **Guest plugins (camera, audio, AirPlay, installer, …):** built with the iOS SDK on macOS (`scripts/build-*.sh`). Not available here.
- **Firmware preparation:** full IPSW prep needs Apple’s firmware download and tens of GB of storage.
- **Known product gaps** (unchanged from upstream `KNOWN-ISSUES.md`): no real cellular modem; some networking / Photos / large Unity game paths; Android navigation gestures vs iOS edge swipes; GPU vendor floors; macOS Bluetooth bridge; etc.
- **Site copy:** nav / about / README are rebranded; many deeper `site/docs/**` pages still say “iDroid” in body prose and may still link upstream releases — intentional until a dedicated site host is chosen (`scripts/build-site.py` still documents `idroid.run` as the upstream site base).

## License

GNU GPL version 3 or later. Preserve copyright and license notices. Do not ship
Apple firmware binaries. See [CONTRIBUTING.md](../CONTRIBUTING.md) and
[TRADEMARKS.md](../TRADEMARKS.md).
