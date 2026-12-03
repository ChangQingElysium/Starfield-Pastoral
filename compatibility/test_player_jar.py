"""Exercise the shared player artifact boundary, including 1.20's extra port source set."""
from pathlib import Path
import sys
import tempfile
import unittest
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts/port"))
from player_jar import MAIN_CLASS, check_jar, test_content as identify_test_content


class PlayerJarTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        self.holder = "com/stardew/craft/OddlyNamedFixture"
        self.fixture = "data/stardewcraft_testroom/structures/empty.nbt"
        self.put(f"src/port/java/{self.holder}.java",
                 '@GameTestHolder("stardewcraft_testroom") class OddlyNamedFixture {}')
        self.put("src/main/java/com/stardew/craft/Player.java",
                 '/** Explains @GameTestHolder. */ class Player { String hint = "@GameTest"; }')
        self.put("src/port/resources/" + self.fixture, "test")
        self.put("src/port/resources/data/stardewcraft_testroom/structures/real_home.nbt", "gameplay")
        self.put("src/main/resources/data/stardewcraft_farm/structure/empty.nbt", "gameplay")
        self.classes, self.resources = identify_test_content(self.root)

    def put(self, path, content):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(content)

    def test_only_declared_test_code_and_known_fixtures_are_selected(self):
        self.assertEqual(self.classes, {self.holder})
        self.assertEqual(self.resources, {self.fixture})

    def test_player_jar_rejects_nested_tests_resources_and_retained_references(self):
        for entry, bytecode, prefix in [
                (self.holder + "$1.class", b"", ()),
                (self.fixture, b"", ()),
                ("com/stardew/craft/Caller.class", ("(L" + self.holder + "$Callback;)V").encode(), ()),
                ("com/stardew/craft/Caller.class", b"com.stardew.craft.port.GameHarness", ("com/stardew/craft/port/",))]:
            with self.subTest(entry=entry, references=bytecode):
                jar = self.root / "player.jar"
                with ZipFile(jar, "w") as target:
                    target.writestr(MAIN_CLASS + ".class", b"")
                    target.writestr(entry, bytecode)
                with self.assertRaisesRegex(ValueError, "test entries or references"):
                    check_jar(jar, self.classes, self.resources, prefix)
