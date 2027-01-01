# Pepperjack

A SPICE circuit simulator for Android.
Draw a schematic or paste a netlist, run it through a full
[ngspice](https://ngspice.sourceforge.io/) engine on the phone, and read the
waveforms, Bode plots and operating points. Built with Material 3 and designed
for foldables.

<p>
  <img src="docs/screenshots/home-phone.png" width="200" alt="Circuit list on a phone">
  <img src="docs/screenshots/editor-phone-ce.png" width="200" alt="Schematic editor on a phone">
  <img src="docs/screenshots/editor-phone-clip.png" width="200" alt="Schematic editor in dark theme">
</p>
<img src="docs/screenshots/editor-unfolded-mosfet.png" width="620" alt="Editor and results side by side on an unfolded foldable">
<p>
  <img src="docs/screenshots/live-view.png" width="200" alt="Live simulation: wires coloured by voltage, current dots, a glowing LED and meter readings">
  <img src="docs/screenshots/symbol-editor.png" width="200" alt="Symbol editor making an amplifier symbol for a vendor op-amp">
  <img src="docs/screenshots/symbols.png" width="200" alt="The built-in symbols">
</p>

## Features

**Simulation**
- ngspice 47 runs natively on the device (arm64-v8a and x86_64), including the
  XSPICE code models, KLU, CIDER and OSDI.
- Operating point, transient, AC, DC sweep and noise from the schematic;
  anything ngspice supports from a netlist (`.tf`, `.four`, `.meas`, `.control`
  scripts, …).
- Simulations run in the background with progress, and can be stopped.

**SPICE dialects** — chosen app-wide in Settings or per circuit:

| Dialect | ngspice mode | Use it for |
| --- | --- | --- |
| ngspice / SPICE3 / XSPICE | native | SPICE3f5 and XSPICE netlists |
| LTspice | `lta` | LTspice netlists and libraries |
| PSpice / OrCAD | `psa` | Vendor PSpice models (`VALUE`, `TABLE`, `IF`) |
| LTspice + PSpice (default) | `ltpsa` | Mixed decks; the most forgiving |
| HSPICE | `hsa` | Foundry model cards |
| Berkeley SPICE3 | `s3` | Strict SPICE3 behaviour |

Pepperjack also fills two LTspice gaps that ngspice has:
- `Rser=`, `Rpar=`, `Cpar=` and `Lser=` on inductors, capacitors and voltage
  sources are rewritten into explicit parts.
- `.step` (`list`, linear, `oct`, `dec`; parameters and sources) runs one
  simulation per value and overlays the traces.

**Live simulation**
- Tap the bolt to simulate as you edit: every change re-runs ngspice.
- Wires are coloured by voltage (green positive, red negative) or by current,
  and dots flow along them at a speed set by the current. The currents come
  from measuring every pin, so they obey Kirchhoff's current law at every
  junction.
- LEDs glow with their current, and ammeters and voltmeters show their
  reading on their face. Select a meter to switch it, like a multimeter,
  between the reading now and its DC, AC (rms, DC removed), RMS or
  peak-to-peak value over the run. Tap a wire to read its node voltage and
  current.
- Interactive parts: tap a toggle or changeover switch to flip it, and drag
  the slider of a selected potentiometer. Relays move their contacts as their
  coils pull in and drop out during the run.
- Electronic load, like a bench DC load: constant current, resistance,
  voltage or power, with an input switch, an optional Von (it draws only
  above that voltage), a time to switch its input on partway through a run
  (once a supply is up), and a sweep that takes the setting from nothing up
  to its value at mid-run and back. Below 0.5 V it can't hold a current or
  power setting and draws as a resistor, as a real load does. Its Controls
  row has the mode, a knob over the setting, the input switch, and its
  display of volts and amps.
- LCD meters: an LCD voltmeter or ammeter shows its reading in big
  four-digit figures on the sheet, readable even zoomed out, where other text
  is hidden.
- The live panel: the playback bar with the Controls and Scope tabs under it.
  On a phone it is docked below the sheet, which fits itself into the room
  above; drag the panel's bar to give it more or less of the screen, right
  down to just the bar. With two panes (an unfolded foldable, a tablet,
  landscape) it takes the second pane, and the sheet has the first whole.
- Controls: on a sheet with knobs or switches, the live panel opens on a
  front panel of every potentiometer, switch and electronic load, under the
  sheet's LCD meters (or, if it has none, every meter's reading) and its LEDs
  as indicator lamps, so a big circuit can be worked without hunting for its
  parts. Scope is the other tab.
- Value knobs: select a resistor, capacitor, inductor or DC source and a
  slider sweeps its value (a decade either way for R, C and L, logarithmic;
  zero to twice the level for a source). One turn is one undo step.
- Oscilloscope: every probe is a scope channel. Voltages share the left
  scale and currents the right, so channels compare directly. A transient
  sweeps across in step with the playback, with a cursor at the time being
  shown; a DC circuit rolls along over the last ten seconds, so flipping a
  switch or turning a knob shows as a step.
  - Measure: pick any of mean (DC), RMS, AC RMS, peak to peak, minimum,
    maximum, frequency, period, rise and fall time and overshoot, and the scope tabulates them for every
    channel. Mean and RMS are weighted by time, as on a bench scope.
  - Cursors: two time cursors, A and B, to drag or tap into place. The table
    shows each channel at A and at B and the difference, with Δt and 1/Δt,
    and the measurements then cover only the time between the cursors.
- Probe tags at three levels of detail, set by the Tags button on the sheet:
  compact (one line each: the name and the reading now), full (every reading
  the probe was set to show) or hidden. A selected probe always shows all of
  its readings. A current line is left out where the current never reaches a
  nanoamp (a probe on a net into a source or a gate), and tags are placed
  clear of the parts where there is room.
- Measurement probes: place one on a wire (from the parts
  tray, with the probe tool, or with Plot on a tapped wire) and it shows the
  voltage there and the current along the wire, now and as peak to peak,
  RMS, DC and frequency over the run (pick which in its properties). The
  current is positive to the right or downward, as its arrow shows. Each
  probe is also a scope channel, and after a normal run its tag shows the
  voltage measurements from the results.
- Readings keep their place: numbers use fixed-width digits in fixed-width
  slots, so the controls don't shift as the playback time ticks.
- Transients play back in slow motion, with pause, restart and 0.1×–4× speed;
  the plots update too.

**Schematic editor**
- 53 symbols:
  - Passives: R, L, C, potentiometer, transformer, crystal.
  - Sources: voltage and current sources (DC, AC, sine, pulse, any SPICE
    source).
  - Switches and meters: toggle and changeover switches, relay, ammeter,
    voltmeter, LCD ammeter and voltmeter, measurement probe, electronic load.
  - Semiconductors: diode, Schottky, zener, LED, NPN, PNP, N/P JFETs, N/P
    MOSFETs, SCR, unijunction transistor.
  - ICs: ideal op-amp, op-amp, comparator, fixed and adjustable regulators,
    555 timer, optocoupler.
  - Digital logic: AND, NAND, OR, NOR, XOR, inverter, Schmitt inverter, D
    flip-flop.
  - Controlled and behavioral sources, voltage-controlled switch, ground and
    net labels, and text boxes for notes on the sheet.
- About 120 built-in models, each with a short datasheet summary in the model
  picker:
  - Diodes, Schottkys, zeners and LEDs.
  - 2N3904/2N2222/BC547/TIP31/2N3055-class transistors and TIP120 Darlingtons.
  - JFETs (including the 2N4393 chopper), and small-signal to power MOSFETs.
  - LM358, TL072, NE5532, OPA2134, MCP6002, LM301A and LM308 op-amps.
  - LM393/LM311 comparators.
  - 78xx/79xx, LM317/LM337 and LDO regulators, and the TL431 reference.
  - NE555/TLC555, PC817/4N35, and crystals.
  - SCRs (2N681, 2N6504, C106D, 2N5064), 2N2646/2N2647 unijunctions, and 5–24 V
    relays.

  Discretes use datasheet-typical parameters. ICs are behavioural
  macro-models of the datasheet headline figures: gain-bandwidth, slew rate,
  output swing, dropout, current limit and propagation delay. Every model is
  checked in ngspice on each commit.
- 60 examples in ten categories, searchable, with the ones made for live mode
  marked: basics (divider, Kirchhoff, Wheatstone bridge, RC and RL steps),
  filters (RC, RLC, Sallen-Key, twin-T notch, tolerances), diodes (half-wave and bridge
  rectifiers, zener regulator, clipper, clamp, doubler, a diode's I–V curve
  in XY), transistors (common-emitter, emitter follower, current mirror,
  differential pair, push-pull, relay driver with flyback diode, an SCR latch
  with reset), op-amps (inverting, summing, integrator, instrumentation
  amplifier, Schmitt trigger, precision rectifier), oscillators (555 astable
  and one-shot, two-transistor astable, relaxation, Wien bridge, UJT
  relaxation, Lissajous figures in XY), power (7805, LM317, boost converter,
  a triple bench supply, a 1970s-style 15 V system supply, an LM317 on an
  electronic load), logic (half adder, SR latch, ripple counter), a 4–20 mA
  current loop, a relay start/stop circuit with a seal-in contact, a
  four-channel summer with bias (its K and D biases at TP11 and TP12), an
  isolated RTD converter, and SPICE netlists in each dialect.
- A triple bench supply from one 24 V input: +0–20 V and −0–20 V at 0.7 A and
  0–5 V at 1 A, each isolated by its own DC-DC module, with a knob each for
  voltage, current limit and over-voltage trip (a latching LM393 that fires a
  MOSFET crowbar). Built from TL431, LM358, LM393, TIP120 and other common
  parts. Each channel has an LCD voltmeter and ammeter, and text boxes say
  what is what; in live mode, set it from Controls: VSETn, ISETn and OVPSETn
  for each channel's volts, current limit and OVP level, and RESETn.
- A 1970s-style 15 V, 0–12 A system power supply: a bridge
  into 28,000 µF, four 2N3771s, a discrete error amplifier on a 1N825 reference, foldback current limit, a
  2N2646 UJT that fires a 2N681 SCR crowbar at 17.5 V, and a relay that drops
  out below 12.5 V. Only the crowbar takes the output down:
  the relay's contacts only signal the system, and the current limit folds back
  to 3 A into a short. Its test points A–J read the voltage table on the sheet
  at no load and at 6 A. Switch in LOAD1 and LOAD2 (6 A each) or SHORT in live mode:
  they connect 30 ms into each run, once the output is up and K1 has pulled in,
  so an overload shows K1 dropping out (the green lamp goes out, the red one
  lights, and K1's contact moves). Its electronic load EL1, switched on in
  Controls, sweeps 0–16 A and back in constant current: past the knee the
  output locks at about 0 V and 3 A until the load asks for less than that,
  as a foldback supply does on a bench load;
  the trimmers are R22 (output), R15 (current limit), R29 (high limit) and R36
  (low limit).
- The largest is an isolated RTD-to-0–10 V converter, with a 3-wire
  Pt100 bridge, a JFET chopper amplifier and a transformer-isolated output.
  Q11 demodulates T3's 4–6 winding onto C29, and the span divider
  (R76, R78 on the coarse-span jumper, R77, R101) feeds it back. Its clock
  and transformer are simplified, as its directives say. As set up it
  reads −0.002 V at 0 °C, 5.06 V at 50 °C and 9.98 V at 100 °C (R80 sets
  zero, R77 span); change `tdeg` to set the temperature.
- Parts tray: tap + for the parts, a category at a time, and drag one up out
  of the tray onto the sheet (or tap it, then tap where it goes). Search
  opens the full picker.
- Tap a part for a toolbar beside it: edit, rotate, mirror, duplicate, probe
  its current, delete.
- Select several: with the box tool, drag a box around parts and wires (or tap
  them one by one), then drag any of them to move them all, with the wires
  that join them to the rest stretching along. The bar above offers rotate,
  duplicate and delete for the whole selection.
- Tap a wire, then Plot: a probe goes on the wire and its waveform shows in
  the results (simulating first if needed), or on the scope while live.
- Drag or tap-tap wiring, rubber-band moves, undo/redo, junction dots and
  open-pin markers.
- Probe tool: tap a wire to put a measurement probe there, or a part to probe
  its current; tap a probe to remove it. Probes take their trace's color, as
  in LTspice, and can be moved and deleted like any part.
- SPICE directives on the sheet (`.param`, `.model`, `.include`, `.meas`, …) and
  the generated netlist always one tab away.

**Netlists and models**
- Syntax-highlighted netlist editor; import `.cir`, `.net`, `.sp` and LTspice
  netlist exports (View → SPICE Netlist), or open them from a file manager.
- LTspice schematics (`.asc`) open as schematics you can edit and simulate.
  The standard symbols map onto Pepperjack's, using the pin positions from
  LTspice's reference: R, C, L, sources, diodes, BJTs,
  MOSFETs, JFETs, controlled and behavioural sources, switches, and op-amps
  (vendor op-amps from LTspice's Opamps folder, and UniversalOpAmp, which
  runs on Pepperjack's generic op-amp). Wires, net labels, grounds and
  directives come across. Other symbols are listed in a note on the sheet.
- Model library: add vendor `.lib`, `.mod`, `.sub` files (or open them from a
  file manager), then type a model's name as a part's model. The file is
  included automatically, and the model picker lists the library models that
  fit each symbol. A library model replaces a built-in one of the same name,
  and a `.model` on the sheet replaces both. Files are tidied as they are added so ngspice can include
  them: DOS end-of-file bytes are dropped, and stray text, test circuits and
  analyses outside subcircuits become comments, so no text is lost.
- Online models: search about 66,000 manufacturer models by part number, maker
  or type, and add one with a tap. They come from the community
  [KiCad-Spice-Library](https://github.com/kicad-spice-library/KiCad-Spice-Library),
  which collects files from many makers. The app ships only an index of names (330 kB); a file
  is downloaded from GitHub when you add it, with its maker's notice, and stays
  under its maker's terms. From a part's model picker, "Find more models
  online" lists only the models that fit that symbol. Every model was
  load-checked in ngspice when the index was built: 84% load as they are, and
  the browser marks the rest (mostly LTspice-only syntax, or references to
  models in other files).
- Symbol editor: make a symbol for any library subcircuit, the way LTspice
  generates block symbols. It starts from an automatic arrangement (supplies
  on top and bottom, inputs left, outputs right). You can then choose a block
  or amplifier body and move each pin to any side and position. Your symbols
  appear in the part picker.
- Share a circuit as a picture, or as an LTspice schematic (`.asc`). Parts LTspice has no symbol for
  become SPICE lines on the sheet. Models made of ngspice's own devices (logic gates, the 555) do not run there.
- Export any netlist, and any plot as CSV.

**Results**
- Waveforms with pinch zoom on each axis, pan, and two cursors with Δ and 1/Δ.
- XY plots: set the x axis of a transient or DC sweep to any trace, and the
  chosen traces plot against it, such as a supply's output voltage against
  its load current, or a Lissajous figure.
- Measure on a transient: the same measurements as the scope (mean, RMS, AC
  RMS, peak to peak, min, max, frequency, period, rise and fall time,
  overshoot) for every plotted trace, over the run or between cursors A and B.
- Measure on an AC sweep: highest gain, bandwidth and its corners, unity gain
  frequency, and the phase and gain margin of a loop gain. The measurements
  you pick are saved with the circuit.
- Spectrum: set the x axis of a transient to Frequency. A table gives each
  trace's total harmonic distortion and harmonics, over the run or between
  its cursors.
- Noise: the density at the output and referred to the input, the totals, and
  how much of it each part makes.
- Sweep a part: one run per value, set in the analysis sheet, with the traces
  overlaid.
- Tolerances: up to 100 runs with the resistors, capacitors, inductors and DC
  sources at random values within their tolerance (Monte Carlo), or at the ends
  of it (worst case). There is a tolerance for each kind of part, and a part can
  have one of its own. The circuit as drawn stays on top of the spread, and the
  cursors, the measurements and the operating point give the lowest and highest.
- Temperature: set the °C a circuit runs at, sweep it along the axis of a DC
  sweep, or run any analysis at several temperatures. `.temp` and `.step temp`
  work as directives too.
- Power: switch on "Power of every part" in the analysis sheet, and the Power tab shows
  what the sources give and where it goes. Each part's power is a trace too, `P(R1)`.
- Ratings: give a part its watts (a capacitor its volts, an inductor its amperes), and a
  run warns when it takes more. The part is drawn in red on the sheet.
- Compare runs: keep a run with the pin above the plot, change the circuit, and the next
  one is laid over it. Traces are matched by name, so name the nets you compare.
- Bode plots (magnitude and phase) for AC, an operating-point table, and the
  full ngspice log.

**Material You and foldables**
- Material 3 Expressive with colors from the wallpaper on Android 12+, light,
  dark and pure black themes, and a themed launcher icon.
- Settings are a searchable list with live previews: Pepperjack's own amber,
  ten other accents or any hue instead of the wallpaper's; palettes, contrast
  and corners; springs that bounce or glide, their speed, and Reduce motion.
  Wires, plots and live readings keep their colors in every accent.
- On a foldable half open, the circuits and the settings keep clear of the
  hinge.
- Navigation bar on phones, navigation rail on larger windows.
- Unfolded foldables and tablets show the editor and results side by side,
  split exactly at the hinge when it separates the screen. In tabletop posture
  the plots sit above the fold and the editor below it, where it is easy to
  touch. While live, the second pane is the live panel's, with Results a tab
  away.
- On a narrow phone the tool palette's buttons narrow so that all of it is in
  view, and a long circuit name wraps to a second line rather than being cut
  short. Mouse-wheel zoom works on DeX, Chromebooks and tablets with a
  trackpad.

## Install

Download `pepperjack-(version).apk` from the [latest release](../../releases/latest).

Every push also makes test builds in GitHub Actions: open the latest run under
**Actions → Android**, then download the `pepperjack-apks` artifact.

Requires Android 8.0 (API 26) or newer.

## Build it yourself

You need JDK 17 or newer, the Android SDK, and NDK r28 or newer (CI uses
29.0.14206865).

```sh
# 1. Cross-compile ngspice into app/src/main/jniLibs (a few minutes; needs cc and make)
ANDROID_NDK_HOME=$ANDROID_HOME/ndk/29.0.14206865 scripts/build-ngspice-android.sh

# 2. Build, test and install
./gradlew testDebugUnitTest assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Skipping step 1 still gives a working app; it just reports that the
simulation engine is not bundled.

`scripts/check-netlists.sh` runs exported netlists through desktop ngspice; CI
uses it to make sure every bundled example simulates:

```sh
PEPPERJACK_EXPORT_DIR=/tmp/netlists ./gradlew testDebugUnitTest --tests '*ExampleNetlistExport*'
scripts/check-netlists.sh /tmp/netlists
```

### Releasing

Raise `versionCode` and `versionName` in `app/build.gradle.kts` and write what is new to
`fastlane/metadata/android/en-US/changelogs/(versionCode).txt`. Once that is merged into `main`, the workflow Release
tests, builds, signs and publishes it. Changes that leave the version alone release nothing. The secret `RELEASE_KEY`
holds the signing key in Base64. Without it, or with another key than the latest release has, nothing is published.


### Signed test builds

Releases do not use these secrets, only `RELEASE_KEY`. Without signing secrets the release APK is signed with the debug key, so it
installs but cannot update a Play Store build. To sign with your own key, add
these repository secrets:

| Secret | Value |
| --- | --- |
| `PEPPERJACK_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `PEPPERJACK_KEYSTORE_PASSWORD` | keystore password |
| `PEPPERJACK_KEY_ALIAS` | key alias |
| `PEPPERJACK_KEY_PASSWORD` | key password |

## How it fits together

| Path | What it does |
| --- | --- |
| `app/src/main/java/.../model` | Circuit data, part symbols and pins |
| `app/src/main/java/.../spice` | Netlister, built-in models, LTspice translation and `.step` |
| `app/src/main/java/.../sim` | ngspice engine wrapper, result types, and the live view's wire-current solver |
| `app/src/main/cpp` | JNI bridge that `dlopen`s `libngspice.so` |
| `app/src/main/java/.../ui` | Compose screens, schematic canvas, charts, adaptive layout |
| `scripts/build-ngspice-android.sh` | Cross-compiles ngspice and its code models with the NDK |
| `scripts/build-model-index.py` | Rebuilds the online model index from a clone of KiCad-Spice-Library |

## Not supported yet

- LTspice symbols other than those above when opening `.asc` files: vendor ICs
  with their own pinouts and hierarchical sheets are left out and listed.
- Nested `.step` sweeps (only the first `.step` is swept).
- LTspice-only devices with no ngspice equivalent, and `.wave`.
- The XSPICE `table2D`/`table3D` models (their source is GPLv2, so they are
  not bundled).

## License

Pepperjack is MIT licensed (see [LICENSE](LICENSE)).

The online model index lists the names of the models in
[KiCad-Spice-Library](https://github.com/kicad-spice-library/KiCad-Spice-Library);
no model files are bundled. Each file is downloaded from that repository only
when you add it, and stays under its maker's terms.

The bundled simulator is [ngspice 47](https://sourceforge.net/projects/ngspice/files/ng-spice-rework/47/),
© the ngspice team, under the Modified BSD license, except: KLU and numparam
(LGPLv2), OSDI (MPL 2.0), and XSPICE (public domain). The exact source used is
the `ngspice-47.tar.gz` release, downloaded and verified by
`scripts/build-ngspice-android.sh`.
