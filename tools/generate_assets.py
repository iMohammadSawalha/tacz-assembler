"""Regenerate the original item, cabinet and console assets with Python 3."""
import json
from pathlib import Path
import random
import struct
import sys
import zlib

sys.dont_write_bytecode = True
from generate_ammunition_press import cabinet_assets
from generate_gui import gui_assets
from generate_templates import rows_of, template_textures

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/tacz_assembler"
PALETTE = {
    "slate": "455269", "walnut": "553E39", "steel": "2B2D37",
    "box": "51603B", "glass": "62B7C7",
    "lamp": "FFE7C9", "brass": "DFC179",
}


def color(name, shade=0, alpha=255):
    base = bytes.fromhex(PALETTE[name])
    return bytes(max(0, min(255, c + shade)) for c in base) + bytes([alpha])


def chunk(kind, data):
    return (struct.pack(">I", len(data)) + kind + data
            + struct.pack(">I", zlib.crc32(kind + data)))


def texture(name):
    rng = random.Random(name)
    rows = [b"\x00" + b"".join(color(name, rng.randint(-5, 5))
                                for _ in range(16)) for _ in range(16)]
    write_png("textures/block/" + name + ".png", 16, 16, rows)


def write_png(path, width, height, rows):
    data = (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(b"".join(rows), 9)) + chunk(b"IEND", b""))
    path = ASSETS / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def write_json(path, obj):
    path = ASSETS / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n")


def item_assets():
    icons = {
        "speed_upgrade": [
            "", "", "....s.s.s.s", "...ssssssssss",
            "..sbbbbbbbbbbs", ".ssbtttttttbbss", "..sbtltltltbbs", ".ssbttltltlbss",
            "..sbtltltltbbs", ".ssbtttttttbbss", "..sbbbbbbbbbbs", "...ssssssssss",
            "....s.s.s.s", "", "", "",
        ],
        "efficiency_upgrade": [
            "", "", "....s.s.s.s", "...ssssssssss",
            "..sbbbbbbbbbbs", ".ssbooooooobbss", "..sboolbloobbs", ".ssbobllooobss",
            "..sboolboobbbs", ".ssbooooooobbss", "..sbbbbbbbbbbs", "...ssssssssss",
            "....s.s.s.s", "", "", "",
        ],
        "parallel_upgrade": [
            "", "", "....s.s.s.s", "...ssssssssss",
            "..sbbbbbbbbbbs", ".ssbtttttttbbss", "..sbllllllltbs", ".ssbtttttttbbss",
            "..sbllllllltbs", ".ssbtttttttbbss", "..sbbbbbbbbbbs", "...ssssssssss",
            "....s.s.s.s", "", "", "",
        ],
        "muffler_upgrade": [
            "", "", "....s.s.s.s", "...ssssssssss",
            "..sbbbbbbbbbbs", ".ssbwwwwwwwbbss", "..sbwswswswbbs", ".ssbwwwwwwwbbss",
            "..sbwswswswbbs", ".ssbwwwwwwwbbss", "..sbbbbbbbbbbs", "...ssssssssss",
            "....s.s.s.s", "", "", "",
        ],
        "configuration_card": [
            "", "", "..ssssssssssss", "..sllllllllllls", "..slbbbbbbbblls", "..slllllllllll s".replace(" ", ""),
            "..sltttlllllllss", "..sltttlwwwwlls", "..sltttlllllllss", "..sllllllwwwwls",
            "..slllllllllll s".replace(" ", ""), "..sbbbbbbbbbbbs", "..ssssssssssss", "", "", "",
        ],
    }
    inks = {"s": "steel", "w": "walnut", "b": "brass", "l": "lamp", "t": "glass", "o": "box"}
    for name, pixels in icons.items():
        rows = [b"\x00" + b"".join(color(inks[ink]) if ink != "." else bytes(4) for ink in row.ljust(16, "."))
                for row in pixels]
        write_png(f"textures/item/{name}.png", 16, 16, rows)
        write_json(f"models/item/{name}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"tacz_assembler:item/{name}"},
        })


def template_assets():
    for name, pixels in template_textures().items():
        write_png(f"textures/item/{name}.png", 16, 16, rows_of(pixels))
    write_json("models/item/ammo_blueprint_imprinted.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "tacz_assembler:item/ammo_blueprint_imprinted"},
    })
    write_json("models/item/ammo_blueprint.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "tacz_assembler:item/ammo_blueprint"},
        "overrides": [{"predicate": {"tacz_assembler:imprinted": 1}, "model": "tacz_assembler:item/ammo_blueprint_imprinted"}],
    })


def main():
    item_assets()
    template_assets()
    gui_assets(write_png)
    texture("slate")
    cabinet_assets(write_png, write_json)


if __name__ == "__main__":
    main()
