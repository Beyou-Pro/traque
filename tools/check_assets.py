"""Checks that the scripts still make the files that are committed, and that the hub and the guilds are sound. Needs Pillow and numpy.

Everything is made in a temporary copy: no file of the project changes. Pictures are compared by their pixels, since
another version of Pillow may compress them in another way.

Usage: python tools/check_assets.py
"""
import gzip
import os
import shutil
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = Path("src/main/resources/assets/wyverncraft")
STRUCTURES = Path("src/main/resources/data/wyverncraft/structure")
# What these write, unlike the others, is not in the assets.
BUILDERS = {"make_hub.py": "hub.nbt", "make_guild.py": "village"}


def content(path):
    if path.suffix == ".png":
        with Image.open(path) as img:
            return img.size, img.convert("RGBA").tobytes()
    if path.suffix == ".nbt":
        return gzip.decompress(path.read_bytes())
    return path.read_bytes().replace(b"\r\n", b"\n")


def main():
    wrong = []
    with tempfile.TemporaryDirectory() as folder:
        copy = Path(folder)
        shutil.copytree(ROOT / ASSETS, copy / ASSETS)
        (copy / STRUCTURES).mkdir(parents=True)

        def run(script):
            args = [str(copy / STRUCTURES / BUILDERS[script.name])] if script.name in BUILDERS else []
            return script, subprocess.run([sys.executable, str(script), *args], cwd=copy, capture_output=True, text=True)

        scripts = [*sorted((ROOT / "tools").glob("make_*.py")), *(ROOT / "tools/hub" / name for name in BUILDERS)]
        with ThreadPoolExecutor(os.cpu_count()) as pool:
            for script, result in pool.map(run, scripts):
                if result.returncode:
                    wrong.append(f"{script.relative_to(ROOT)} failed:\n{result.stdout}{result.stderr}")

        for made in sorted(p for p in copy.rglob("*") if p.is_file()):
            name = made.relative_to(copy)
            if not (ROOT / name).exists():
                wrong.append(f"{name} is made by a script, but not committed")
            elif content(made) != content(ROOT / name):
                wrong.append(f"{name} is not what its script makes")
    print("\n".join(wrong) or f"ok, {len(scripts)} scripts")
    return bool(wrong)


if __name__ == "__main__":
    sys.exit(main())
