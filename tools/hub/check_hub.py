"""What can be checked about the hub, or about one building, without the game: nothing floats, no leak, everything within reach on foot, light everywhere."""
import math
from collections import deque

SIDES = {"west": (-1, 0, 0), "east": (1, 0, 0), "north": (0, 0, -1), "south": (0, 0, 1)}
AROUND = (*SIDES.values(), (0, 1, 0), (0, -1, 0))
NO_BODY = ("candle", "lily_pad", "ladder", "_banner", "poppy", "dandelion", "cornflower", "carpet")                      # one walks through, or hardly feels it
PARTIAL = ("lantern", "campfire", "stool", "bench", "hunting_board", "forge[", "_fence", "bell", "anvil", "grindstone", "cake", "cauldron", "decorated_pot", "chest", "leaves",
           "arm_wrestling_barrel")                    # not a full cube, light goes through
NEEDS_FLOOR = ("poppy", "dandelion", "cornflower", "carpet", "candle", "campfire", "stool", "bench", "barrel", "cake", "cauldron", "decorated_pot", "chest", "anvil", "smoker", "hay_block", "wyverncraft:forge")
REACH = 3                                             # the game allows more


def plus(p, d):
    return p[0] + d[0], p[1] + d[1], p[2] + d[2]


def check(s, ground, arrival, lookout, jetty=None):
    """Without a jetty, it is a building alone: neither a pond nor land around it."""
    cells, size = s.cells, s.size
    wrong = []

    def tell(title, found):
        print(("ok     " if not found else "WRONG  ") + title + (f": {sorted(found)[:12]}" if found else ""))
        wrong.extend(found)

    def inside(p):
        return all(0 <= a < limit for a, limit in zip(p, size))

    def is_a(p, kinds):
        return any(kind in cells.get(p, "") for kind in kinds)

    def solid(p):
        """Unset cells up to the ground are earth."""
        return p[1] <= ground if p not in cells else not is_a(p, ("water[", *NO_BODY))

    # Floating
    seen, todo = set(), [p for p in cells if p[1] <= ground or p[1] == ground + 1 and solid(plus(p, (0, -1, 0)))]
    while todo:
        p = todo.pop()
        if p not in seen:
            seen.add(p)
            todo += [q for q in (plus(p, d) for d in AROUND) if q in cells and not is_a(q, ("water[",))]
    tell("nothing floats", set(cells) - seen)
    tell("lanterns hold", [p for p, b in cells.items() if "lantern" in b and not solid(plus(p, (0, 1 if "hanging=true" in b else -1, 0)))])
    tell("things have a floor", [p for p in cells if is_a(p, NEEDS_FLOOR) and not solid(plus(p, (0, -1, 0)))])
    tell("banners and ladders have a wall", [p for p, b in cells.items() if ("_banner" in b or "ladder" in b)
                                             and any(f"facing={name}" in b and not solid(plus(p, tuple(-a for a in d))) for name, d in SIDES.items())])
    if jetty:
        tell("the edge is left alone", [p for p in cells if not (2 <= p[0] < size[0] - 2 and 2 <= p[2] < size[2] - 2)])

    # Water
    water = {p for p, b in cells.items() if "water[" in b}
    holds = lambda p: p in water or p in cells and not is_a(p, PARTIAL) and "slab" not in cells[p] and "stairs" not in cells[p]
    if jetty:
        tell("the pond holds", [p for p in water if not all(holds(plus(p, d)) for d in AROUND if d[1] <= 0)])
    clear = [(x, z) for x, y, z in water if y == ground
             and all((x + i, ground - d, z + k) in water and (x + i, ground + 1, z + k) not in cells for i in range(-2, 3) for k in range(-2, 3) for d in (0, 1))]
    if jetty:
        tell("5 x 5 of open water, 2 deep", [] if clear else ["none"])

    # On foot, without a jump: up only by stairs in their direction, or by a slab
    def stands(p):
        if is_a(p, ("ladder",)) or is_a(plus(p, (0, -1, 0)), ("ladder",)) and p not in cells:
            return True
        below = plus(p, (0, -1, 0))
        low = is_a(p, ("slab[type=bottom",)) or "stairs" in cells.get(p, "") and "half=bottom" in cells[p]
        free = lambda q: q not in cells and q[1] > ground or is_a(q, NO_BODY)
        return (low or free(p) and solid(below) and not is_a(below, PARTIAL) and not is_a(below, ("type=bottom", "half=bottom"))) \
            and free(plus(p, (0, 1, 0))) and (not low or free(plus(p, (0, 2, 0))))
    start = (arrival[0], ground + 1, arrival[1])
    if jetty:
        tell("room to arrive, under the sky", [p for p in cells if abs(p[0] - start[0]) <= 2 and abs(p[2] - start[2]) <= 2 and p[1] > ground])
    walked, todo = {start}, deque([start])
    while todo:
        p = todo.popleft()
        here = cells.get(p, "")
        if "ladder" in here:
            above = plus(p, (0, 1, 0))
            if above not in walked and stands(above):
                walked.add(above)
                todo.append(above)
        for name, d in SIDES.items():
            q = plus(p, d)
            options = [q, plus(q, (0, -1, 0))]
            if "stairs" in here and f"facing={name}" in here:
                options = [plus(q, (0, 1, 0)), q]
            for q in options:
                there = cells.get(q, "")
                if q in walked or not inside(q) or not stands(q):
                    continue
                if "stairs" in there and q[1] == p[1] and f"facing={name}" not in there and "stairs" not in here:
                    continue
                if q[1] < p[1] and "stairs" not in there and "stairs" not in here:
                    continue
                walked.add(q)
                todo.append(q)

    def near(at, far=REACH):
        return any(math.dist((p[0] + .5, p[1], p[2] + .5), at) <= far for p in walked)
    for one in s.entities:
        tell(f"in front of {one['nbt']['Role']}", [] if near(one["pos"], 2.6) else [tuple(one["pos"])])
    middle = lambda p: (p[0] + .5, p[1], p[2] + .5)
    tell("seats", [p for p in cells if is_a(p, ("stool", "bench")) and not near(middle(p), 2.4)])
    for p in (p for p in cells if is_a(p, ("arm_wrestling_barrel",))):
        sides = [plus(p, d) in walked for d in SIDES.values()]
        tell(f"both sides of the barrel {p}", [] if all(sides) else [sides])
    tell("the Forge and the board", [p for p in cells if is_a(p, ("wyverncraft:forge", "hunting_board")) and not near(middle(p), 3.5)])
    forges, boards = ([p for p in cells if is_a(p, (kind,))] for kind in ("wyverncraft:forge", "hunting_board"))
    far = min(math.dist(p, q) for p in forges for q in boards)
    tell(f"the Forge is {far:.1f} blocks from the board, 15 at most", [] if far <= 15 else [far])
    tell("the view point", [] if lookout in walked else [lookout])
    if jetty:
        tell("the end of the jetty", [] if jetty in walked else [jetty])

    # Light of the blocks alone
    def source(p):
        b = cells.get(p, "")
        return 15 if "lantern" in b or "campfire" in b else 3 * int(b.split("candles=")[1][0]) if "candles=" in b else 13 if "smoker" in b else 15 if "froglight" in b else 0
    light = {p: source(p) for p in cells if source(p)}
    by_level = {n: [p for p in light if light[p] == n] for n in range(16)}
    for level in range(15, 1, -1):
        for p in by_level[level]:
            if light[p] == level:
                for q in (plus(p, d) for d in AROUND):
                    through = q[1] > ground if q not in cells else is_a(q, (*PARTIAL, *NO_BODY))
                    if inside(q) and through and light.get(q, 0) < level - 1:
                        light[q] = level - 1
                        by_level[level - 1].append(q)
    tell("light where one walks", [p for p in walked if light.get(p, 0) < 1 and (all(2 <= a < 54 for a in (p[0], p[2])) if jetty else plus(p, (0, -1, 0)) in cells) and "stairs" not in cells.get(p, "") and "slab" not in cells.get(p, "")])

    kinds = sorted({b.split("[")[0].removeprefix("minecraft:") for b in cells.values()})
    print(len(cells), "cells,", len(walked), "to walk on, height", max(p[1] for p in cells), "-", len(kinds), "kinds:", ", ".join(kinds))
    return not wrong
