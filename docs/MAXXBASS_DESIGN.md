# Virtual Bass / MaxxBass-style DSP

## Scope

This module is an independent C++ implementation based on the supplied EEL reference and public technical descriptions. It is not Waves source code, an official Waves product, or a claim of bit-identical behavior.

## Patent references checked

- **US5930373A — Method and system for enhancing quality of sound signal (K.S. Waves Ltd.)**. The US record lists the patent as expired by lifetime. Its disclosed signal path derives low/high bands, generates a residue-harmonic sequence (including at least three consecutive harmonics), matches the residue signal's loudness/dynamics to the low-frequency signal, then sums it with the high band. DC removal and retaining some original bass are described as optional refinements. Patent-family status is jurisdiction-specific; the US status is not a worldwide clearance.
- **WO2025215631A1 — Content-adaptive bass enhancement (Waves Audio Ltd.)**. This later PCT publication is marked pending in the public record. It describes a distinct content-adaptive control layer using bass periodicity, energy comparison between bass and higher bands, and reduction of harmonic energy when the predicted distortion risk is higher. This is not the original 1997 patent and is not yet implemented in this module.
- **US9319789B1 — Bass enhancement (TC Group AS / Music Tribe Innovation DK AS)**. This is a different approach: a level-dependent bass-substitution filter with variable gain and center frequency. The public record lists it as active/reinstated. It should not be mistaken for the Waves MaxxBass patent.

These public records are technical references, not legal opinions or freedom-to-operate conclusions.

## Current signal path

1. Split PCM into low and high bands around the crossover.
2. Apply low-frequency protection.
3. Generate residue harmonics with a recursive feedback path and feedback high-pass filtering.
4. Shape the harmonic spectrum with selectable HPF modes.
5. Apply linked stereo envelope control / upward compression.
6. Blend original bass and generated harmonics.
7. Apply output trim and a soft peak limiter.

The processor is integrated after the parametric EQ and before the active output sink. DSD is bypassed. The current implementation processes mono/stereo PCM only; multichannel is bypassed to avoid channel-layout corruption.

## Android controls

The dedicated Virtual Bass screen exposes crossover, original-bass level, harmonic level, decay, ratio, response, harmonic HPF mode, subsonic protection, output trim, enable/bypass, and starting presets. Settings are persisted locally and restored when returning to the player.

## Validation still required

A successful Android build proves compilation, not audio equivalence. Before calling the effect production-ready, validate:

- swept-sine and multitone frequency response;
- harmonic spectrum and residue expansion versus the EEL reference;
- transient attack/release and pumping;
- stereo-link behavior and mono compatibility;
- DC, intermodulation, clipping and true-peak behavior;
- CPU load and stability at 44.1, 48 and 96 kHz;
- PCM 16/24/32-bit and float paths on actual Android hardware.

The content-adaptive layer from WO2025215631A1 should be a separately switchable mode, implemented and evaluated independently rather than silently changing the classic EEL-derived behavior.
