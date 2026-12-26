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
| ARM AOT rewrite (RCpc2) | `fwprep` `-norcpc2` / `Options.NoRcpc2`: zero-offset `LDAPUR`/`STLUR` → `LDAR`/`STLR` when the host lacks `HWCAP_ILRCPC` | `go test` `TestPlainRcpc2`, `TestRewriteCodeNoRcpc2`, `TestHostOptions`; `plainformtest` `kRcpc2` |
| ARM FP helpers | Portable `kernel/isa_fp.h` for FJCVTZS / FRINTTS (FZ denormals, AH/FIZ refuse); used by `isa_compat` | `tests/host/isafptestest.cpp` on this x86_64 VM |
| ISA census masks | Count XPACI/XPACD, SWP (distinct from LDADD), FRINTTS, SB | `python3 -m unittest tests.host.test_isa_census` |

## ARM instruction compatibility (honest scope)

This is **same-arch arm64** compatibility for firmware built for newer Armv8.x features on older Android CPUs. It is **not** Rosetta-style x86_64↔arm64 translation. A guest still needs a 64-bit ARM host.

### Ahead-of-time (`tools/fwprep` + `kernel/plain_forms.h`)

Rewritten in the shared cache (and, at first trap, in tracked guest pages) when the host lacks the feature:

| Feature | Instructions | Plain form |
| --- | --- | --- |
| PAuth (no address keys) | PAC*/AUT*, XPACI/XPACD, RETAA/RETAB, B{L}RA{A,B}{Z}, LDRAA/LDRAB (offset fits) | NOP / RET / BR/BLR / LDR |
| RCpc (`-ldar`) | LDAPR{B,H} | LDAR{B,H} |
| RCpc2 (`-norcpc2`) | zero-offset LDAPUR/STLUR (not sign-extend) | LDAR / STLR |
| CNTPCT trap | `MRS …, CNTPCT_EL0` | `CNTVCT_EL0` |
| Soft PACGA | PACGA sites → UDF stubs (see [pacga.md](pacga.md)) | stub + key |

### Real-time (`kernel/isa_compat.cpp` SIGILL)

Emulated in the signal handler when hardware lacks the feature (and AOT did not cover the site):

| Feature | Instructions | Notes |
| --- | --- | --- |
| PAuth | same family as AOT, plus LDRAA offsets no LDR takes | strip PAC / branch / load |
| RCpc | LDAPR{B,H} | acquire load; SP 16-byte aligned |
| RCpc2 | LDAPUR*/STLUR* (any imm9, including sign-extend) | acquire/release via helpers |
| JSCVT | FJCVTZS | `isa_fp::jscvt` |
| FRINTTS | FRINT{32,64}{Z,X} | `isa_fp::frintts`; FZ → IDC |
| PACGA | PACGA | SipHash software / stubs |
| SB / DIT / SHA* | where enabled | partial; see `isa_compat` |

### Still requires arm64 hardware (not translated)

- **LSE / LSE2 atomics** (LDADD, SWP, CAS, CASP, …): required; census only. No AOT or SIGILL path.
- **Full crypto / DotProd / FP16** beyond what the CPU already has.
- **Any non-arm64 host ISA** (x86_64 Android, etc.).

## Still open / incomplete (follow-up)

- **Full guest boot & ABI:** `scripts/test-guest.sh`, `scripts/test-abi.sh`, and `IDROID_TARGET=local` host tests need arm64 Linux (or Android device) + NDK 29 + prepared firmware. Not run in this environment.
- **APK / ikernel builds:** `scripts/build.sh` and `scripts/build-apk.sh` need Android SDK platform 37, build-tools, and NDK. Not installed here.
- **GPU stack:** `scripts/gpu-sources.sh` / `scripts/build-gpu.sh` need Rust nightly, device-specific Vulkan drivers, and often a phone. Hardware-dependent.
- **Guest plugins (camera, audio, AirPlay, installer, …):** built with the iOS SDK on macOS (`scripts/build-*.sh`). Not available here.
- **Firmware preparation:** full IPSW prep needs Apple’s firmware download and tens of GB of storage.
- **Known product gaps** (unchanged from upstream `KNOWN-ISSUES.md`): no real cellular modem; some networking / Photos / large Unity game paths; Android navigation gestures vs iOS edge swipes; GPU vendor floors; macOS Bluetooth bridge; etc.
- **Site copy:** nav / about / README are rebranded; many deeper `site/docs/**` pages still say “iDroid” in body prose and may still link upstream releases — intentional until a dedicated site host is chosen (`scripts/build-site.py` still documents `idroid.run` as the upstream site base).
- **LSE emulation:** still out of scope; devices without FEAT_LSE remain unsupported for LSE-using firmware paths.

## License

GNU GPL version 3 or later. Preserve copyright and license notices. Do not ship
Apple firmware binaries. See [CONTRIBUTING.md](../CONTRIBUTING.md) and
[TRADEMARKS.md](../TRADEMARKS.md).
