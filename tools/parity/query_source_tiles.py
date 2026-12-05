"""Look up Stardew 1.6 TMX cells and reviewed StardewCraft visual correspondences."""
import argparse
import json
import sqlite3
import xml.etree.ElementTree as ET
from bisect import bisect_right
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "源文件/Content"
MAPS = CONTENT / "Maps"
CATALOG = ROOT / "src/main/resources/data/stardewcraft/source_tiles/catalog.json"
from source_tile_providers import load_objects

CONTROL_LAYERS = {"Paths", "Set-Up", "MainEvent", "Main-Event"}
ID_MASK = 0x0FFFFFFF  # Tiled reserves the top four bits for transforms.


def sheet_name(file, ts):
    source = ts.find("image").get("source").replace(chr(92), "/")
    return (file.parent / source).resolve().relative_to(CONTENT).as_posix().removesuffix(".png")


def properties(node):
    return {p.get("name"): p.get("value", p.text) for p in node.findall("properties/property")}


def read_map(file, name, patterns, wanted, at):
    root = ET.parse(file).getroot()
    if at is not None and not (0 <= at[0] < int(root.get("width")) and 0 <= at[1] < int(root.get("height"))):
        raise ValueError(f"{name}: cell {at} is outside the map")
    sheets = []
    for ts in root.findall("tileset"):
        img = ts.find("image")
        if img is None:
            raise ValueError(f"{name}: tileset without an embedded image descriptor")
        sheet = sheet_name(file, ts)
        sheets.append((int(ts.get("firstgid")), sheet, ts))
    sheets.sort(key=lambda s: s[0])
    # For a reverse lookup we only need cells of tiles which actually participate in a pattern.
    firsts = [s[0] for s in sheets]
    relevant = {(p["sheet"], n) for _, p in patterns for part in p["parts"] for n in part["tiles"]}
    if wanted:
        relevant.add(wanted)
    gids = {base + n for base, sheet, _ in sheets for s, n in relevant if s == sheet}
    if not gids and at is None:
        return [], [], []
    used = defaultdict(list)
    anchors = defaultdict(set)
    definitions = {}
    raw_cells = []
    exact = []
    for layer in root.iter("layer"):
        data = layer.find("data")
        if data is None or data.get("encoding") != "csv" or data.get("compression"):
            raise ValueError(f"{name}: unsupported TMX layer encoding")
        if any(float(layer.get(k, 0)) for k in ("offsetx", "offsety", "x", "y")):
            raise ValueError(f"{name}: layer origin requires conversion")
        w = int(layer.get("width"))
        lname = layer.get("name")
        for idx, value in enumerate(map(int, data.text.split(","))):
            gid = value & ID_MASK
            pos = idx % w, idx // w
            if not gid or (gid not in gids and pos != at):
                continue
            slot = bisect_right(firsts, gid) - 1
            if slot < 0:
                raise ValueError(f"{name}: undefined GID {gid}")
            base, sheet, ts = sheets[slot]
            tile = gid - base
            if gid not in definitions:
                td = ts.find(f"tile[@id='{tile}']")
                animation = [] if td is None else [(int(f.get("tileid")), int(f.get("duration")))
                                                    for f in td.findall("animation/frame")]
                definitions[gid] = (animation, properties(td) if td is not None else {})
            animation, props = definitions[gid]
            row = dict(map=name, layer=lname, x=pos[0], y=pos[1], sheet=sheet, tile=tile,
                       transform=value ^ gid)
            if animation:
                row["animation_ms"] = animation
            if props:
                row["tile_properties"] = props
            if pos == at or (sheet, tile) == wanted:
                raw_cells.append(row)
            used[pos].append(row)
            anchors[(sheet, tile)].add(pos)
    matches = []
    for key, p in patterns:
        parts = p["parts"]
        origin = parts[0]
        origins = set().union(*(anchors[(p["sheet"], n)] for n in origin["tiles"]))
        if "anchors" in p:
            origins.intersection_update(map(tuple, p["anchors"]))
        for x, y in sorted(origins, key=lambda xy:(xy[1],xy[0])):
            if at and not any((x+t["dx"], y+t["dy"]) == at for t in parts):
                continue
            pieces = []
            for part in parts:
                pos = x+part["dx"], y+part["dy"]
                layers = part.get("layers", p.get("layers"))
                hits = [r for r in used.get(pos, ()) if r["sheet"] == p["sheet"]
                        and r["tile"] in part["tiles"] and r["transform"] == 0
                        and (r["layer"] in layers if layers else r["layer"] not in CONTROL_LAYERS)]
                if not hits:
                    break
                pieces.extend(hits)
            else:
                if wanted and not any((r["sheet"], r["tile"]) == wanted for r in pieces):
                    continue
                # A one-cell marker in Setup and MainEvent represents two actor placements.
                groups = [[row] for row in pieces] if len(parts) == 1 else [pieces]
                for group in groups:
                    matches.append(dict(object=key, map=name, anchor=[x,y], cells=group))
    if at:
        px, py = at[0]*int(root.get("tilewidth")), at[1]*int(root.get("tileheight"))
        for group in root.iter("objectgroup"):
            for obj in group.findall("object[@name='TileData']"):
                if (float(obj.get("x")),float(obj.get("y"))) == (px,py):
                    exact.append(dict(group=group.get("name"), properties=properties(obj)))
    return raw_cells, matches, exact


def audit_source(tiles, maps, summary):
    """Read the evidence for these source tiles without modifying the generated index."""
    path = ROOT / "docs/parity/data/map-assets.sqlite"
    if not path.is_file():
        raise SystemExit(f"Missing local asset audit: {path}")
    with sqlite3.connect(path.as_uri() + "?mode=ro", uri=True) as db:
        db.row_factory = sqlite3.Row
        result = []
        for sheet, tile in sorted(tiles):
            params = [sheet, tile]
            where = "sheet=? AND tile=?"
            if maps:
                where += " AND map IN (" + ",".join("?" for _ in maps) + ")"
                params.extend(maps)
            states = db.execute("SELECT status,sum(uses) AS cells,sum(reviewed) AS reviewed FROM review WHERE "
                                + where + " GROUP BY status ORDER BY status", params)
            row = {"sheet": sheet, "tile": tile, "statuses": [dict(r) for r in states]}
            if not summary:
                row["texture_candidates"] = [dict(r) for r in db.execute(
                    "SELECT asset,u,v FROM pixel_matches WHERE sheet=? AND tile=? ORDER BY asset", (sheet,tile))]
                row["mine_floor_samples"] = [dict(r) for r in db.execute(
                    "SELECT state,sum(cells) AS samples FROM mine_ground WHERE " + where
                    + " GROUP BY state ORDER BY samples DESC", params)]
            result.append(row)
    return result


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    mode = ap.add_mutually_exclusive_group(required=True)
    mode.add_argument("--source", help="source asset and local tile number, e.g. Maps/Festivals:590")
    mode.add_argument("--target", help="catalog key, original qualified ID, MC ID or project path")
    mode.add_argument("--at", nargs=3, metavar=("MAP","X","Y"), help="inspect the layers of a map cell")
    ap.add_argument("--map", action="append", dest="maps", help="limit reverse lookup to specified map(s)")
    ap.add_argument("--summary", action="store_true", help="omit individual cells and show counts per map")
    ap.add_argument("--catalog-only", action="store_true",
                    help="look up recorded rules without reading original maps, audit files or model sources")
    ap.add_argument("--audit", action="store_true", help="include local evidence, candidate textures and mine materials")
    args = ap.parse_args()
    if args.catalog_only and (args.at or args.audit):
        ap.error("--catalog-only supports --target and --source without --audit")
    objects = load_objects(CATALOG)
    if args.target:
        objects = {k:v for k,v in objects.items() if args.target in
                   [k,v["target"]["path"],*v["target"].get("ids",[]),*v.get("original_ids",[])]}
        if not objects:
            ap.error("target has no reviewed mapping")
    wanted = at = None
    try:
        if args.source:
            s, n = args.source.rsplit(":",1)
            wanted = (s,int(n))
            if not s or wanted[1] < 0:
                raise ValueError
        if args.at:
            at = int(args.at[1]), int(args.at[2])
    except ValueError:
        ap.error("invalid source tile or cell coordinates")
    if args.catalog_only:
        selected = {}
        for key, obj in objects.items():
            patterns = [p for p in obj["patterns"]
                        if (not args.maps or not p.get("maps") or set(p["maps"]).intersection(args.maps))
                        and (not wanted or (p["sheet"] == wanted[0]
                             and any(wanted[1] in part["tiles"] for part in p["parts"])))]
            if patterns:
                selected[key] = {**obj, "patterns": patterns}
            elif args.target and obj.get("sprite_regions"):
                regions = [r for r in obj["sprite_regions"] if not args.maps or r["map"] in args.maps]
                if regions:
                    selected[key] = {**obj, "patterns": [], "sprite_regions": regions}
        print(json.dumps({"objects": selected}, ensure_ascii=False, indent=2))
        return
    for key, obj in objects.items():
        if any((p["parts"][0]["dx"], p["parts"][0]["dy"]) != (0,0) for p in obj["patterns"]):
            ap.error(f"{key}: first part must be the anchor")
    if args.at and args.maps:
        ap.error("--at already specifies the map")
    files = {f.relative_to(MAPS).with_suffix("").as_posix(): f for f in MAPS.rglob("*.tmx")}
    if not files:
        ap.error(f"original maps unavailable at {MAPS}")
    counts = {}
    cells, matches, actions = [], [], []
    for name in sorted(set(args.maps or ([args.at[0]] if args.at else files))):
        if name not in files:
            ap.error(f"unknown map {name}")
        patterns = [(k,p) for k,o in objects.items() for p in o["patterns"]
                    if ("maps" not in p or name in p["maps"])
                    and (not wanted or (p["sheet"] == wanted[0] and
                         any(wanted[1] in t["tiles"] for t in p["parts"])))]
        if not patterns and not (at or wanted):
            continue
        raw, found, props = read_map(files[name], name, patterns, wanted, at)
        if raw or found or props:
            count = len(raw) if at or wanted else len({
                (r["x"], r["y"], r["layer"]) for m in found for r in m["cells"]
            })
            counts[name] = {"source_cells": count, "matched_instances": len(found)}
        cells.extend(raw)
        matches.extend(found)
        actions.extend(props)
    matched_keys = {m["object"] for m in matches}
    targets = {k: o["target"] for k, o in objects.items() if k in matched_keys}
    absent_paths = {k: target["path"] for k, target in targets.items() if not (ROOT / target["path"]).exists()}
    result = dict(maps=counts, targets=targets)
    if absent_paths:
        result["unavailable_local_paths"] = absent_paths
    if args.audit:
        tiles = {wanted} if wanted else {(r["sheet"], r["tile"]) for r in cells}
        if args.target:
            tiles.update((r["sheet"],r["tile"]) for m in matches for r in m["cells"])
        result["audit"] = audit_source(tiles, [args.at[0]] if at else args.maps, args.summary)
    if not args.summary:
        result.update(cells=cells, instances=matches, map_object_properties=actions)
    print(json.dumps(result,ensure_ascii=False,indent=2))


if __name__ == "__main__":
    main()
