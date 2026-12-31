# Roadmap

What is planned for Pepperjack, in the order it is likely to come. Each step is a small release. The order changes when
something turns out to be slow, ugly or wrong on a real phone.

## Done

- **0.6.0** Compare runs: keep a run and lay the next one over it.
- **0.5.0** Share a circuit as a picture, or as an LTspice `.asc` file.
- **0.4.0** Tolerances: run a circuit many times at random (Monte Carlo) or with its parts at their limits (worst case),
  and see the spread. A form for running a circuit once per value of a part.
- **0.3.0** Spectrum and distortion of a waveform. Noise analysis, with the share of each part.

## Next

- Measurements that are kept with a circuit, such as rise time, overshoot, bandwidth, and gain and phase margin.

## Later

- A tolerance of its own for a single part. For now there is one for each kind of part.
- Subcircuits drawn as a sheet of their own.
- Temperature as an axis, and as a setting of a circuit.
- Power and efficiency of each part, and a warning for a part beyond its rating.

## Maybe

- Loop gain of a feedback circuit without breaking the loop by hand.
- Mixed circuits with a small microcontroller.
