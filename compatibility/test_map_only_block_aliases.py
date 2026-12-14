"""Map-only block names are registry aliases of the legacy fixture item.

Forge 1.20.1 refuses to start when an alias name is also a registered item
("Object did not get ID it asked for"), so a block that gains a real item must
leave deco/map_only_blocks.json.
"""
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class MapOnlyBlockAliasTests(unittest.TestCase):
    def test_map_only_names_are_not_registered_items(self):
        aliases = set(json.loads((ROOT / 'src/main/resources/data/stardewcraft/deco/map_only_blocks.json').read_text()))
        registered = set()
        for source in (ROOT / 'src/main/java/com/stardew/craft').rglob('*.java'):
            registered.update(re.findall(r'ITEMS\.register\(\s*"([a-z0-9_]+)"', source.read_text(encoding='utf-8')))
        self.assertEqual(set(), aliases & registered, 'Map-only aliases shadow registered items')


if __name__ == '__main__':
    unittest.main()
