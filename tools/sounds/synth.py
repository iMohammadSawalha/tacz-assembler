"""Original synthesized sound options for the Ammunition Press (no samples, pure numpy)."""
import math
import wave
from pathlib import Path

import numpy as np

SR = 44100
OUT = Path(__file__).resolve().parent
rng = np.random.default_rng(7)


def t(seconds):
    return np.arange(int(SR * seconds)) / SR


def biquad(x, kind, freq, q=0.707):
    w0 = 2 * math.pi * freq / SR
    alpha = math.sin(w0) / (2 * q)
    cw = math.cos(w0)
    if kind == "low":
        b = [(1 - cw) / 2, 1 - cw, (1 - cw) / 2]
    elif kind == "high":
        b = [(1 + cw) / 2, -(1 + cw), (1 + cw) / 2]
    else:  # band
        b = [alpha, 0, -alpha]
    a = [1 + alpha, -2 * cw, 1 - alpha]
    b = [v / a[0] for v in b]
    a1, a2 = a[1] / a[0], a[2] / a[0]
    y = np.zeros_like(x)
    x1 = x2 = y1 = y2 = 0.0
    for i, v in enumerate(x):
        out = b[0] * v + b[1] * x1 + b[2] * x2 - a1 * y1 - a2 * y2
        x2, x1, y2, y1 = x1, v, y1, out
        y[i] = out
    return y


def noise(seconds):
    return rng.uniform(-1, 1, int(SR * seconds))


def env(n, attack, decay):
    tt = np.arange(n) / SR
    rise = np.clip(tt / max(attack, 1e-4), 0, 1)
    return rise * np.exp(-tt * decay)


def place(buffer, clip, at):
    start = int(at * SR)
    end = min(len(buffer), start + len(clip))
    buffer[start:end] += clip[: end - start]


def normalize(x, peak=0.6):
    m = np.max(np.abs(x)) or 1
    return x / m * peak


def fade_edges(x, ms=4):
    n = int(SR * ms / 1000)
    ramp = np.linspace(0, 1, n)
    x[:n] *= ramp
    x[-n:] *= ramp[::-1]
    return x


def save(name, x):
    data = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with wave.open(str(OUT / f"{name}.wav"), "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(SR)
        f.writeframes(data.tobytes())


# ---------------------------------------------------------------- stamp hits (one per press)

def stamp_thump():
    tt = t(0.45)
    pitch = 75 * np.exp(-tt * 6) + 42
    phase = 2 * np.pi * np.cumsum(pitch) / SR
    body = np.sin(phase) * env(len(tt), 0.002, 11)
    click = biquad(noise(0.45), "low", 1800) * env(len(tt), 0.0005, 70)
    return fade_edges(normalize(body + 0.6 * click, 0.75))


def stamp_clank():
    tt = t(0.6)
    partials = [(523, 9), (1347, 14), (2209, 19), (3170, 26), (4421, 34)]
    ring = sum(np.sin(2 * np.pi * f * tt + i) * np.exp(-tt * d) / (i + 1)
               for i, (f, d) in enumerate(partials))
    hit = biquad(noise(0.6), "high", 2500) * env(len(tt), 0.0003, 90)
    thud = np.sin(2 * np.pi * 95 * tt) * env(len(tt), 0.001, 25)
    return fade_edges(normalize(0.55 * ring + 0.5 * hit + 0.6 * thud, 0.7))


def stamp_soft():
    tt = t(0.35)
    puff = biquad(noise(0.35), "low", 700) * env(len(tt), 0.012, 22)
    body = np.sin(2 * np.pi * 120 * tt) * env(len(tt), 0.004, 18)
    return fade_edges(normalize(puff + 0.5 * body, 0.55))


# ---------------------------------------------------------------- working loops (2 s, seamless)

LOOP = 2.0
XF = 0.12                     # generated past the loop end, then crossfaded over the start
GEN = LOOP + XF


def seam(x):
    """Crossfade the generated tail over the head so the 2 s loop repeats without a click."""
    n, length = int(SR * XF), int(SR * LOOP)
    ramp = np.linspace(0, 1, n)
    out = x[:length].copy()
    out[:n] = x[:n] * ramp + x[length:length + n] * (1 - ramp)
    return out


def loop_hydraulic():
    tt = t(GEN)
    wobble = 1 + 0.02 * np.sin(2 * np.pi * 0.5 * tt)
    hum = (np.sin(2 * np.pi * 55 * wobble * tt) + 0.45 * np.sin(2 * np.pi * 110 * tt)) * 0.35
    hiss = biquad(noise(GEN), "band", 2400, 0.9) * (0.5 - 0.5 * np.cos(2 * np.pi * tt / LOOP * 2)) ** 2
    return seam(normalize(hum + 0.55 * hiss, 0.45))


def loop_clockwork():
    tt = t(GEN)
    out = 0.12 * np.sin(2 * np.pi * 90 * tt)
    tick = biquad(noise(0.04), "band", 2100, 6) * env(int(SR * 0.04), 0.0003, 160)
    tock = biquad(noise(0.04), "band", 1500, 6) * env(int(SR * 0.04), 0.0003, 160)
    for i in range(13):  # six ticks per second, alternating tick/tock
        place(out, tick if i % 2 == 0 else tock * 0.8, i * LOOP / 12)
    return seam(normalize(out, 0.42))


def loop_servo():
    tt = t(GEN)
    f = 140 + 8 * np.sin(2 * np.pi * 1.0 * tt)
    phase = 2 * np.pi * np.cumsum(f) / SR
    saw = sum(np.sin(k * phase) / k for k in range(1, 9))
    motor = biquad(saw, "low", 900) * (0.75 + 0.25 * np.sin(2 * np.pi * 2.0 * tt))
    return seam(normalize(motor, 0.38))


def loop_quiet():
    tt = t(GEN)
    hum = np.sin(2 * np.pi * 60 * tt) + 0.35 * np.sin(2 * np.pi * 120 * tt) + 0.1 * np.sin(2 * np.pi * 180 * tt)
    pulse = 0.8 + 0.2 * np.sin(2 * np.pi * 0.5 * tt)
    air = biquad(noise(GEN), "low", 400) * 0.25
    return seam(normalize(hum * pulse + air, 0.28))


# ---------------------------------------------------------------- batch done

def done_bell():
    tt = t(1.2)
    f0 = 1318.5
    tone = sum(a * np.sin(2 * np.pi * f0 * r * tt) * np.exp(-tt * d)
               for r, a, d in [(1, 1, 3.2), (2.76, 0.45, 5.5), (5.4, 0.25, 9), (0.5, 0.3, 2.6)])
    strike = biquad(noise(1.2), "high", 4000) * env(len(tt), 0.0002, 200) * 0.3
    return fade_edges(normalize(tone + strike, 0.5))


def done_chime():
    out = np.zeros(int(SR * 1.0))
    for at, f in [(0.0, 880.0), (0.14, 1174.7)]:
        tt = t(0.8)
        note = (np.sin(2 * np.pi * f * tt) + 0.2 * np.sin(4 * np.pi * f * tt)) * env(len(tt), 0.004, 5)
        place(out, note, at)
    return fade_edges(normalize(out, 0.45))


def done_drop():
    out = np.zeros(int(SR * 0.9))
    place(out, stamp_soft() * 0.9, 0.0)
    for i, at in enumerate([0.08, 0.13, 0.17, 0.24, 0.29, 0.37]):
        f = rng.uniform(3200, 5200)
        tt = t(0.12)
        clink = np.sin(2 * np.pi * f * tt) * env(len(tt), 0.0002, 60) + \
            0.4 * np.sin(2 * np.pi * f * 1.5 * tt) * env(len(tt), 0.0002, 90)
        place(out, clink * (0.5 - 0.05 * i), at)
    return fade_edges(normalize(out, 0.5))


def done_latch():
    out = np.zeros(int(SR * 0.4))
    for at, f in [(0.0, 2600), (0.09, 1900)]:
        click = biquad(noise(0.05), "band", f, 5) * env(int(SR * 0.05), 0.0003, 140)
        place(out, click, at)
    tt = t(0.4)
    out += 0.3 * np.sin(2 * np.pi * 180 * tt) * env(len(tt), 0.001, 30)
    return fade_edges(normalize(out, 0.5))


CLIPS = {
    "stamp_thump": stamp_thump, "stamp_clank": stamp_clank, "stamp_soft": stamp_soft,
    "loop_hydraulic": loop_hydraulic, "loop_clockwork": loop_clockwork, "loop_servo": loop_servo, "loop_quiet": loop_quiet,
    "done_bell": done_bell, "done_chime": done_chime, "done_drop": done_drop, "done_latch": done_latch,
}

if __name__ == "__main__":
    for name, make in CLIPS.items():
        save(name, make())
        print("wrote", name)
