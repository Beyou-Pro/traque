"""Builds the void hammer: a near black block in pieces, held together by the rift that eats it. Needs Pillow and numpy.

Usage: python tools/make_void_hammer.py [assets/wyverncraft folder]
"""
from hammer_parts import ENDS, FLANKS, both, part, shaft, write_hammer
from make_greatsword import assets_folder
from make_void_greatsword import DARK, FITTING, RIFT, VEINS, VEIN_GAP, WRAP, paint

# What is left of the block. The gaps between the pieces go right through.
PIECES = [
    ((4.6, 8, 3.8), (11.2, 12.4, 12.2)), ((5.2, 13.4, 4), (11.8, 18.4, 12)),
    ((-.8, 7.6, 3.2), (3.6, 13.2, 12.8)), ((-.2, 14.2, 3.4), (4, 18.8, 12.6)),
    ((12.2, 8.6, 3.4), (16.4, 14.2, 12.6)), ((12.8, 15.2, 3.8), (16.8, 19, 12.2)),
    ((-2.8, 9.4, 5), (-1.8, 12.4, 11)), ((-2.4, 15, 5.4), (-1.2, 17.4, 10.6)), ((17.4, 10, 5), (18.6, 13, 11)),
    ((6.4, 19.6, 6), (9.4, 21.4, 10)), ((10.6, 20.4, 7), (12, 21.8, 9)), ((3.4, 20, 6.6), (4.8, 21.2, 8.6)),
]
# The rift, seen in the gaps: from, to.
RIFTS = [((3, 9, 5.4), (13, 17.6, 10.6)), ((7, 7.2, 7), (9, 20.4, 9)), ((-1.6, 10, 6.6), (17.6, 12, 9.4)), ((-1.4, 15.4, 6.6), (15, 16.6, 9.4))]


def veined(lo, hi):
    """A piece and its veins, which are drawn at the same place of their own zone."""
    piece = part("piece", lo, hi, DARK)
    veins = part("veins", [v - VEIN_GAP for v in lo], [v + VEIN_GAP for v in hi], VEINS, light=15, only=(*FLANKS, *ENDS))
    across = (VEINS[0] - DARK[0]) / 4
    for side, face in veins["faces"].items():
        left, top, right, bottom = piece["faces"][side]["uv"]
        face["uv"] = [left + across, top, right + across, bottom]
    return [piece, veins]


def hammer():
    out = shaft(FITTING, WRAP, 6, pommel=1.7) + [part("socket", (5.8, 5.4, 5.8), (10.2, 7.4, 10.2), FITTING)] + both("spike", (3.6, 4.8, 6.6), (5.8, 7, 9.4), FITTING)
    for lo, hi in PIECES:
        out += veined(lo, hi)
    return out + [part("rift", lo, hi, RIFT, light=15) for lo, hi in RIFTS]


def main():
    write_hammer(assets_folder(), "void_hammer", paint(), hammer())


if __name__ == "__main__":
    main()
