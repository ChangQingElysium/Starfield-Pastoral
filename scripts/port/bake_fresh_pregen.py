"""Materialize the upstream installer patches before converting the chunk NBT to 1.20.1."""
import gzip
import hashlib
import struct
from pathlib import Path


def require_sha(data: bytes, expected: str, label: str) -> None:
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"Unexpected {label} in the pregen input")


def bake(directory: Path) -> None:
    town_patch = directory / "sisters_sewing_room.chunk"
    if town_patch.is_file():
        path = directory / "region/r.0.0.mca"
        data = bytearray(path.read_bytes())
        entry, = struct.unpack_from(">I", data, 2 * 32 * 4)
        start, size = (entry >> 8) * 4096, (entry & 255) * 4096
        patch = town_patch.read_bytes()
        require_sha(data[start:start + size], "aeb951875f79c3689aacc8b85bca101d4b84af5c47fe9f4503899ee613e6656b", "sewing room base")
        require_sha(patch, "c8ac53ce875acec857619877f666ac9af8956cf5fd7af79f7ab147d480a41b18", "sewing room patch")
        if start < 8192 or len(patch) != size:
            raise ValueError("Invalid sewing room chunk allocation")
        data[start:start + size] = patch
        path.write_bytes(data)
        town_patch.unlink()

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
    require_sha(data, "6503af8d9ed571c33621ff992ec73b8435fc9738136e9255490023d3d5c2937d", "installed initial island")
    path.write_bytes(data)
    # The current upstream installer only applies the complete initial-island patch.
    for name in ("ginger_initial_island.patch.gz", "east_jungle_fresh.patch.gz",
                 "leo_treehouse_fresh.patch.gz", "volcano_exterior_fresh.patch.gz"):
        (directory / name).unlink(missing_ok=True)
