"""Builds with blocks, and writes what it built as a structure file (.nbt) that Minecraft can load. No dependency.

x goes east, y up, z south. A block is written like in a command: "minecraft:oak_stairs[facing=east,half=bottom]"; "minecraft:" may be left out.
"""
import gzip
import struct

DATA_VERSION = 3955  # Minecraft 1.21.1
AIR = "minecraft:air"


def full_name(block):
    return block if ":" in block.split("[")[0] else "minecraft:" + block


class Structure:
    """Cells that were never set keep whatever the world has there. Set them to "air" to clear it."""

    def __init__(self, width, height, depth):
        self.size = (width, height, depth)
        self.cells = {}
        self.data = {}
        self.entities = []

    def summon(self, x, y, z, yaw, entity, **data):
        """`x`, `y`, `z`: where its feet are, 0.5 being the middle of a block. yaw: 0 looks south, 90 west, 180 north, -90 east."""
        data = {"id": entity, "Rotation": [Float(yaw), Float(0)], **data}
        self.entities.append({"pos": [float(x), float(y), float(z)], "blockPos": [int(x), int(y), int(z)], "nbt": data})

    def set(self, x, y, z, block, data=None):
        """`data`: what the block entity holds, a dict without x, y, z. It needs its "id"."""
        if not all(0 <= value < limit for value, limit in zip((x, y, z), self.size)):
            raise ValueError(f"{(x, y, z)} is out of {self.size}")
        self.cells[x, y, z] = full_name(block)
        self.data.pop((x, y, z), None)
        if data:
            self.data[x, y, z] = data

    def get(self, x, y, z):
        return self.cells.get((x, y, z))

    def unset(self, x, y, z):
        self.cells.pop((x, y, z), None)
        self.data.pop((x, y, z), None)

    def fill(self, x1, y1, z1, x2, y2, z2, block):
        """`block`: a name, or a function of (x, y, z) that returns a name, or None to leave the cell alone."""
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    name = block(x, y, z) if callable(block) else block
                    if name:
                        self.set(x, y, z, name)

    def walls(self, x1, y1, z1, x2, y2, z2, block):
        """The four sides of a box, without its floor and ceiling."""
        for a, b, c, d in ((x1, z1, x2, z1), (x1, z2, x2, z2), (x1, z1, x1, z2), (x2, z1, x2, z2)):
            self.fill(a, y1, b, c, y2, d, block)

    def write(self, path):
        palette = {}
        blocks = []
        for (x, y, z), name in sorted(self.cells.items(), key=lambda cell: (cell[0][1], cell[0][2], cell[0][0])):
            entry = {"pos": [x, y, z], "state": palette.setdefault(name, len(palette))}
            if (x, y, z) in self.data:
                entry["nbt"] = self.data[x, y, z]
            blocks.append(entry)
        root = {"DataVersion": DATA_VERSION, "size": list(self.size), "palette": [state(name) for name in palette], "blocks": blocks, "entities": self.entities}
        # No date in the header: the same build always gives the same file.
        with open(path, "wb") as file, gzip.GzipFile(filename="", mode="wb", fileobj=file, mtime=0) as packed:
            packed.write(b"\x0a" + text("") + payload(root))


def state(name):
    if "[" not in name:
        return {"Name": name}
    name, rest = name.rstrip("]").split("[")
    return {"Name": name, "Properties": dict(pair.strip().split("=") for pair in rest.split(","))}


def text(value):
    value = value.encode()
    return struct.pack(">H", len(value)) + value


class Float(float):
    """Written on 4 bytes. Any other number with a comma takes 8."""


def tag(value):
    if isinstance(value, bool):
        return 1
    return {int: 3, Float: 5, float: 6, str: 8, list: 9, dict: 10}[type(value)]


def payload(value):
    kind = tag(value)
    if kind == 1:
        return struct.pack(">b", value)
    if kind == 3:
        return struct.pack(">i", value)
    if kind == 5:
        return struct.pack(">f", value)
    if kind == 6:
        return struct.pack(">d", value)
    if kind == 8:
        return text(value)
    if kind == 9:
        return struct.pack(">bi", tag(value[0]) if value else 0, len(value)) + b"".join(map(payload, value))
    return b"".join(bytes([tag(item)]) + text(key) + payload(item) for key, item in value.items()) + b"\0"
