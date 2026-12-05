#!/usr/bin/env python3
"""Identify maintained GameTest code and fixtures at the player JAR boundary."""
import argparse
from pathlib import Path
import re
from zipfile import ZipFile


# The same empty-room fixtures live in the 1.20 structures/ and 1.21 structure/ directories.
# Require both a test-owned namespace and a reviewed template name. Keep gameplay schematics.
FIXTURES = set("""
arena asset_test avenue construction_site dog_house_test effective_home empty fern flight_room
hospital_room house_details ice_cream_test large_empty machine_test plant plaza_test ring_utilities
couch_room roof_templates screen suspension tire_test vehicle_test ventilator_test
""".split())
# A Javadoc reference or a Java string describing an annotation does not own a test.
JAVA_NONCODE = re.compile(r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/')
ANNOTATION = re.compile(r"@(?:[\w$]+\.)*GameTest(?:Holder|Generator)?\b")
NAMESPACE = re.compile(r'(?:@(?:[\w.]+\.)?GameTestHolder\s*\(\s*(?:value\s*=\s*)?'
                       r'|templateNamespace\s*=\s*)"(stardewcraft_[a-z0-9_]+)"')
CLASS_REFERENCE = re.compile(rb"com/stardew/craft/[\w$/]+|com\.stardew\.craft\.[\w.$]+")
MAIN_CLASS = "com/stardew/craft/StardewCraft"


def test_content(root):
    classes, namespaces = set(), set()
    for source in (root / "src/main/java", root / "src/port/java"):
        for path in source.rglob("*.java"):
            text = path.read_text(encoding="utf-8")
            # Some holders delegate to unannotated test classes and a shared assertion helper.
            helper = (path.stem.endswith(("GameTest", "GameTests")) or path.stem == "CropSelectionAssertions")
            if "GameTest" not in text:
                continue
            code = JAVA_NONCODE.sub(" ", text)
            if not ANNOTATION.search(code) and not (helper and re.search(r"\bGameTestHelper\b", code)):
                continue
            classes.add(path.relative_to(source).with_suffix("").as_posix())
            namespaces.update(NAMESPACE.findall(text))
    if not classes or not namespaces:
        raise ValueError(f"No GameTest classes or namespaces under {root}")
    resources = set()
    for data in (root / "src/main/resources/data", root / "src/port/resources/data"):
        for path in data.glob("*/*/*.nbt"):
            namespace, directory, name = path.relative_to(data).parts
            if directory not in ("structure", "structures"):
                continue
            # Earlier fixtures also use the mod's default namespace.
            if (namespace in namespaces and path.stem in FIXTURES
                    or namespace == "stardewcraft" and name == "ring_utilities.nbt"):
                resources.add("data/" + path.relative_to(data).as_posix())
    if not resources:
        raise ValueError(f"No GameTest fixtures under {root}")
    return classes, resources


def check_jar(jar, classes, resources, extra_prefixes):
    def removed(name):
        return name.partition("$")[0] in classes or name.startswith(extra_prefixes)

    with ZipFile(jar) as archive:
        entries = set(archive.namelist())
        if MAIN_CLASS + ".class" not in entries:
            raise ValueError(f"{jar} is missing the production mod entry point")
        violations = sorted(entries & resources)
        for entry in sorted(entries):
            if not entry.endswith(".class"):
                continue
            if removed(entry[:-6]):
                violations.append(entry)
                continue
            if not entry.startswith("com/stardew/craft/"):
                continue
            for raw in set(CLASS_REFERENCE.findall(archive.read(entry))):
                reference = raw.decode("ascii").replace(".", "/")
                if removed(reference):
                    violations.append(f"{entry} refers to {reference}")
        if violations:
            raise ValueError(f"{len(violations)} test entries or references in {jar}:\n"
                             + "\n".join(violations[:20]))
    print(f"Checked {jar.name}: {len(classes)} test class families and {len(resources)} fixtures excluded")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, required=True)
    action = parser.add_mutually_exclusive_group(required=True)
    action.add_argument("--inventory", type=Path, help="write Ant exclude patterns, one per line")
    action.add_argument("--check", type=Path, help="inspect the built player JAR")
    parser.add_argument("--exclude-prefix", action="append", default=[],
                        help="also reject loader-specific classes and references under this internal name")
    args = parser.parse_args()
    classes, resources = test_content(args.root)
    if args.inventory:
        patterns = resources | {name + suffix for name in classes for suffix in (".class", "$*.class")}
        args.inventory.parent.mkdir(parents=True, exist_ok=True)
        args.inventory.write_text("\n".join(sorted(patterns)) + "\n", encoding="utf-8")
    else:
        check_jar(args.check, classes, resources, tuple(args.exclude_prefix))


if __name__ == "__main__":
    main()
