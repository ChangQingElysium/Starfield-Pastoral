"""Export the layout pixels and xTile inputs queried during VolcanoDungeon.GenerateEntities."""
import argparse
import gzip
import re
import struct
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TARGET = ROOT / "src/main/resources/data/stardewcraft/ginger_island/volcano_entity_terrain.bin"
PIXELS = [(255, 255, 255), (0, 0, 0), (0, 0, 255), (0, 255, 0), (255, 0, 0),
          (128, 128, 128), (0, 255, 255), (255, 255, 0)]
LAYERS = ["Back", "Buildings", "Front", "AlwaysFront", "Paths"]


def export(source):
    content = source / "Content"
    maps = content / "Maps/Mines"
    template = ET.parse(maps / "VolcanoTemplate.tmx").find("tileset")
    props = bytearray(int(template.attrib["tilecount"]))
    for tile in template.findall("tile"):
        index = int(tile.attrib["id"])
        for prop in tile.findall("./properties/property"):
            key, value = prop.attrib["name"], prop.attrib["value"]
            if key == "Type":
                props[index] |= {"Stone": 1, "Dirt": 2}[value]
            else:
                # Fail here if a new property affects the static passability simplifications.
                props[index] |= {"Diggable": 4, "Water": 8, "NoFurniture": 16}[key]

    code = (source / "StardewValley.Locations/VolcanoDungeon.cs").read_text()
    stone = re.findall(r'tileSheet\.TileIndexProperties\[(\d+)\]\.Add\("Type", "Stone"\)', code)
    if not stone:
        raise ValueError("GenerateLevel Stone properties missing")
    for index in stone:
        props[int(index)] |= 1
    assert all(props[i] == 1 for i in (1, 2, 3, 17, 18, 19))

    data = bytearray(struct.pack(">H", len(props))) + props
    with Image.open(content / "VolcanoLayouts/Layouts.png") as image:
        atlas = image.convert("RGB")
        columns = atlas.width // 64
        for room in range(58):
            x, z = room % columns * 64, room // columns * 64
            pixels = atlas.crop((x, z, x + 64, z + 64))
            data.extend(PIXELS.index(color) for color in pixels.getdata())

    for size in (3, 4, 8, 16, 32):
        room = ET.parse(maps / f"Volcano_SetPieces_{size}.tmx").getroot()
        width, height = int(room.attrib["width"]), int(room.attrib["height"])
        sheet, = room.findall("tileset")
        # ApplyMapOverride reuses the destination dungeon sheet and its properties.
        assert sheet.get("firstgid") == "1" and sheet.get("name") == template.get("name")
        assert sheet.find("image").get("source") == template.find("image").get("source")
        assert int(sheet.attrib["tilecount"]) <= len(props)
        for animation in sheet.findall("tile/animation/.."):
            assert all(frame.get("tileid") == animation.get("id") for frame in animation.findall("animation/frame"))
        for group in room.findall("objectgroup"):
            assert not group.findall("object") or group.get("name") == "Paths"
        assert {layer.get("name") for layer in room.findall("layer")} == set(LAYERS)
        data.extend(struct.pack(">BBB", size, width, height))
        for layer in room.findall("layer"):
            # Keep source order: the first nonempty layer clears empty layers above it.
            data.append(LAYERS.index(layer.attrib["name"]))
            values = [int(value) for value in layer.find("data").text.split(",")]
            assert len(values) == width * height and max(values) <= len(props)
            data.extend(struct.pack(f">{len(values)}h", *(gid - 1 for gid in values)))
    return gzip.compress(bytes(data), mtime=0)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=ROOT / "源文件")
    parser.add_argument("--output", type=Path, default=TARGET)
    args = parser.parse_args()
    args.output.write_bytes(export(args.source))
