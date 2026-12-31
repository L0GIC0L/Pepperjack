# Roadmap

What is planned for Pepperjack, in the order it is likely to come. Each step is a small release. The order changes when
something turns out to be slow, ugly or wrong on a real phone.

## Done

- **0.3.0** Spectrum and distortion of a waveform. Noise analysis, with the share of each part.

## Next

- **Tolerances:** give parts a tolerance and run a circuit many times (Monte Carlo) or at its extremes (worst case), and
  see the spread of the results.
- **Sweep a value:** a form for running a circuit once per value of a part, in place of a typed `.step` line.
- **Share a circuit:** the schematic as a picture, and as an LTspice `.asc` file.

## Later

- Measurements that are kept with a circuit, such as rise time, overshoot, bandwidth, and gain and phase margin.
- Keep a run and lay the next one over it.
- Subcircuits drawn as a sheet of their own.
- Temperature as an axis, and as a setting of a circuit.
- Power and efficiency of each part, and a warning for a part beyond its rating.

## Maybe

- Loop gain of a feedback circuit without breaking the loop by hand.
- Mixed circuits with a small microcontroller.
