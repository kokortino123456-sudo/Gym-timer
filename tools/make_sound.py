#!/usr/bin/env python3
"""Generates the default timer-finished sound (app/src/main/res/raw/timer_done.ogg).

Three bright bell strikes. Needs numpy and ffmpeg (with libvorbis).
To use your own sound instead, just replace the .ogg file (keep the name
timer_done) and bump CHANNEL_ID in Notifications.kt - Android caches a
channel's sound after it is first created.
"""
import subprocess
import wave
from pathlib import Path

import numpy as np

SR = 44100
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw/timer_done.ogg"


def bell(freq: float, length: float = 1.1) -> np.ndarray:
    t = np.linspace(0, length, int(SR * length), endpoint=False)
    # inharmonic partials give a bell-like timbre
    partials = [(1.0, 1.0, 5.0), (2.76, 0.5, 7.0), (5.40, 0.25, 10.0), (0.5, 0.4, 3.5)]
    sig = sum(a * np.exp(-d * t) * np.sin(2 * np.pi * freq * m * t) for m, a, d in partials)
    attack = np.minimum(t / 0.004, 1.0)
    return sig * attack


def main() -> None:
    strikes = [(0.00, 880.0), (0.38, 1108.7), (0.76, 1318.5)]
    total = 2.4
    mix = np.zeros(int(SR * total))
    for start, freq in strikes:
        b = bell(freq)
        i = int(start * SR)
        mix[i : i + len(b)] += b
    mix /= np.max(np.abs(mix)) / 0.9
    pcm = (mix * 32767).astype(np.int16)

    wav_path = Path("/tmp/timer_done.wav")
    with wave.open(str(wav_path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())

    OUT.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path), "-c:a", "libvorbis", "-q:a", "4", str(OUT)],
        check=True,
    )
    print("wrote", OUT, OUT.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
