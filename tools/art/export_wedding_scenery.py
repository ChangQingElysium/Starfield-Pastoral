"""Export the full-size Blockbench wedding set to vanilla element models."""
import base64
import io
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
MASTERS = ROOT / "assets-src/events/wedding"
RESOURCES = ROOT / "src/main/resources/assets/stardewcraft"


def export(name, scale, particle):
    master = json.loads((MASTERS / f"{name}.bbmodel").read_text())
    texture, = master["textures"]
    width, height = master["resolution"]["width"], master["resolution"]["height"]

    def position(point):
        x, y, z = point
        return [round(8 + x / scale, 6), round(y / scale, 6), round(8 + z / scale, 6)]

    elements = []
    for cube in master["elements"]:
        low, high = position(cube["from"]), position(cube["to"])
        if min(low + high) < -16 or max(low + high) > 32:
            raise ValueError(f"{cube['name']} exceeds vanilla element bounds")
        element = {"name": cube["name"], "from": low, "to": high}
        rotations = [(axis, angle) for axis, angle in zip("xyz", cube["rotation"]) if angle]
        if rotations:
            (axis, angle), = rotations
            if abs(angle) not in (22.5, 45):
                raise ValueError(f"Unsupported element rotation {angle}")
            element["rotation"] = {"origin": position(cube["origin"]), "axis": axis, "angle": angle}
        faces = {}
        for side, face in cube["faces"].items():
            if face["texture"] is None:
                continue
            uv = [round(value * 16 / dimension, 7)
                  for value, dimension in zip(face["uv"], (width, height, width, height))]
            faces[side] = {"texture": "#paint", "uv": uv}
            if face.get("rotation"):
                faces[side]["rotation"] = face["rotation"]
        element["faces"] = faces
        elements.append(element)

    atlas = f"block/event/wedding/{name}"
    model = {"textures": {"paint": f"stardewcraft:{atlas}", "particle": f"stardewcraft:{particle}"},
             "elements": elements}
    model_path = RESOURCES / f"models/event/wedding/{name}.json"
    texture_path = RESOURCES / f"textures/{atlas}.png"
    model_path.parent.mkdir(parents=True, exist_ok=True)
    texture_path.parent.mkdir(parents=True, exist_ok=True)
    model_path.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n")
    atlas_bytes = base64.b64decode(texture["source"].split(",", 1)[1], validate=True)
    texture_path.write_bytes(atlas_bytes)
    if name == "ceremony_flowers":
        # The intact ceramic front is eight texels wide. Extend the glazed foot
        # by one row to give the particle atlas a square, fully opaque sprite.
        body = next(cube for cube in master["elements"] if cube["name"] == "body")
        with Image.open(io.BytesIO(atlas_bytes)) as atlas_image:
            panel = atlas_image.crop(tuple(map(int, body["faces"]["south"]["uv"])))
        patch = Image.new("RGBA", (panel.width, panel.width))
        patch.paste(panel, (0, 0))
        for y in range(panel.height, patch.height):
            patch.paste(panel.crop((0, panel.height - 1, panel.width, panel.height)), (0, y))
        patch.save(RESOURCES / f"textures/{particle}.png")


if __name__ == "__main__":
    export("ceremony_arbor", 4, "block/joja/rework/silver_can_particle")
    export("ceremony_flowers", 1, "block/event/wedding/ceremony_flowers_particle")
