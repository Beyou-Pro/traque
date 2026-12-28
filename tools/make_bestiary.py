"""Draws the bestiary and the binoculars: their items, the open book of the screen with its marks, and what is seen through the lenses.
Needs Pillow and numpy.

Usage: python tools/make_bestiary.py [assets/wyverncraft folder]
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

# The open book, from the corner of the sheet. The same numbers are in BestiaryScreen.
WIDTH, HEIGHT = 308, 206
SHEET = (512, 256)
FRAME = (312, 0, 130, 92)
# Marks of 9 by 9 under the book, in the order of BestiaryArt.
MARKS_TOP = 208

LEATHER, LEATHER_DARK, LEATHER_LIGHT = (92, 38, 30), (54, 22, 20), (128, 60, 44)
GOLD, GOLD_DARK, GOLD_LIGHT = (196, 150, 66), (128, 88, 36), (242, 214, 130)
PAPER, PAPER_DARK, INK = (228, 208, 166), (186, 156, 108), (62, 42, 28)

COLOURS = {"o": (30, 20, 18), "r": LEATHER, "R": LEATHER_LIGHT, "d": LEATHER_DARK, "g": GOLD, "G": GOLD_LIGHT, "b": GOLD_DARK, "p": PAPER, "P": PAPER_DARK,
           "k": (38, 36, 42), "K": (66, 62, 72), "l": (104, 98, 112), "c": (92, 170, 206), "C": (196, 238, 250), "i": INK,
           "f": (214, 66, 30), "F": (250, 160, 50), "w": (46, 104, 206), "W": (128, 184, 246), "t": (206, 158, 16), "T": (250, 224, 80),
           "e": (70, 156, 190), "E": (190, 238, 248), "v": (92, 44, 150), "V": (170, 110, 224), "x": (150, 40, 32), "s": (120, 98, 70), "S": (196, 172, 128)}

BOOK_ITEM = """
................
..oooooooooooo..
.orrrrrrrrrrrgo.
.oRrrrrrrrrrrro.
.oRrgrrgrrgrrro.
.oRrGrrGrrGrrro.
.oRrgrrgrrgrrro.
.oRrrgrgrgrrrro.
.oRrrrgggrrrrro.
.oRrrrGGGrrrrro.
.oRrrrrgrrrrrro.
.oRrrrrrrrrrrgo.
.odddddddddddoo.
.opPpPpPpPpPpo..
.oddddddddddddo.
..oooooooooooo..
"""
BINOCULARS_ITEM = """
................
..oooo....oooo..
.oggggo..oggggo.
.okKKko..okKKko.
.okKlko..okKlko.
.okKlkoookKlkoo.
.orRRroggorRRro.
.orRRrgbbgrRRro.
.orRRroggorRRro.
.orrrro..orrrro.
okkKKkko.kkKKkko
okKKlkko.kKKlkko
oggggggoogggggGo
ocCCcccoocCCccco
.occcco..occcco.
..oooo....oooo..
"""
MARKS = {
    "fire": """
....f....
...ff....
...fFf...
.f.fFff..
.fffFFf..
.ffFFFff.
.ffFTFff.
..fFTFf..
...fff...""",
    "water": """
....w....
....w....
...www...
...wWw...
..wwWww..
..wWwww..
..wWwww..
..wwwww..
...www...""",
    "thunder": """
....tttt.
...tTTt..
...tTt...
..tTTttt.
..ttTTTt.
....tTt..
...tTt...
...tt....
...t.....""",
    "ice": """
....e....
.e..E..e.
..e.E.e..
...eEe...
eEEEEEEEe
...eEe...
..e.E.e..
.e..E..e.
....e....""",
    "void": """
...vvv...
..vVVVv..
.vVvvvVv.
vVvooovVv
vVvoVovVv
vVvooovVv
.vVvvvVv.
..vVVVv..
...vvv...""",
    "severing": """
.......ii
......iSi
.....iSi.
....iSi..
.i.iSi...
.iiSi....
..iii....
.ii.i....
ii.......""",
    "crushing": """
..iiiii..
.iSSSSsi.
.iSSsssi.
.issssdi.
..iiiii..
...isi...
...isi...
...isi...
...iii...""",
    "piercing": """
....iiiii
.....iSSi
......iSi
.....isii
....isi.i
.ii.si...
.iisi....
..iii....
...ii....""",
    "breaks": """
.........
.iiii.ii.
.iSSi.iSi
.iSi.iSSi
.iSSi.iSi
.iSi.iSSi
..ii.iSi.
...i.ii..
.........""",
    "severed": """
.x.....x.
.xx...xx.
..xx.xx..
...xxx...
....x....
..iixii..
.i.i.i.i.
.i.i.i.i.
..i...i..""",
    "star": """
....b....
....g....
...gGg...
bggGGGggb
.bgGGGgb.
..gGGGg..
.bgGgGgb.
.bgb.bgb.
.b.....b.""",
    "no_star": """
....S....
....S....
...S.S...
SSSS.SSSS
.S.....S.
..S...S..
.S..S..S.
.S.S.S.S.
.S.....S.""",
    "none": """
.........
.x.....x.
..x...x..
...x.x...
....x....
...x.x...
..x...x..
.x.....x.
.........""",
    "unknown": """
..iiiii..
.ii...ii.
.ii...ii.
.....ii..
....ii...
....ii...
.........
....ii...
....ii...""",
}


def picture(text, colours=COLOURS):
    rows = text.split()
    image = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == image.width, row
        for x, pixel in enumerate(row):
            if pixel != ".":
                image.putpixel((x, y), (*colours[pixel], 255))
    return image


def item(text):
    image = picture(text)
    assert image.size == (16, 16), image.size
    return image


def paper(width, height, spine, random):
    """One page. It darkens towards its edges, and more towards the spine, which is on the right or on the left."""
    y, x = np.mgrid[0:height, 0:width].astype(float)
    # Two sizes of stains, then the grain.
    shade = np.zeros((height, width))
    for size, strength in ((24, 0.10), (9, 0.07)):
        small = Image.fromarray((random.random((height // size + 2, width // size + 2)) * 255).astype(np.uint8))
        shade += np.asarray(small.resize((width, height), Image.BICUBIC)) / 255 * strength
    shade += random.random((height, width)) * 0.05
    edge = np.minimum.reduce([x, y, width - 1 - x, height - 1 - y])
    shade += np.clip(1 - edge / 9, 0, 1) ** 2 * 0.45
    fold = (width - 1 - x) if spine == "right" else x
    shade += np.clip(1 - fold / 16, 0, 1) ** 2 * 0.75
    # Few steps, as in the pictures of the game.
    shade = np.round(np.clip(shade, 0, 1) * 12) / 12
    colours = np.array(PAPER) + (np.array(PAPER_DARK) - np.array(PAPER)) * shade[..., None]
    return Image.fromarray(colours.astype(np.uint8)).convert("RGBA")


def corner(draw, x, y, right, down):
    """A piece of gold on a corner of the cover."""
    for i in range(12):
        ends = (x, y + down * i, x + right * (11 - i), y + down * i)
        draw.line(ends, GOLD if i % 4 else GOLD_DARK)
    draw.line((x, y, x + right * 11, y), GOLD_LIGHT)
    draw.line((x, y, x, y + down * 11), GOLD_LIGHT)
    draw.point((x + right * 3, y + down * 3), GOLD_DARK)


def book(random):
    image = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, WIDTH - 1, HEIGHT - 1), 4, LEATHER, LEATHER_DARK)
    draw.rectangle((2, 2, WIDTH - 3, 2), LEATHER_LIGHT)
    draw.rectangle((WIDTH // 2 - 7, 1, WIDTH // 2 + 6, HEIGHT - 2), LEATHER_DARK)
    for x, y, right, down in ((1, 1, 1, 1), (WIDTH - 2, 1, -1, 1), (1, HEIGHT - 2, 1, -1), (WIDTH - 2, HEIGHT - 2, -1, -1)):
        corner(draw, x, y, right, down)
    # The pages below show at the edges.
    for i in range(3):
        shown = PAPER_DARK if i % 2 else (206, 180, 132)
        draw.rectangle((5 + i, 5 + i, WIDTH - 6 - i, HEIGHT - 5 - i), shown)
    half = WIDTH // 2 - 8
    image.paste(paper(half, HEIGHT - 16, "right", random), (8, 7))
    image.paste(paper(half, HEIGHT - 16, "left", random), (WIDTH // 2, 7))
    draw.line((WIDTH // 2 - 1, 5, WIDTH // 2 - 1, HEIGHT - 6), (120, 92, 58))
    # A thin border with a small lozenge in each corner.
    for left in (12, WIDTH // 2 + 4):
        right, top, bottom = left + half - 9, 11, HEIGHT - 14
        draw.rectangle((left, top, right, bottom), outline=(178, 146, 98))
        for x in (left, right):
            for y in (top, bottom):
                draw.polygon(((x - 2, y), (x, y - 2), (x + 2, y), (x, y + 2)), fill=GOLD_DARK)
                draw.point((x, y), GOLD_LIGHT)
    return image


def frame(random):
    """Where a beast is drawn: a darker picture on the page, in a border of gold."""
    _, _, width, height = FRAME
    y, x = np.mgrid[0:height, 0:width].astype(float)
    far = np.hypot((x - width / 2) / width, (y - height * 0.45) / height) * 1.5 + random.random((height, width)) * 0.05
    far = np.round(np.clip(far, 0, 1) * 10) / 10
    inside, outside = np.array((178, 156, 118)), np.array((74, 58, 46))
    image = Image.fromarray((inside + (outside - inside) * far[..., None]).astype(np.uint8)).convert("RGBA")
    draw = ImageDraw.Draw(image)
    draw.ellipse((width * 0.18, height * 0.74, width * 0.82, height * 0.94), fill=(84, 68, 52))
    draw.rectangle((0, 0, width - 1, height - 1), outline=INK)
    draw.rectangle((1, 1, width - 2, height - 2), outline=GOLD)
    draw.rectangle((2, 2, width - 3, height - 3), outline=GOLD_DARK)
    for cx in (1, width - 2):
        for cy in (1, height - 2):
            draw.rectangle((cx - 1, cy - 1, cx + 1, cy + 1), fill=GOLD_LIGHT, outline=INK)
    return image


def sheet():
    random = np.random.default_rng(7)
    image = Image.new("RGBA", SHEET, (0, 0, 0, 0))
    image.paste(book(random), (0, 0))
    image.paste(frame(random), FRAME[:2])
    for i, mark in enumerate(MARKS.values()):
        drawn = picture(mark)
        assert drawn.size == (9, 9), drawn.size
        image.paste(drawn, (i * 10, MARKS_TOP))
    return image


def lenses():
    """Black around two round views that meet. As high as the window, and twice as wide."""
    width, height = 512, 256
    y, x = np.mgrid[0:height, 0:width] + 0.5
    radius, apart = height * 0.47, height * 0.34
    from_edge = np.minimum(np.hypot(x - width / 2 + apart, y - height / 2), np.hypot(x - width / 2 - apart, y - height / 2)) - radius
    pixels = np.zeros((height, width, 4), np.uint8)
    # A shadow inside, a ring of brass, then nothing to see.
    inside = np.clip(1 + from_edge / 26, 0, 1) ** 2 * 150
    pixels[..., 3] = np.where(from_edge < 0, np.round(inside / 15) * 15, 255)
    pixels[(from_edge >= 0) & (from_edge < 2), :3] = GOLD_DARK
    pixels[(from_edge >= 2) & (from_edge < 6), :3] = (34, 28, 28)
    return Image.fromarray(pixels)


def main():
    textures = Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources/assets/wyverncraft") / "textures"
    item(BOOK_ITEM).save(textures / "item/bestiary.png")
    item(BINOCULARS_ITEM).save(textures / "item/binoculars.png")
    sheet().save(textures / "gui/bestiary.png")
    lenses().save(textures / "gui/binoculars.png")


if __name__ == "__main__":
    main()
