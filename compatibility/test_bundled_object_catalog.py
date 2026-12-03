"""Inventory catalogs must resolve on Linux and inside a case-sensitive JAR."""
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class BundledObjectCatalogTests(unittest.TestCase):
    def read_declared_resource(self, reader, expected):
        source = (ROOT / 'src/main/java/com/stardew/craft' / reader).read_text()
        match = re.search(r'"/?(' + re.escape(expected) + r')"', source, re.IGNORECASE)
        self.assertIsNotNone(match, 'Catalog resource declaration missing')
        path = ROOT / 'src/main/resources'
        for part in match.group(1).split('/'):
            self.assertIn(part, [entry.name for entry in path.iterdir()],
                          f'Classpath resource case mismatch: {path / part}')
            path = path / part
        return json.loads(path.read_text())

    def test_catalog_readers_reference_the_exact_shipped_filename(self):
        readers = (
            'data/VanillaObjectCatalog.java',
            'fishpond/service/FishPondQualifiedItemService.java',
            'manager/ArtifactDropService.java',
            'blockentity/DailyStatueBlockEntity.java',
            'npc/runtime/NpcInteractionService.java',
            'npc/runtime/VanillaGiftTasteResolver.java',
        )
        for reader in readers:
            with self.subTest(reader=reader):
                data = self.read_declared_resource(reader, 'data/stardewcraft/npc/vanilla/data/objects.json')
                self.assertIn('128', data, 'Fish catalog is empty or incomplete')
                self.assertIn('720', data, 'Pet gift catalog is incomplete')

    def test_traveling_cart_reads_the_shipped_stock_pool(self):
        data = self.read_declared_resource('shop/TravelingCartStockPool.java',
                                           'data/stardewcraft/night_market/traveling_merchant_boat/stock_pool.json')
        for sheet in ('objects', 'furniture'):
            self.assertTrue(data[sheet]['rows'])


if __name__ == '__main__':
    unittest.main()
