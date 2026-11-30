"""Original 16x16 art for the blank and imprinted Ammo Template (a blueprint sheet)."""

EDGE = "17345F"
PAPER = "2C5EA8"
PAPER_HI = "3A74C4"
GRID = "376CB9"
INK = "EAF3FF"
INK_SHADE = "B9D2F2"
CLIP = "B8692F"
CLIP_HI = "E59751"
FOLD = "8FB4E6"


def _canvas():
    return [[None] * 16 for _ in range(16)]


def _sheet(px):
    # Sheet body x=2..13, y=2..14 with a folded top-right corner.
    for y in range(2, 15):
        for x in range(2, 14):
            if x >= 11 and y <= 4 and (x - 11) > (y - 2):
                continue                      # cut corner
            edge = x in (2, 13) or y in (2, 14)
            px[y][x] = EDGE if edge else PAPER
    # Diagonal edge of the fold and the folded flap.
    for i in range(3):
        px[2 + i][11 + i] = EDGE
    for y, xs in ((3, (11,)), (4, (11, 12))):
        for x in xs:
            px[y][x] = FOLD
    # Light top-left inside edge.
    for x in range(3, 11):
        px[3][x] = PAPER_HI
    for y in range(3, 14):
        px[y][3] = PAPER_HI
    # Blueprint grid.
    for y in range(4, 14):
        for x in range(4, 13):
            if px[y][x] == PAPER and (x % 3 == 0 or y % 3 == 0):
                px[y][x] = GRID
    # Copper clip at the top.
    for x in range(6, 10):
        px[1][x] = CLIP
        px[2][x] = CLIP
    px[1][7] = CLIP_HI
    px[1][8] = CLIP_HI
    px[0][7] = CLIP
    px[0][8] = CLIP


def _cartridge(px):
    """A white line drawing of a round on the left of the sheet; the slot decorator owns the bottom-right."""
    lines = {
        3: (6,),
        4: (5, 7),
        5: (5, 7),
        6: (4, 5, 6, 7, 8),          # case mouth
        7: (4, 8),
        8: (4, 8),
        9: (4, 8),
        10: (4, 8),
        11: (4, 6, 8),               # primer
        12: (3, 4, 5, 6, 7, 8, 9),   # rim
    }
    for y, xs in lines.items():
        for x in xs:
            px[y][x] = INK
    px[4][6] = INK_SHADE
    px[5][6] = INK_SHADE


def template_textures():
    blank = _canvas()
    _sheet(blank)
    imprinted = _canvas()
    _sheet(imprinted)
    _cartridge(imprinted)
    return {"ammo_blueprint": blank, "ammo_blueprint_imprinted": imprinted}


def rows_of(px):
    out = []
    for row in px:
        line = b"\x00"
        for cell in row:
            line += bytes(4) if cell is None else bytes.fromhex(cell) + b"\xff"
        out.append(line)
    return out
