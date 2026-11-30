"""Original GUI art for the Ammunition Press screen.

Draws a vanilla-proportioned machine panel (176x166) and a 128x128 sprite sheet.
Every coordinate here must match PressScreen / PressMenu.
"""

PANEL_W, PANEL_H = 198, 166      # 176 plus the ammo box column
SHEET = 128

# Layout shared with PressMenu / PressScreen (slot frame top-left corners).
ENERGY = (7, 17, 12, 53)          # frame x, y, w, h
TEMPLATE = (21, 17)
INPUTS = [(21 + 18 * i, 40) for i in range(6)]
OUTPUTS = [(151, 22), (151, 40), (151, 58)]
ARROW = (131, 43, 18, 13)         # x, y, w, h (sprite size)
BOX_SLOTS = [(174, 17), (174, 58)]  # ammo box column: empty box in, filled box out
INVENTORY_Y = 83
HOTBAR_Y = 141

# Sprite sheet regions.
ARROW_BG = (0, 0)
ARROW_FILL = (0, 16)
ENERGY_FILL = (48, 0)             # 10 x 51
INFO_ICON = (0, 32)
CHECK_OFF = (16, 32)
CHECK_ON = (32, 32)
WARNING_ICON = (64, 32)
FACES_Y = 64                      # six 16x16 icons in PressControls.Face order
ARROW_DOWN_BG = (0, 96)           # 13 x 18, the progress arrow turned to point down
ARROW_DOWN_FILL = (16, 96)

OUTLINE = "1E1E1E"
BODY = "C6C6C6"
LIGHT = "FFFFFF"
SHADE = "555555"


def _canvas(width, height):
    return [[bytes(4)] * width for _ in range(height)]


def _px(pixels, x, y, rgb, alpha=255):
    pixels[y][x] = bytes.fromhex(rgb) + bytes([alpha])


def _rect(pixels, x, y, w, h, rgb, alpha=255):
    ink = bytes.fromhex(rgb) + bytes([alpha])
    for row in pixels[y:y + h]:
        row[x:x + w] = [ink] * w


def _slot(pixels, x, y, w=18, h=18):
    """Vanilla sunken slot: dark top-left, white bottom-right, gray well."""
    _rect(pixels, x, y, w, h, "8B8B8B")
    _rect(pixels, x, y, w - 1, 1, "373737")
    _rect(pixels, x, y, 1, h - 1, "373737")
    _rect(pixels, x + 1, y + h - 1, w - 1, 1, LIGHT)
    _rect(pixels, x + w - 1, y + 1, 1, h - 1, LIGHT)


def _panel(pixels, w, h):
    """Vanilla container frame with rounded corners."""
    _rect(pixels, 2, 0, w - 4, h, OUTLINE)
    _rect(pixels, 0, 2, w, h - 4, OUTLINE)
    _rect(pixels, 1, 1, w - 2, h - 2, OUTLINE)
    _rect(pixels, 1, 2, w - 2, h - 4, LIGHT)
    _rect(pixels, 2, 1, w - 4, h - 2, LIGHT)
    _rect(pixels, 3, 3, w - 5, h - 5, SHADE)
    _rect(pixels, 3, 3, w - 6, h - 6, BODY)
    # Soften the inner corners like the vanilla texture.
    _px(pixels, w - 3, 2, BODY)
    _px(pixels, 2, h - 3, BODY)


def panel_texture():
    pixels = _canvas(PANEL_W, PANEL_H)
    _panel(pixels, PANEL_W, PANEL_H)

    x, y, w, h = ENERGY
    _slot(pixels, x, y, w, h)
    _rect(pixels, x + 1, y + 1, w - 2, h - 2, "2A1214")
    for line in range(y + 6, y + h - 1, 5):
        _rect(pixels, x + 1, line, w - 2, 1, "1E0C0E")

    _slot(pixels, *TEMPLATE)
    for pos in INPUTS:
        _slot(pixels, *pos)
    for pos in OUTPUTS:
        _slot(pixels, *pos)
    for pos in BOX_SLOTS:
        _slot(pixels, *pos)
    for row in range(3):
        for column in range(9):
            _slot(pixels, 7 + column * 18, INVENTORY_Y + row * 18)
    for column in range(9):
        _slot(pixels, 7 + column * 18, HOTBAR_Y)
    return pixels


def _arrow(pixels, ox, oy, fill, edge):
    """An 18x13 right-pointing arrow: 5px shaft, 7-step triangular head, 1px outline."""
    for y in range(13):
        d = min(y, 12 - y)                       # 0 at the head corners, 6 at the tip row
        tip = 11 + d                             # outline column of the head at this row
        for x in range(10, tip):
            _px(pixels, ox + x, oy + y, edge if x == 10 and not 4 <= y <= 8 else fill)
        _px(pixels, ox + tip, oy + y, edge)
        if 3 <= y <= 9:
            for x in range(0, 10):
                outline = y in (3, 9) or x == 0
                _px(pixels, ox + x, oy + y, edge if outline else fill)
    for y in (3, 9):
        _px(pixels, ox + 10, oy + y, edge)


def _face(pixels, ox, oy, kind):
    """16x16 elevation of one face of the two-block cabinet (chamber over cabinet)."""
    frame, glass, glass_hi, slate, slate_hi, slate_lo = "1F232B", "8EC3CF", "C7E6EC", "455269", "5B6A84", "323C4E"
    walnut, walnut_lo, steel, red, brass, olive = "6A4C45", "3E2C28", "2B2D37", "8A3634", "DFC179", "5E6E45"

    def r(x, y, w, h, c):
        _rect(pixels, ox + x, oy + y, w, h, c)

    if kind == "top":
        r(0, 0, 16, 16, frame)
        r(1, 1, 14, 14, slate_lo)
        r(2, 2, 12, 12, steel)
        r(4, 4, 8, 8, "3D8FA3")
        r(5, 5, 6, 6, "62B7C7")
        r(5, 5, 3, 1, glass_hi)
        r(1, 1, 2, 2, slate_hi)
        r(13, 13, 2, 2, slate)
        return
    if kind == "bottom":
        r(0, 0, 16, 16, frame)
        r(1, 1, 14, 14, steel)
        for fx, fy in ((1, 1), (12, 1), (1, 12), (12, 12)):
            r(fx, fy, 3, 3, "15171C")
        r(5, 5, 6, 6, slate_lo)
        r(6, 6, 4, 4, slate)
        return

    # Upper chamber (rows 0-7).
    r(0, 0, 16, 8, frame)
    if kind == "back":
        r(1, 1, 14, 7, steel)
        for y in (2, 4, 6):
            r(3, y, 10, 1, "22242C")
    else:
        r(1, 1, 14, 7, glass)
        r(2, 1, 1, 6, glass_hi)
        r(3, 1, 1, 1, glass_hi)
        if kind == "front":
            r(4, 1, 1, 7, "8A8F99")          # lift rail
            r(6, 2, 5, 2, red)               # upper stamp head
            r(8, 4, 1, 1, "E59751")          # copper blank
            r(9, 6, 4, 2, olive)             # output box
            r(10, 6, 2, 1, brass)
        else:
            r(6, 1, 2, 7, "8A8F99")
            r(9, 3, 3, 2, red)
            r(10, 6, 3, 2, olive)
    # Walnut worktop (row 8).
    r(0, 8, 16, 1, walnut)
    r(0, 9, 16, 1, walnut_lo)
    # Cabinet (rows 10-15).
    r(0, 10, 16, 6, frame)
    r(1, 10, 14, 5, slate)
    r(1, 10, 14, 1, slate_hi)
    if kind == "front":
        r(2, 11, 6, 4, slate_lo)
        for y in (11, 13):
            r(3, y, 4, 1, "1E2530")
        r(9, 11, 5, 4, slate_hi)
        r(10, 11, 3, 1, brass)
        r(9, 13, 1, 1, "C9CED6")
    elif kind == "back":
        for y in (11, 13):
            r(3, y, 10, 1, slate_lo)
    else:
        r(6, 11, 4, 3, slate_lo)
        r(7, 12, 2, 1, "8A8F99")
    r(1, 15, 2, 1, "15171C")
    r(13, 15, 2, 1, "15171C")


def sheet_texture():
    pixels = _canvas(SHEET, SHEET)
    _arrow(pixels, *ARROW_BG, fill="8B8B8B", edge="5E5E5E")
    _arrow(pixels, *ARROW_FILL, fill="FFFFFF", edge="5E5E5E")
    # Recolor the progress arrow fill to a warm brass gradient (left to right).
    ox, oy = ARROW_FILL
    for y in range(13):
        for x in range(18):
            if pixels[oy + y][ox + x][:3] == b"\xff\xff\xff":
                t = x / 17
                rgb = bytes((round(240 - 40 * t), round(196 - 70 * t), round(92 - 50 * t)))
                pixels[oy + y][ox + x] = rgb + b"\xff"

    # Thermal-style red energy fill, 10x51, brighter toward the top.
    ex, ey = ENERGY_FILL
    for y in range(51):
        t = y / 50
        for x in range(10):
            base = (230 - 120 * t, 48 - 30 * t, 40 - 26 * t)
            if x in (1, 2):
                base = (min(255, base[0] + 25), base[1] + 40, base[2] + 34)
            elif x in (8, 9):
                base = (base[0] * .72, base[1] * .6, base[2] * .6)
            if (y - 4) % 5 == 0:
                base = (base[0] * .8, base[1] * .75, base[2] * .75)
            pixels[ey + y][ex + x] = bytes(max(0, min(255, round(c))) for c in base) + b"\xff"

    # Info icon: a blue disc with a white "i".
    ix, iy = INFO_ICON
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            d = dx * dx + dy * dy
            if d <= 49:
                _px(pixels, ix + x, iy + y, "1F4F8F")
            if d <= 36:
                _px(pixels, ix + x, iy + y, "3A7BD5")
    _rect(pixels, ix + 7, iy + 3, 2, 2, LIGHT)
    _rect(pixels, ix + 6, iy + 6, 3, 1, LIGHT)
    _rect(pixels, ix + 7, iy + 6, 2, 6, LIGHT)
    _rect(pixels, ix + 6, iy + 12, 4, 1, LIGHT)

    # 9x9 checkboxes.
    for (cx, cy), checked in ((CHECK_OFF, False), (CHECK_ON, True)):
        _slot(pixels, cx, cy, 9, 9)
        _rect(pixels, cx + 1, cy + 1, 7, 7, "E8E8E8" if not checked else "4C9A4C")
        if checked:
            mark = ("......#", ".....##", "#...##.", "##.##..", ".###...", "..#....")
            for py, line in enumerate(mark):
                for px, cell in enumerate(line):
                    if cell == "#":
                        _px(pixels, cx + 1 + px, cy + 2 + py, LIGHT)

    # Warning sign for the Info tab handle: a red-rimmed amber triangle with a dark "!".
    wx, wy = WARNING_ICON
    for y in range(1, 15):
        half = (y - 1) * 7 / 13                     # widens from the apex (row 1) to the base (row 14)
        for x in range(16):
            d = abs(x - 7.5)
            if d <= half + 0.5:
                rim = d > half - 1.0 or y == 14
                _px(pixels, wx + x, wy + y, "A3231B" if rim else "F2B530")
    _rect(pixels, wx + 7, wy + 5, 2, 5, "2A1A08")
    _rect(pixels, wx + 7, wy + 11, 2, 2, "2A1A08")

    # Down arrows for the ammo box column: copy the right-pointing arrows rotated a quarter turn clockwise.
    for (sx, sy), (dx, dy) in ((ARROW_BG, ARROW_DOWN_BG), (ARROW_FILL, ARROW_DOWN_FILL)):
        for y in range(13):
            for x in range(18):
                # right-pointing (x, y) -> down-pointing (12 - y, x)
                pixels[dy + x][dx + 12 - y] = pixels[sy + y][sx + x]
    # The fill for the down arrow runs top to bottom, so give it a vertical gradient instead.
    dx, dy = ARROW_DOWN_FILL
    for y in range(18):
        for x in range(13):
            if pixels[dy + y][dx + x][3] and pixels[dy + y][dx + x][:3] != bytes.fromhex("5E5E5E"):
                t = y / 17
                pixels[dy + y][dx + x] = bytes((round(240 - 40 * t), round(196 - 70 * t), round(92 - 50 * t))) + b"\xff"

    for index, kind in enumerate(("top", "left", "front", "right", "back", "bottom")):
        _face(pixels, index * 16, FACES_Y, "side" if kind in ("left", "right") else kind)
    return pixels


def gui_assets(write_png):
    def save(pixels, width, height, name):
        rows = [b"\x00" + b"".join(row) for row in pixels]
        write_png(f"textures/gui/{name}.png", width, height, rows)

    save(panel_texture(), PANEL_W, PANEL_H, "ammunition_press")
    save(sheet_texture(), SHEET, SHEET, "controls")
