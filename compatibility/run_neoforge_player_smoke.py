#!/usr/bin/env python3
"""Install the project's NeoForge dedicated server and boot its player JAR twice."""
import argparse
import hashlib
from pathlib import Path
import shutil
import subprocess
import tempfile
from urllib.request import urlopen

from run_fabric_release_smoke import verify_server_cycles


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, help="player JAR (defaults to build/libs)")
    parser.add_argument("--installer", type=Path, help="reuse a local NeoForge installer instead of downloading")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    props = dict(line.split("=", 1) for line in (root / "gradle.properties").read_text().splitlines()
                 if "=" in line and not line.startswith("#"))
    version = props["neo_version"]
    jar = args.jar or root / "build/libs" / f"{props['mod_id']}-{props['mod_version']}.jar"
    if not jar.is_file():
        parser.error(f"Build the player JAR first: {jar}")
    reports = root / "build/reports/neoforge-player-smoke"
    reports.mkdir(parents=True, exist_ok=True)
    work = root / "build/work"
    work.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="neoforge-player-", dir=work) as temporary:
        run = Path(temporary)
        installer = args.installer.resolve() if args.installer else run / "installer.jar"
        if not args.installer:
            url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/neoforge-{version}-installer.jar"
            with urlopen(url, timeout=120) as source, installer.open("wb") as target:
                shutil.copyfileobj(source, target)
            with urlopen(url + ".sha256", timeout=30) as source:
                if hashlib.sha256(installer.read_bytes()).hexdigest() != source.read().decode().strip():
                    raise ValueError(f"NeoForge {version} installer checksum mismatch")
        # Use the installed distribution's libraries and its ordinary dedicated-server launch target.
        with (reports / "install.log").open("w") as log:
            subprocess.run(["java", "-jar", str(installer), "--installServer"], cwd=run,
                           stdout=log, stderr=subprocess.STDOUT, timeout=600, check=True)
        launch = f"libraries/net/neoforged/neoforge/{version}/unix_args.txt"
        (run / "mods").mkdir(exist_ok=True)
        shutil.copy2(jar, run / "mods" / jar.name)
        verify_server_cycles("NeoForge", ["java", "-Xmx4G", f"@{launch}", "nogui"], run, run, reports,
                             startup_markers=(f"({props['mod_id']})", "Launching target 'forgeserver'"))


if __name__ == "__main__":
    main()
