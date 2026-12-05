"""Materialize the upstream installer patches before converting the chunk NBT to 1.20.1."""
import gzip
import hashlib
import struct
from pathlib import Path


def require_sha(data: bytes, expected: str, label: str) -> None:
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"Unexpected {label} in the pregen input")


def bake_chunk(directory, name, region, x, z, before, after):
    patch_path = directory / name
    if not patch_path.is_file():
        return
    path = directory / "region" / region
    data = bytearray(path.read_bytes())
    entry, = struct.unpack_from(">I", data, 4 * ((x & 31) + 32 * (z & 31)))
    start, size = (entry >> 8) * 4096, (entry & 255) * 4096
    patch = patch_path.read_bytes()
    if start < 8192 or len(patch) != size or start + size > len(data):
        raise ValueError(f"Invalid chunk allocation for {name}")
    require_sha(data[start:start + size], before, name + " base")
    require_sha(patch, after, name + " patch")
    data[start:start + size] = patch
    path.write_bytes(data)
    patch_path.unlink()


def bake(directory: Path) -> None:
    bake_chunk(directory, "sisters_sewing_room.chunk", "r.0.0.mca", 0, 2,
               "aeb951875f79c3689aacc8b85bca101d4b84af5c47fe9f4503899ee613e6656b",
               "c8ac53ce875acec857619877f666ac9af8956cf5fd7af79f7ab147d480a41b18")
    bake_chunk(directory, "pierre_checkout.chunk", "r.0.-1.mca", 1, -2,
               "2c871bc46b2fd2646edd9666007a2bda9d247c37319974fcec55706a436b7a4b",
               "8a23882c9a63afb2e3a9f8c3fa294df265af2364dfc09e6cc4323775d1d60609")

    island_patch = directory / "ginger_initial_island.patch.gz"
    if not island_patch.is_file():
        return
    path = directory / "region/r.0.3.mca"
    data = bytearray(path.read_bytes())
    require_sha(data, "7f30ae1348d44f38eafda09e22bb757d3ab0423c242f1f2cbb401518c9379d72", "initial island base")
    with gzip.open(island_patch, "rb") as source:
        length, count = struct.unpack(">II", source.read(8))
        if length != 4296704 or count != 125:
            raise ValueError("Unexpected initial island patch header")
        data = (data + bytearray(max(0, length - len(data))))[:length]
        for _ in range(count):
            index, entry = struct.unpack(">II", source.read(8))
            offset, size = (entry >> 8) * 4096, (entry & 255) * 4096
            if index >= 4096 or index % 4 or offset < 8192 or not size or offset + size > length:
                raise ValueError("Invalid island patch record")
            chunk = source.read(size)
            if len(chunk) != size:
                raise ValueError("Truncated island patch")
            struct.pack_into(">I", data, index, entry)
            data[offset:offset + size] = chunk
        if source.read(1):
            raise ValueError("Trailing initial island patch data")
    installed_hash = {
        "f405b0bac42e915fbf2f5fa919293465d55810a39bb0c796f5550dc7bee43d75":
            "6503af8d9ed571c33621ff992ec73b8435fc9738136e9255490023d3d5c2937d",
        "4be0ea5402c4ecb2550f30bdf739dd0d8c6e0ac7d0d091ccc1a63d5d40fef0eb":
            "87824174da85c1f1102ac2ff23e370b7aee007a120702eba242ace26e92603a9",
    }[hashlib.sha256(island_patch.read_bytes()).hexdigest()]
    require_sha(data, installed_hash, "installed initial island")
    path.write_bytes(data)
    # The current upstream installer only applies the complete initial-island patch.
    for name in ("ginger_initial_island.patch.gz", "east_jungle_fresh.patch.gz",
                 "leo_treehouse_fresh.patch.gz", "volcano_exterior_fresh.patch.gz"):
        (directory / name).unlink(missing_ok=True)
