"""Export the electric piano's Java-block authoring source."""
import argparse
import base64
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "assets-src/furniture/electric_piano/electric_piano.bbmodel"
BASE = "stardewcraft:decor/common/electric_piano"
EXTENSION = "stardewcraft:block/decor/extensions/electric_piano_extension"


def export(output_root):
    assets = output_root / "assets/stardewcraft"
    source = json.loads(SOURCE.read_text())
    assert source["meta"]["model_format"] == "java_block"

    def write(name, data):
        path = assets / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(data, indent=2) + "\n")

    textures = {}
    for index, texture in enumerate(source["textures"]):
        stem = Path(texture["name"]).stem
        location = f"block/decor/common/{stem}"
        path = assets / f"textures/{location}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(base64.b64decode(texture["source"].split(",", 1)[1]))
        textures["particle" if texture.get("particle") else str(index)] = "stardewcraft:" + location

    elements = []
    width, height = source["resolution"]["width"], source["resolution"]["height"]
    for cube in source["elements"]:
        assert not any(cube.get("rotation", ()))
        faces = {}
        for side, face in cube["faces"].items():
            if face.get("texture") is None:
                continue
            uv = [value * 16 / (height if axis % 2 else width) for axis, value in enumerate(face["uv"])]
            faces[side] = {"uv": uv, "texture": f"#{face['texture']}"}
        elements.append({"from": cube["from"], "to": cube["to"], "faces": faces})

    write("models/decor/common/electric_piano.json", {
        "parent": "minecraft:block/block", "ambientocclusion": False, "textures": textures, "elements": elements
    })
    write("models/block/decor/extensions/electric_piano_extension.json", {
        "parent": "minecraft:block/block", "textures": {"particle": textures["particle"]}, "elements": []
    })
    write("models/item/electric_piano.json", {
        "parent": BASE,
        "display": {
            "gui": {"rotation": [29, -135, 0], "translation": [-2.5, 0, 0], "scale": [.47]*3},
            "ground": {"translation": [-1.8, 3, 0], "scale": [.24]*3},
            "fixed": {"rotation": [0, 180, 0], "translation": [3, 0, 0], "scale": [.42]*3},
            "thirdperson_righthand": {"rotation": [64, -135, 0], "translation": [-1.5, 2, 1], "scale": [.27]*3},
            "thirdperson_lefthand": {"rotation": [64, 135, 0], "translation": [1.5, 2, 1], "scale": [.27]*3},
            "firstperson_righthand": {"rotation": [0, -135, 0], "translation": [-2, 1, 0], "scale": [.33]*3},
            "firstperson_lefthand": {"rotation": [0, 135, 0], "translation": [2, 1, 0], "scale": [.33]*3},
        }
    })
    variants = {}
    for angle, facing in enumerate(("north", "east", "south", "west")):
        variants[f"part=main,facing={facing}"] = {"model": BASE, "y": angle*90}
        variants[f"part=extension,facing={facing}"] = {"model": EXTENSION}
    write("blockstates/electric_piano.json", {"variants": variants})


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output-root", type=Path, default=ROOT / "src/main/resources")
    export(parser.parse_args().output_root)
