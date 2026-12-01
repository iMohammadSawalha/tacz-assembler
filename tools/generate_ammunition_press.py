"""Port the original Option B cabinet and motion from design/bench-options.html."""

from math import exp, pi, sin
import random


ATLAS_SIZE = 128
TILE = 16
MATERIALS = {
    "slate": "455269", "dark": "2B2D37", "black": "202328", "vent": "353B49",
    "wood": "553E39", "mat": "343735", "steel": "90999D", "red": "773231",
    "olive": "51603B", "paper": "B9A287", "brass": "DFC179", "plate": "AFA390",
    "glass": "B5E6DF", "lamp": "8E8578", "glow": "FFE7C9", "port": "DDE1E4",
    "copper": "B57955", "indicator": "5D524A",
}
FACES = ("north", "south", "east", "west", "up", "down")
STAGES = (1.6, 1.8, 1.8, 1.5, 1.7, 1.6)


def atlas(write_png):
    pixels = [[bytes(4)] * ATLAS_SIZE for _ in range(ATLAS_SIZE)]
    mask = [[bytes(4)] * ATLAS_SIZE for _ in range(ATLAS_SIZE)]
    for tile, (name, rgb) in enumerate(MATERIALS.items()):
        rng = random.Random(name)
        ox, oy = tile % 8 * TILE, tile // 8 * TILE
        base = bytes.fromhex(rgb)
        for y in range(TILE):
            for x in range(TILE):
                shade = rng.randrange(-6, 7)
                if name == "wood":
                    shade += 3 * ((y + (x + y) // 9) % 5 - 2)
                if name == "mat":
                    shade -= 10 * (y % 3 == 1)
                if name == "vent" and 2 <= x <= 13 and 3 <= y <= 13:
                    shade += (-29, 16, 0)[y % 3]
                if name == "plate" and 3 <= x <= 12 and 5 <= y <= 10:
                    shade -= 36 * (x % 3 != 1)
                if name == "port" and (x in (2, 13) or y in (2, 13)):
                    shade -= 39
                shade += 14 * (x == 0 or y == 0) - 16 * (x == 15 or y == 15)
                alpha = 255
                if name == "glass":
                    alpha = 24
                    if x == 0 or y == 0:
                        alpha = 79
                    elif (x + y == 13 and y < 6) or (x + y == 16 and y < 4):
                        alpha = 62
                pixel = bytes(max(0, min(255, c + shade)) for c in base) + bytes([alpha])
                pixels[oy + y][ox + x] = pixel
                if name == "glow":
                    mask[oy + y][ox + x] = pixel
    for suffix, image in (("", pixels), ("_glowmask", mask)):
        write_png(f"textures/block/ammunition_press{suffix}.png", ATLAS_SIZE, ATLAS_SIZE,
                  [b"\x00" + b"".join(row) for row in image])


def model():
    bones = {}

    def bone(name, pivot=(0, 0, 0), parent=None, rotation=None):
        x, y, z = pivot
        entry = {"name": name, "pivot": [x, y, -z]}
        if parent:
            entry["parent"] = parent
        if rotation:
            entry["rotation"] = rotation
        bones[name] = entry

    def cube(name, center, size, material, faces=FACES, rotation=None):
        x, y, z = center
        w, h, d = size
        face_uv = {}
        for face in faces:
            skin = material[face] if isinstance(material, dict) else material
            index = list(MATERIALS).index(skin)
            face_uv[face] = {"uv": [index % 8 * TILE, index // 8 * TILE],
                             "uv_size": [TILE, TILE]}
        entry = {
            "origin": [round(x - w / 2, 4), round(y - h / 2, 4), round(-z - d / 2, 4)],
            "size": list(size), "uv": face_uv,
        }
        if rotation:
            entry["pivot"] = [x, y, -z]
            entry["rotation"] = rotation
        bones[name].setdefault("cubes", []).append(entry)

    def parts(name, rows):
        for x, y, z, w, h, d, mat in rows:
            cube(name, (x, y, z), (w, h, d), mat)

    bone("cabinet")
    for x in (-6.6, 6.6):
        for z in (-6.4, 6.4):
            cube("cabinet", (x, .58, z), (1.8, 1.16, 1.8), "black")
            cube("cabinet", (x, 7.25, z), (1.14, 12.8, 1.14), "dark")
    parts("cabinet", [
        (0, 7.97, 0, 14.75, 13.2, 14.3, "slate"),
        (-2.6, 8.1, 7.27, 8.3, 10.75, .22, "vent"),
        (4.43, 8.12, 7.3, 4.72, 10.76, .27, "slate"),
        (3.18, 9, 7.56, .38, 3, .56, "steel"),
        (4.8, 11.95, 7.52, 2.94, 1.32, .15, "plate"),
        (0, 2.63, 7.27, 14.35, .35, .25, "black"),
        (0, 3.7, 7.34, 12.0, 1.08, .27, "dark"),
        (0, 3.75, 7.54, 2.3, .28, .32, "steel"),
        (0, 14.85, 0, 15.8, .6, 15.65, "dark"),
        (0, 15.57, 0, 16, .84, 16, "wood"),
        (0, 16.04, .65, 12.8, .1, 11.8, "mat"),
        (7.61, 9.1, 1.2, .5, 4.8, 6.4, "dark"),
        (7.9, 9.55, 1.2, .16, 2.6, 5.8, "slate"),
        (7.86, 7.66, 1.2, .17, .75, 4.8, "black"),
        (0, .68, 0, 10, .45, 10, "dark"),
    ])

    bone("chamber")
    bone("glass")
    for k in (-1, 1):
        for z in (-7.23, 7.23):
            cube("chamber", (k * 7.23, 23.6, z), (.48, 15.2, .5), "dark")
        cube("chamber", (0, 31.2, k * 7.23), (14.96, .45, .48), "slate")
        cube("chamber", (k * 7.23, 31.2, 0), (.45, .45, 14.0), "slate")
        cube("chamber", (0, 16.28, k * 7.23), (14.95, .48, .5), "dark")
        cube("chamber", (k * 7.23, 16.28, 0), (.46, .48, 14.0), "dark")
        cube("glass", (0, 23.74, k * 7.22), (14.02, 14.49, 0), "glass", ("north",))
        cube("glass", (k * 7.22, 23.74, 0), (0, 14.49, 14.02), "glass", ("west",))
    parts("chamber", [
        (0, 31.55, -2.6, 15.31, .34, 9.81, "slate"),
        (0, 31.86, -2.6, 5.2, .28, 4.0, "dark"),
        (0, 23.36, -4.92, 13.1, 14, .55, "dark"),
        (0, 28.15, -2.65, 7.4, .42, 3.55, "wood"),
        (0, 30.68, -.9, 10.15, .62, 1.45, "dark"),
        (5.3, 30.7, -.9, 2.15, .55, 1.15, "dark"),
        (-2.0, 28.26, -2.65, 2.75, .24, 1.8, "dark"),
        (-2.25, 28.71, -2.65, 1.84, .66, 1.17, "copper"),
        (.25, 28.71, -2.65, 1.68, .68, 1.55, "olive"),
        (.25, 29.07, -2.65, 1.42, .08, 1.29, "black"),
        (0, 16.57, 4.65, 7.3, .55, 5.2, "dark"),
        (-5.76, 17.45, 3.7, 1.5, 2.7, 1.26, "red"),
        (-5.76, 18.8, 3.7, 1.64, .2, 1.39, "steel"),
    ])
    for x in (-4.5, 4.5):
        cube("chamber", (x, 23.3, -2.45), (.76, 13.8, .82), "steel")
        cube("chamber", (x, 23.3, -3.14), (1.42, 13.8, .5), "slate")
    for x in (-5, 5):
        cube("chamber", (x, 30.5, -.9), (.45, .85, 1.55), "black")
    for y in (18.75, 23.1, 28.15):
        cube("chamber", (0, y, -3.5), (10.4, .57, 1.15), "slate")
        for x in (-5.9, 5.9):
            cube("chamber", (x, y + .12, -3.0), (1.22, .74, .72), "brass")
    for index in range(4):
        cube("chamber", (0, 16.98, 3.15 + index * .98), (6.55, .38, .48), "steel")

    bone("lamp")
    bone("lamp_glow")
    bone("indicator_glow", (5.75, 30.22, -.9))
    for x, y, w, h, d, skin, emitter in [
        (0, 30.37, 9.35, .42, .88, "lamp", "lamp_glow"),
        (5.75, 30.22, 1.04, .55, 1.04, "indicator", "indicator_glow"),
    ]:
        cube("lamp", (x, y, -.9), (w, h, d), skin)
        cube(emitter, (x, y, -.9), (w + .02, h + .02, d + .02), "glow")

    for index, y in enumerate((19.25, 26.4)):
        name = f"wheel_{index}"
        bone(name, (-5.68, y, -1.65))
        for spoke in range(4):
            cube(name, (-5.68, y, -1.65), (2.35, .67, .46), "red", rotation=[0, 0, spoke * 45])
        cube(name, (-5.68, y, -1.37), (.62, .62, .42), "brass")

    bone("lift", (0, 24.6, 0))
    parts("lift", [(0, 24.31, .05, 7.35, .56, 5.15, "slate"),
                   (0, 24.22, 2.2, 7.55, .6, .54, "red")])
    for x in (-4.45, 4.45):
        cube("lift", (x, 24.6, -2.44), (1.1, 1.55, .97), "dark")
    for name, x, y, mount in (("upper_stamp", -2.1, 27.6, 28.9),
                               ("lower_stamp", 2.5, 23.7, 25.05)):
        cube("chamber", (x, mount, -1.2), (2.6, .62, 4.65), "slate")
        cube("chamber", (x, mount, 1.05), (1.6, .75, 1.3), "red")
        bone(name, (x, y, 1.05))
        parts(name, [(x, y + 1.35, 1.05, .76, 2.6, .76, "steel"),
                     (x, y + .33, 1.05, 2.45, 1.14, 1.84, "red"),
                     (x, y - .32, 1.05, 2.67, .36, 2.02, "dark")])
    bone("stamp_bridge", (2.5, 25.12, 1.05))
    cube("stamp_bridge", (4.2, 25.12, 1.05), (3.8, .5, 1), "dark")
    bone("carried_item", (-2.1, 25.02, 1.05))
    bones["carried_item"]["locators"] = {"round": [-2.1, 25.02, -1.05]}

    bone("output_box", (2.45, 17.22, 4.65))
    parts("output_box", [(2.45, 17.34, 4.65, 4.35, .24, 3.25, "olive"),
                         (2.45, 18.08, 6.275, 4.35, 1.4, .14, "paper"),
                         (2.45, 18.08, 3.025, 4.35, 1.4, .14, "olive")])
    for x in (.275, 4.625):
        cube("output_box", (x, 18.1, 4.65), (.16, 1.44, 3.25), "olive")
    bone("box_lid", (2.45, 18.9, 3.025), "output_box", [115, 0, 0])
    cube("box_lid", (2.45, 18.9, 4.65), (4.6, .19, 3.4), "olive")
    for row in range(5):
        name = f"rounds_{row}"
        bone(name, parent="output_box")
        for col in range(7):
            cube(name, (2.45 + .56 * (col - 3), 18.22, 4.65 + .52 * (row - 2)),
                 (.32, 1.34, .32), "brass")

    # Each horizontal port marks both halves. The upper markers sit on the frame.
    for name, sign in (("front", 1), ("back", -1), ("right", 1), ("left", -1)):
        name = "port_" + name
        bone(name)
        if name in ("port_front", "port_back"):
            cube(name, (-4.65, 4.98, sign * 7.43), (2.6, 1.35, .12), "port")
            cube(name, (0, 31.2, sign * 7.50), (7.3, .38, .075), "port")
        else:
            x = 8.0 if sign > 0 else -7.42
            cube(name, (x, 9.55, 1.2), (.075, 2.16, 4.92), "port")
            cube(name, (sign * 7.50, 31.2, 0), (.075, .38, 7.3), "port")
    bone("port_top")
    cube("port_top", (0, 32, -2.6), (4.6, .04, 3.4), "port")
    bone("port_bottom")
    cube("port_bottom", (0, .43, 0), (5.8, .04, 4.9), "port")
    return list(bones.values())


def clip():
    def clamp(p):
        return max(0, min(p, 1))

    def mix(a, b, p):
        return a + (b - a) * p

    def ease(p):
        p = clamp((p - .10) / .78)
        return p * p * (3 - 2 * p)

    def stroke(p):
        if p < .28:
            return -.16 * ease(p / .28)
        if p < .5:
            return mix(-.16, 1, (p - .28) ** 2 / .22 ** 2)
        t = clamp((p - .5) / .5)
        return (1 - ease(t)) * (1 - .16 * sin(t * 16) * exp(-5 * t))

    def path(a, b, p, arc=0):
        x, y, z = [mix(start, end, p) for start, end in zip(a, b)]
        return x, y + sin(pi * p) * arc, z

    bones = {}
    def key(name, channel, time, value):
        bones.setdefault(name, {}).setdefault(channel, {})[time] = [round(v, 4) for v in value]

    elapsed = 0
    for stage, duration in enumerate(STAGES):
        # Sample the approved easing curves, including exact impact and switch frames.
        samples = {n / 16 for n in range(17)}
        samples.update({1: {.28, .5}, 2: {.25, .37, .46, .625}, 3: {.22}, 5: {.28, .34, .51}}.get(stage, ()))
        for p in sorted(samples):
            t = str(round(.2 * (elapsed + duration * p), 5))
            travel = 0 if stage < 2 else 1 if stage > 2 else ease(p / .37)
            reset = ease((p - .51) / .49) if stage == 5 else 0
            polish = 0 if stage < 3 else ease(p) if stage == 3 else 1
            lift = mix(mix(24.6, 20.25, travel) - polish * .85, 24.6, reset)
            angle = (travel * 2.4 + polish * .5) * (1 - reset) * 180 / pi
            lower_x = mix(5.9, 2.5, travel * (1 - reset))
            second_hit = clamp((p - .25) / .75) if stage == 2 else 0
            hit = stroke(p) if stage == 1 else stroke(second_hit) if stage == 2 else 0
            key("lift", "position", t, (0, lift - 24.6, 0))
            key("wheel_0", "rotation", t, (0, 0, angle))
            key("wheel_1", "rotation", t, (0, 0, -angle))
            key("upper_stamp", "position", t, (0, -1.65 * hit if stage == 1 else 0, 0))
            key("lower_stamp", "position", t, (lower_x - 2.5, -1.5 * hit if stage == 2 else 0, 0))
            key("stamp_bridge", "scale", t, ((lower_x - 2.5 + 1.1) / 3.8, 1, 1))

            center = (mix(-2.1, 2.5, travel), lift + .42, 1.05)
            # Over the middle of the box's opening, then down inside its walls.
            rim, slot = (2.45, 19.75, 4.4), (2.45, 18.1, 4.35)
            roll = 0
            if stage == 0:
                center = path((-2, 29.3, -2.65), center, ease(p), .65)
            elif stage == 4:
                center = path(center, rim, ease(p), .78)
                roll = -.44 * ease(p)
            elif stage == 5:
                center = path(rim, slot, ease(p / .28))
                roll = -.44 * (1 - ease(p / .28))
            x, y, z = center
            key("carried_item", "position", t, (x + 2.1, y - 25.02, -z + 1.05))
            key("carried_item", "rotation", t, (0, 0, -roll * 180 / pi))
            squash = (.23 if stage == 1 else .20) * max(0, hit) ** 3
            key("carried_item", "scale", t, (1 + squash * .35, 1 - squash, 1 + squash * .35))
            # The box stays put under the drop and gives a small bounce as the round lands in it.
            landed = clamp((p - .24) / .4) if stage == 5 else 0
            key("output_box", "position", t, (0, -.16 * sin(pi * landed) * (1 - landed), 0))
        elapsed += duration
    return {
        "loop": True, "animation_length": 2, "bones": bones,
        "sound_effects": {"0.5": {"effect": "high"}, "0.905": {"effect": "low"}},
        "particle_effects": {
            "0.12": {"effect": "load", "locator": "round"},
            "0.5": {"effect": "high", "locator": "round"},
            "0.905": {"effect": "low", "locator": "round"},
            "1.106": {"effect": "polish", "locator": "round"},
        },
    }


def cabinet_assets(write_png, write_json):
    atlas(write_png)
    bones = model()
    for item in (False, True):
        name = "ammunition_press_item" if item else "ammunition_press"
        model_bones = [b for b in bones if not b["name"].startswith(("rounds_", "port_"))
                       and not b["name"].endswith("_glow")] if item else bones
        write_json(f"geo/{name}.geo.json", {
            "format_version": "1.12.0", "minecraft:geometry": [{
                "description": {"identifier": "geometry.tacz_assembler." + name, "texture_width": ATLAS_SIZE,
                                "texture_height": ATLAS_SIZE, "visible_bounds_width": 2,
                                "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]},
                "bones": model_bones,
            }],
        })
    write_json("animations/ammunition_press.animation.json", {
        "format_version": "1.8.0", "animations": {
            "idle": {"loop": True, "animation_length": 4, "bones": {
                "lift": {"position": {"0": [0, 0, 0], "2": [0, .12, 0], "4": [0, 0, 0]}},
            }},
            "working": clip(),
            "stalled": {"loop": True, "animation_length": 1.2, "bones": {
                "indicator_glow": {"scale": {"0": [1, 1, 1], ".54": [1, 1, 1],
                                             ".55": [0, 0, 0], "1.2": [0, 0, 0]}},
            }},
            "no_power": {"loop": True, "animation_length": 1, "bones": {
                "indicator_glow": {"scale": [0, 0, 0]},
            }},
        },
    })
    for half in ("lower", "upper"):
        write_json(f"models/block/ammunition_press_{half}.json", {
            "parent": "minecraft:block/block", "textures": {"particle": "tacz_assembler:block/slate"},
        })
    write_json("blockstates/ammunition_press.json", {"variants": {
        f"facing={facing},half={half}": {"model": f"tacz_assembler:block/ammunition_press_{half}"}
        for facing in ("north", "east", "south", "west") for half in ("lower", "upper")
    }})
    write_json("models/item/ammunition_press.json", {
        "parent": "builtin/entity", "gui_light": "front",
        "display": {
            "gui": {"rotation": [24, 151, 0], "scale": [.43, .43, .43]},
            "ground": {"translation": [0, 3, 0], "scale": [.25, .25, .25]},
            "fixed": {"rotation": [0, 180, 0], "scale": [.46, .46, .46]},
            "firstperson_righthand": {"rotation": [0, 155, 0], "scale": [.40, .40, .40]},
            "firstperson_lefthand": {"rotation": [0, 155, 0], "scale": [.40, .40, .40]},
            "thirdperson_righthand": {"rotation": [55, 155, 0], "scale": [.30, .30, .30]},
            "thirdperson_lefthand": {"rotation": [55, 155, 0], "scale": [.30, .30, .30]},
        },
    })
