<!-- NABAGO: Dinagdagan ng buong Capacitor + Vite + React + Tailwind Android 8 (Oreo) offline APK build guide at Mga Limitasyon -->
# Marquez DJ Pro (Capacitor + Vite + React + Tailwind — Android 8 Oreo Offline Ready)

Libre, 100% offline, walang paywall, walang watermark, walang ads, at walang API key. Ang bawat audio/DSP feature ay nakahiwalay sa sariling pure-JS engine (`src/engines/*.js`) nang walang React dependency, at nakatarget sa **ES2017** para sa **Android 8 (Oreo, API 26)** WebView.

---

## Pag-build ng Capacitor Android 8 APK

### Mga Command (Step-by-Step)
```bash
npm install
npm run build
npx cap add android
npx cap sync android
npx cap open android
```
Sa Android Studio (pagkatapos ng `npx cap open android`):
1. Tiyakin na ang `minSdk` sa `android/app/build.gradle` ay `26` (Android 8 Oreo) o `24+`.
2. Buksan ang **Build → Build Bundle(s) / APK(s) → Build APK(s)** para i-generate ang debug/release APK.
3. Para sa production release, gamitin ang **Build → Generate Signed Bundle / APK** at i-install sa Android 8 device.

### Kinakailangang Permissions sa `AndroidManifest.xml`
Idagdag o tiyakin sa `android/app/src/main/AndroidManifest.xml`:
```xml
<!-- Audio file access (Android 8–12 at Android 13+) -->
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />
<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />

<!-- Opsyonal para sa Mic Input / Line Input capture -->
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />

<!-- Opsyonal para sa USB OTG MIDI Controllers (kung gagamitin sa supported WebView) -->
<uses-feature android:name="android.hardware.usb.host" android:required="false" />
```

---

## Mga Limitasyon (Tapat na Paliwanag para sa Android 8 Oreo)

1. **Stem Engine (Approximate Lang — Hindi AI / Hindi Isolated Vocal):**
   - **Bass (`LPF 150 Hz, Q 0.7`):** Approximate low-end isolation lang.
   - **Drums (`HPF 2 kHz -> BPF 4 kHz + 2ms/40ms transient`):** Nakatuon sa snare/hi-hat transients at hindi tunay na AI drum separation.
   - **Center Cut (`L - R` phase cancellation):** Karaoke-style approximate removal ng nakasentrong tunog. Inaalis din nito ang nakasentrong **vocal, kick, bass, at snare**, kaya maaaring bumaba ang volume ng track. **Hindi ito gagana kapag mono ang track** (magpapakita ng babala ang UI).
2. **Opsyonal na AI Stem Separation (Web Worker):**
   - Walang pre-bundled model file. Kailangang pumili ang user ng sariling ONNX/TFJS open-source model sa Settings.
   - **Desktop / high-RAM first:** Maaaring maging napakabagal o mag-error ang WebAssembly/RAM sa mga low-spec Android 8 phone (`<= 2 GB RAM`).
3. **Key Lock (Time/Pitch Independence):**
   - **Naka-disable sa Android 8** dahil kulang o hindi stable ang real-time formant/pitch-preserving Web Audio stretch sa lumang Android 8 WebView.
4. **Reverse Scratch Playback:**
   - Hindi sinusuportahan ng `AudioBufferSourceNode.playbackRate` sa lumang WebView ang negatibong playback rate (`< 0`). Kapag pabalik ang galaw ng daliri sa platter, naka-**pause** pansamantala ang audio at nagre-resume pagka-abante o pagka-release (150 ms smooth ramp).
5. **Web MIDI API:**
   - Kung hindi suportado ng WebView ang `navigator.requestMIDIAccess`, hindi ito nilo-load at magpapakita ng malinaw na mensahe ang MIDI tab.
6. **Latency / Scratch Lag at Low Performance Mode:**
   - Sa mga mabagal na Android 8 phone, maaaring tumaas ang audio latency sa scratch/FX. Piliin ang `Balanced` latency sa Settings at i-on ang **Low Performance Mode** upang i-off ang live soundwave visualizer at mapanatili ang stable na ~30 FPS loop.

---

# Legacy Native Kotlin Companion Reference (Panatilihing Gumagana ang `:app`)

**Marquez DJ Pro** also retains the native Android Gradle module (`:app`) with Kotlin and Jetpack Compose (`minSdk 21`, `targetSdk 36`). It connects to **VirtualDJ** on Windows or macOS over local Wi-Fi using VirtualDJ's official **Network Control Plugin** HTTP API and supports hardware mixing with **USB OTG** and **Bluetooth LE MIDI** DJ controllers.

---

## Supported Android Versions & Features per API Level

| Android Version | API Level | VirtualDJ Wi-Fi Control & Discovery | USB OTG DJ Controllers (`android.hardware.usb`) | Class-Compliant USB MIDI (`android.media.midi`) | Bluetooth LE MIDI | Phone WAV Recording |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Android 5.0 – 5.1** | 21 – 22 | Yes (NsdManager + LAN Probe) | **Yes (USB Host OTG)** | Fallback via USB Host OTG | Unavailable (notice shown) | Yes (`AudioRecord` WAV) |
| **Android 6.0 – 7.1** | 23 – 25 | Yes | Yes | **Yes** | **Yes** (`ACCESS_FINE_LOCATION` scan perm) | Yes |
| **Android 8.0 – 10** | 26 – 29 | Yes (`usesCleartextTraffic` for LAN HTTP) | Yes | Yes | Yes (`ACCESS_FINE_LOCATION` scan perm) | Yes |
| **Android 11** | 30 | Yes | Yes | Yes | Yes (`ACCESS_FINE_LOCATION` scan perm) | Yes |
| **Android 12 – 16** | 31 – 36 | Yes | Yes | Yes | Yes (`BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT`) | Yes |

> **APK Footprint:** Built exclusively with AndroidX, Compose, OkHttp, `SQLiteOpenHelper`, and `SharedPreferences`—zero Google Play Services, Firebase, or Room/KSP overhead.

---

## How to Connect to VirtualDJ

Marquez DJ Pro communicates with VirtualDJ via the official **Network Control Plugin** (VDJScript over HTTP/1.1 Keep-Alive, targeting **< 50 ms** round-trip latency on local Wi-Fi):

1. Open **VirtualDJ** on your computer (Windows or macOS; VirtualDJ Pro license is required for Network Control).
2. Navigate to **Config → Extensions → Effects → Other** and install **Network Control**.
3. Activate **Network Control** in the **Master → Auto-Start Effects** slot and click its configuration cog to view or set:
   - **Port:** Default is `80` (if port `80` is occupied on Windows/macOS, configure `8090` or `8088`).
   - **Password / Bearer Token (optional):** If set, enter the same password in Marquez DJ Pro's **Bearer Password** field.
4. Connect your Android phone/tablet and VirtualDJ computer to the **same Wi-Fi network** (disable router AP/client isolation).
5. In **Marquez DJ Pro**, tap **Connect VDJ** in the top bar:
   - Tap **Scan LAN** to auto-discover VirtualDJ via Bonjour/mDNS (`_vdjremote8._tcp` / `_http._tcp`) and fast LAN HTTP probing.
   - Or enter the computer's local IP (e.g., `192.168.1.42`) and port manually, then tap **Connect**.

---

## Controller Support & JSON Mapping System

### Hardware Paths
- **USB OTG Host (`android.hardware.usb`, API 21+):** Plug in a DJ controller via a USB-C / Micro-USB OTG adapter. Marquez DJ Pro reads 4-byte USB-MIDI packets directly and handles runtime USB permission prompts cleanly.
- **Android MIDI & Bluetooth LE MIDI (`android.media.midi`, API 23+):** Automatically detects class-compliant USB MIDI and Bluetooth LE MIDI controllers (`03B80E5A-EDE8-4B33-A751-6CE34EC4C700`). On API 21–22, Marquez DJ Pro disables BLE MIDI and shows a clear notice while keeping USB OTG active.

### Built-in & Custom JSON Mappings
Built-in profiles stored in SQLite (`vdj_mobile.db`):
- **Pioneer DDJ-400 / DDJ-FLX4** (an example file is also bundled at `app/src/main/assets/mappings/pioneer_ddj_400_example.json`)
- **Numark Mixtrack Pro FX**
- **Hercules DJControl Inpulse 300**
- **Generic Class-Compliant 2-Deck MIDI**

To customize or add a controller:
1. Open **MIDI** from the top bar.
2. Use **Import JSON** (via the built-in **Marquez File Browser**, auto-scanning bundled `assets/mappings` and local `.json` files) / **Export JSON** (via Android Storage Access Framework).
3. Or use **MIDI Learn Mode**: choose a **Deck Target** (`Deck A`, `Deck B`, `Master / Global`), choose a **VDJ Action**, tap **Learn**, and move any fader, knob, jog wheel, or pad on your hardware controller.

---

## Performance & Pro DJ Features

- **Serato × edjing Gaming-Phone Console (`sensorLandscape`, Zero Scroll):** Collision-free responsive chassis (`BoxWithConstraints`) with beveled neon deck rails, full-height dual channel volume faders flanking the 3-bar stereo LED VU bridge, crisp EQ/Filter/Gain knob racks, tactile haptic feedback, and automatic reverse-landscape support.
- **Real-Time On-Device Audio DSP Engine:** Powered by Android `Equalizer`, `BassBoost`, `Virtualizer`, `PresetReverb`, `LoudnessEnhancer`, and API 28+ `DynamicsProcessing` anti-clipping limiter so 3-Band EQ + Kills, LPF/HPF Filter, Stems 2.0, Crossover, and XY FX shape phone audio in real time.
- **Custom In-App File Browser & Auto-Finder (VDJ / Serato Style):** Replaces the system file manager with a built-in two-pane DJ browser (`FILES` in the top bar, or deck `+ MP4` / library `+ AUDIO` / `CRATE`). Automatically scans `MediaStore`, `Music`, `Downloads`, `VirtualDJ` (`database.xml`, `.vdjfolder`), `_Serato_` (`.crate`), `.m3u`/`.m3u8`, bundled/local MIDI `.json` mappings, and mounted folder trees—with zero broad storage permissions.
- **Dedicated Real-Time MP4 Video Mix Studio (`VIDEO`):** Isolated from the center mixer knobs in its own stage overlay, enabling hardware-accelerated dual-deck MP4 video playback with sound, real-time crossfading, and **Blend**, **Wipe L/R**, **Split**, and **Zoom** transitions.
- **Dedicated Stems 2.0 Studio & Stem Button Library (`STEMS`):** Isolated, collision-free overlay separating real-time `VOX`, `INST`, `BASS`, and `DRUM` faders/mutes (`DUAL`, `DECK A`, `DECK B`) from a curated **Stem Button Library** (`ACAPELLA`, `INSTRUMENTAL`, `DRUMS + BASS`, `DROP / NO DRUM`, `VOX ECHO OUT`, `BASS SWAP A⇄B`, `A VOX + B INST`, `RESET DECK`).
- **Enlarged Vinyl JogWheels with Auto Song Artwork / Music Logo:** Touch-sensitive vinyl platters featuring rotating embedded cover art (or a glowing vector music logo) inside the center hub, plus responsive `STEMS`, `PADS`, `TOOLS`, and `SCRATCH` launchers.
- **Empty User-Assignable Custom Sampler Studio (`SAMPLER`):** 8 low-latency SoundPool audio pads that start 100% empty (`EMPTY PAD`) with zero built-in SFX clutter and prominent **`+ ADD SFX`** buttons in the header and every pad slot.
- **Serato-Style Dual Parallel Stacked Waveforms & Beat Looping:** Full-width dual-band bass + transient scrolling Deck A and Deck B waveforms, live BPM delta (`PHASE LOCK`), Camelot key matching, and real-time `IN`/`OUT`/halve/double loops + micro Beat Roll.
- **Marquez Genius & Performance Engine (`GENIUS`):** First-of-its-kind mobile DJ autopilot suite featuring **Autonomous Phrase-Synced Stem Morph** (`Bass Swap Drop`, `Acapella Mashup`, `Echo Wash Drop`, `Vinyl Brake Drop`), **Harmonic Genius** Camelot + Energy Flow track recommender with one-tap automatic semitone key harmonization (`Key Lock` & `Key Shift`), a live **BPM-Locked Step-Gate Chopper** with programmable 8-step rhythm sequencer, authentic **Turntable Vinyl Motor Brake**, and a **Live Hardware Club Mic Booth** with automatic `-9 dB` talkover music ducking.
- **Beta Tester Feedback Studio (`FEEDBACK`):** Built-in 1–5 star rating, category tags, device diagnostics, local report history, clipboard copy, and direct email reporting (`jezlynmarquez@gmail.com`).
- **Animated Startup Intro with Audio FX & Automatic Session Auto-Save:** Launches with a Beta v1.0 club intro + synchronized offline SoundPool FX sweep, and automatically saves/restores your loaded decks, faders, stems, EQ, FX, video positions, and set timer whenever returning from the Home screen.

---

## Building & Getting the Beta APK (GitHub Repository & Releases)

1. **Direct APK in Repository Files:** A pre-built ready-to-install APK is saved right inside the repository at `release-apks/Marquez-DJ-Pro-v1.0-beta.apk` for immediate sideloading and device testing.
2. **Automated GitHub Releases APK:** Push this repository to GitHub (branch `main` or `master`, or trigger **Actions → Build & Release Marquez DJ Pro Beta APK → Run workflow**). GitHub Actions automatically runs tests, builds the latest `Marquez-DJ-Pro-v1.0-beta.apk`, and publishes it directly under the repository's **Releases** section (`Marquez DJ Pro v1.0.<run> (Beta)`).
3. **AI Studio Export / APK Menu:** You can also generate an APK or export directly from the AI Studio menu.

