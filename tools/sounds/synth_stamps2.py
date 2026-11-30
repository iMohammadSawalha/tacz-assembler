"""Second round of original stamp-hit options."""
import numpy as np
from synth import SR, t, biquad, noise, env, place, normalize, fade_edges, save, rng

def pneumatic():
    """Air hiss into a solid thunk, like a pneumatic press."""
    out = np.zeros(int(SR * 0.55))
    hiss = biquad(noise(0.16), "band", 3200, 0.8) * np.linspace(0.2, 1, int(SR * 0.16)) ** 2
    place(out, hiss * 0.5, 0.0)
    tt = t(0.4)
    pitch = 95 * np.exp(-tt * 9) + 55
    body = np.sin(2 * np.pi * np.cumsum(pitch) / SR) * env(len(tt), 0.001, 14)
    knock = biquad(noise(0.4), "low", 2500) * env(len(tt), 0.0004, 60)
    place(out, body + 0.5 * knock, 0.15)
    return fade_edges(normalize(out, 0.7))

def punch():
    """A short, tight 'chunk': mid-range body with a sharp metal snap, no long ring."""
    tt = t(0.3)
    body = np.sin(2 * np.pi * (180 * np.exp(-tt * 20) + 110) * tt) * env(len(tt), 0.0008, 26)
    snap = biquad(noise(0.3), "band", 3600, 2.5) * env(len(tt), 0.0002, 110)
    ring = np.sin(2 * np.pi * 1870 * tt) * env(len(tt), 0.0005, 45) * 0.25
    return fade_edges(normalize(body + 0.7 * snap + ring, 0.7))

def double_tap():
    """Two quick thuds, the die closing then seating."""
    out = np.zeros(int(SR * 0.45))
    for at, f, g in [(0.0, 85, 1.0), (0.09, 70, 0.75)]:
        tt = t(0.3)
        hit = np.sin(2 * np.pi * (f * np.exp(-tt * 8) + 45) * tt) * env(len(tt), 0.001, 18)
        click = biquad(noise(0.3), "low", 2000) * env(len(tt), 0.0004, 80)
        place(out, (hit + 0.45 * click) * g, at)
    return fade_edges(normalize(out, 0.7))

def rivet():
    """A light, bright tap with a short ring, like a rivet press. Small and clean."""
    tt = t(0.4)
    tap = biquad(noise(0.4), "high", 1800) * env(len(tt), 0.0002, 130)
    ring = sum(a * np.sin(2 * np.pi * f * tt) * np.exp(-tt * d) for f, a, d in [(1240, 1, 22), (2980, .5, 30), (4630, .3, 40)])
    body = np.sin(2 * np.pi * 160 * tt) * env(len(tt), 0.001, 30) * 0.6
    return fade_edges(normalize(0.6 * tap + 0.35 * ring + body, 0.6))

def anvil_light():
    """A mellow hammer-on-anvil tone, softer than a clank."""
    tt = t(0.7)
    tone = sum(a * np.sin(2 * np.pi * f * tt) * np.exp(-tt * d) for f, a, d in [(880, 1, 9), (2290, .35, 14), (3570, .15, 20)])
    hit = biquad(noise(0.7), "band", 1200, 1.2) * env(len(tt), 0.0003, 70)
    thud = np.sin(2 * np.pi * 110 * tt) * env(len(tt), 0.001, 22)
    return fade_edges(normalize(0.4 * tone + 0.5 * hit + 0.7 * thud, 0.6))

for name, make in {"stamp2_pneumatic": pneumatic, "stamp2_punch": punch, "stamp2_double": double_tap,
                   "stamp2_rivet": rivet, "stamp2_anvil": anvil_light}.items():
    save(name, make())
    print("wrote", name)
