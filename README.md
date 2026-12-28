<a href="https://github.com/Danil0v3s/CleanMeter"><img width="100%" src="https://github.com/user-attachments/assets/dd41db59-e6d0-4eb8-aff0-c79590401de3" alt="CleanMeter — original project header banner" /></a>
<br />
<br />

# HTG Monitor

> [!NOTE]
> **Fork notice:** **HTG Monitor** is a fork of [CleanMeter](https://github.com/Danil0v3s/CleanMeter) by **Danilo Lemes ([Danil0v3s](https://github.com/Danil0v3s))**, based on upstream commit `a8d031a`.
> All credit for the original application goes to Danilo Lemes and the upstream contributors (design by [Mars](https://www.instagram.com/mars.designs)) — see [NOTICE](NOTICE) for full attribution.
> HTG Monitor is maintained by **HTG Huzaifa** ([github.com/htghuzaifa](https://github.com/htghuzaifa)) / **HTG Interactive**.
> The original project is licensed GPL-3.0 (verbatim text preserved in [THIRD_PARTY_LICENSES/GPL-3.0-CleanMeter-original.txt](THIRD_PARTY_LICENSES/GPL-3.0-CleanMeter-original.txt)); this fork is distributed as a combined work under **AGPL-3.0** (see [LICENSE](LICENSE)), per GPL-3.0 §13.

<p align="left">
  <a href="https://github.com/htghuzaifa/HTG-Monitor/actions"><img alt="GitHub Workflow Status" src="https://img.shields.io/badge/build-GitHub%20Actions-2088ff?logo=github"></a>
  &nbsp;
  <a href="https://github.com/htghuzaifa/HTG-Monitor/releases/latest"><img alt="GitHub Release" src="https://img.shields.io/badge/release-latest-blue?logo=github"></a>
  &nbsp;
  <a href="LICENSE"><img alt="License: AGPL-3.0 (fork) — original code GPL-3.0" src="https://img.shields.io/badge/license-AGPL--3.0%20(fork)%20%2F%20GPL--3.0%20(original)-blue"></a>
</p>
<hr/>

> [!IMPORTANT]
> **Want to support the original author?** HTG Monitor exists because of [CleanMeter](https://github.com/Danil0v3s/CleanMeter) — please consider supporting Danilo Lemes:
> [ko-fi](https://ko-fi.com/danil0v3s) · [PayPal](https://www.paypal.com/donate/?hosted_button_id=W2GU6AHGQUND8) · [Follow the original designer Mars](https://www.instagram.com/mars.designs)

HTG Monitor (based on CleanMeter) is a gamer oriented clean statistics tracker, no fuss no muss, dead simple setup and good looking visuals.

### Benefits over traditional performance trackers
- This looks good
- No fluorescent numbers with Arial 12
- Doesn't mess with your power profile or fan setup

### Setup
- None, really. HTG Monitor detects your CPU, graphics card(s), memory and network adapter on its own and the overlay works the moment you start it.
- If your PC has more than one graphics card (for example a card plus the graphics built into the CPU), pick which one to show - or show both - under **Stats → GPU**.
- Every stat can be switched off in **Stats** if you don't want it on the overlay.

### Game safety
- HTG Monitor never injects anything into a game: no DLLs, no hooks, no game memory access — so it carries no anti-cheat ban risk.
- **Safe mode is the default:** the overlay is an ordinary always-on-top window and HTG Monitor never touches another program's window. It shows over windowed and borderless games, which every modern game offers.
- Frame rates come from Intel PresentMon 2.6.1, which only reads the Windows event trace. Kernel anti-cheat protected titles may hide their frame rate from every monitoring tool — nothing is bypassed; the counter stays at 0.
- Sensors are read with LibreHardwareMonitorLib. A few anti-cheats (Riot Vanguard, FACEIT) block the kernel driver it needs while they run; temperatures are then simply empty. That is a block, not a ban.
- If one specific game hides the overlay, **Settings → "Borderless mode for games that hide the overlay"** turns the old behaviour back on. It changes that game's window style, so leave it off otherwise.

### Quitting
- The power button in the title bar, **Settings → Quit HTG Monitor** and the tray menu's **Quit HTG Monitor** all do the same thing: they stop the monitor and the frame counter (including leftovers from an earlier run) and close the app completely.
- The window's close button only hides it in the tray.

### Updates
- **Settings → Check for updates** (or the update notice) downloads the newest GitHub release, verifies its checksum and installs it with one click, restarting HTG Monitor into the new version. Any older version can update this way.

### Current Limitations
- Games running in true exclusive fullscreen cannot be covered by any overlay. Use borderless or windowed mode.
- Given our mission is to look _good_ and _clean_ at the same time, we might hold on to release new features because we need time to think how to accommodate our UI. We can't just enable every possible sensor, sorry.

### Fullscreen & game support
- The overlay never injects anything into games — no DLLs, no hooks, no memory access — so it carries no anti-cheat ban risk.
- FPS tracking uses Intel PresentMon 2.6.1, which supports DirectX 9–12, OpenGL and Vulkan, frame generation (XeSS FG / AMD AFMF) and current Windows 11 present paths.

### Credits
- **Original application: CleanMeter** by Danilo Lemes ([Danil0v3s](https://github.com/Danil0v3s)) and upstream contributors — design by [Mars](https://www.instagram.com/mars.designs)
- **HTG Monitor fork**: created and maintained by **HTG Huzaifa** — **HTG Interactive**

### License & Attribution
- HTG Monitor (this fork) is distributed under **AGPL-3.0** ([LICENSE](LICENSE)).
- The original CleanMeter code by Danilo Lemes (Danil0v3s) and upstream contributors remains GPL-3.0 — verbatim text preserved in [THIRD_PARTY_LICENSES/GPL-3.0-CleanMeter-original.txt](THIRD_PARTY_LICENSES/GPL-3.0-CleanMeter-original.txt); attribution details in [NOTICE](NOTICE).
- Bundled third-party components (LibreHardwareMonitorLib, PresentMon, JNativeHook and others) keep their own licenses — see [NOTICE](NOTICE) and [THIRD_PARTY_LICENSES/](THIRD_PARTY_LICENSES/).
