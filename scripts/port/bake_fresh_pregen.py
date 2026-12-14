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
    # Same chunks and order as StardewValleyPrebuiltRegionInstaller on main.
    bake_chunk(directory, "town_kennel.chunk", "r.0.0.mca", 2, 0,
               "c29014e3bb3b928a52c8b97ae8277b668c3d0dfd03d558712afce3fa29169ff9",
               "e485cce59f265cffebd55e27a07e771ec17b4b0e61ba69a9454f6890948743e0")
    bake_chunk(directory, "sisters_sewing_room.chunk", "r.0.0.mca", 0, 2,
               "aeb951875f79c3689aacc8b85bca101d4b84af5c47fe9f4503899ee613e6656b",
               "c8ac53ce875acec857619877f666ac9af8956cf5fd7af79f7ab147d480a41b18")
    bake_chunk(directory, "mayor_pickup_3_1.chunk", "r.0.0.mca", 3, 1,
               "000f477190d8a09da3db51fc8c7fc62affe064d10e2a79de22bc36c35683e3e8",
               "658598819dd6deb3814813142b599880c978e1dfdaeeed9f4ab3218e7e28c064")
    bake_chunk(directory, "mayor_pickup_4_1.chunk", "r.0.0.mca", 4, 1,
               "112a6103dd825905f5b002aedb5551de4a0fb535bd97139eb6e4437a4552adc7",
               "14a24cff9b8bf507b9f9e12190901d0c38a27d9fa1fb436da395d0c2eb6d55f7")
    bake_chunk(directory, "mayor_pickup_3_2.chunk", "r.0.0.mca", 3, 2,
               "16351925bcaddbf1f5630191d257006928d61ee409dc0c1fc6e5c7523ba0804d",
               "3281d1a1c8a52e98e22c72741c22886e8402937ab6016296cb6503840510c13e")
    bake_chunk(directory, "mayor_pickup_4_2.chunk", "r.0.0.mca", 4, 2,
               "aca10098bbeca94a5945a079d9396205bd6ecdf25a1a5e944476b7a5d772684d",
               "0aca78a118ce385552eb400320841e60b38e3d965b8fc536a4e1a26169c3eae3")
    bake_chunk(directory, "bus_stop_-15_-12.chunk", "r.-1.-1.mca", -15, -12,
               "568f961092fdb9de299805361e299250ebf6ebcdf23e39847a9303773dca8de8",
               "712faea4b37536fd11a29fb21aa3ad867d812ad39322be841a24464be506337f")
    bake_chunk(directory, "bus_stop_-14_-12.chunk", "r.-1.-1.mca", -14, -12,
               "7efb069bf22efc90c4eeb5338f7650b152ff4c5b16e46fd26d7d81ae83251a1f",
               "7d7a71f7bf04dfb1a9878914a0e927bcb9c52d898969d8fa2f64df2de76b55de")
    bake_chunk(directory, "bus_stop_-5_-5.chunk", "r.-1.-1.mca", -5, -5,
               "4e6d80a496ce51a413156fd2be85c331504b184346308b9086f7460d96e4c22b",
               "3adec67fd92858bf7754c45dfcd7f33b39e46d701663be8daacd5919a874e8dd")
    bake_chunk(directory, "bus_stop_-4_-5.chunk", "r.-1.-1.mca", -4, -5,
               "fec26dc29e1aed2ab347c11cc7ee2e55255b04f9092e3c66d63c35911a4e9dd4",
               "ec8a021b218b860ad2d69cdf56ac977bb4067c43fcd57259d68fa12d27fe2bda")
    bake_chunk(directory, "bus_stop_-5_-4.chunk", "r.-1.-1.mca", -5, -4,
               "7838cb936c919e944248782787d81430bc476de51108c7ae5ddbd43751b150b3",
               "5be419137742db054b7acf81f570c5c251bacd2b59169d0ed4641ba312ba6bac")
    bake_chunk(directory, "bus_stop_-4_-4.chunk", "r.-1.-1.mca", -4, -4,
               "77b28ea5ae6813112784917bbe755648e777b13db4d67df0e8896e5136e3311a",
               "425b7924bb3669fa36c78981253890cbdbae72d1c5e351e107df15a03348e490")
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
