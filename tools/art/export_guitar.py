"""Export the upright blue guitar and its native decoration resources."""
import argparse
import base64
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "assets-src/furniture/guitar/guitar.bbmodel"
BASE = "stardewcraft:decor/common/guitar"
EXTENSION = "stardewcraft:block/decor/extensions/guitar_extension"


def export(output_root):
    assets = output_root / "assets/stardewcraft"
    source = json.loads(SOURCE.read_text())
    assert source["meta"]["model_format"] == "java_block"

    def write_json(path, value):
        file = assets / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(value, indent=2) + "\n")

    textures = {}
    for index, texture in enumerate(source["textures"]):
        stem = Path(texture["name"]).stem
        name = f"block/decor/common/{stem}"
        path = assets / f"textures/{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(base64.b64decode(texture["source"].split(",", 1)[1]))
        textures["particle" if texture.get("particle") else str(index)] = "stardewcraft:" + name

    elements = []
    width, height = source["resolution"]["width"], source["resolution"]["height"]
    for cube in source["elements"]:
        element = {"from": cube["from"], "to": cube["to"], "faces": {}}
        angles = [(axis, angle) for axis, angle in zip("xyz", cube.get("rotation", ())) if angle]
        if angles:
            assert len(angles) == 1 and abs(angles[0][1]) in (22.5, 45)
            axis, angle = angles[0]
            element["rotation"] = {"axis": axis, "angle": angle, "origin": cube["origin"]}
        for side, face in cube["faces"].items():
            if face.get("texture") is None:
                continue
            uv = [value * 16 / (height if index % 2 else width) for index, value in enumerate(face["uv"])]
            element["faces"][side] = {"uv": uv, "texture": f"#{face['texture']}"}
        elements.append(element)

    write_json("models/decor/common/guitar.json", {
        "parent": "minecraft:block/block", "ambientocclusion": False, "textures": textures, "elements": elements
    })
    write_json("models/block/decor/extensions/guitar_extension.json", {
        "parent": "minecraft:block/block", "textures": {"particle": textures["particle"]}, "elements": []
    })
    write_json("models/item/guitar.json", {
        "parent": BASE,
        "display": {
            "gui": {"rotation": [19, -25, 22], "translation": [0, -1.6, 0], "scale": [.58]*3},
            "ground": {"translation": [0, 2, 0], "scale": [.28]*3},
            "fixed": {"rotation": [0, 180, 0], "translation": [0, -2, 0], "scale": [.56]*3},
            "thirdperson_righthand": {"rotation": [0, -90, -20], "translation": [0, 1.6, 1], "scale": [.42]*3},
            "thirdperson_lefthand": {"rotation": [0, 90, 20], "translation": [0, 1.6, 1], "scale": [.42]*3},
            "firstperson_righthand": {"rotation": [0, -45, 9], "translation": [0, 1, 0], "scale": [.45]*3},
            "firstperson_lefthand": {"rotation": [0, 45, -9], "translation": [0, 1, 0], "scale": [.45]*3},
        }
    })
    variants = {}
    for index, facing in enumerate(("north", "east", "south", "west")):
        variants[f"part=main,facing={facing}"] = {"model": BASE, "y": index*90}
        variants[f"part=extension,facing={facing}"] = {"model": EXTENSION}
    write_json("blockstates/guitar.json", {"variants": variants})


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-root", type=Path, default=ROOT / "src/main/resources")
    export(parser.parse_args().output_root)
