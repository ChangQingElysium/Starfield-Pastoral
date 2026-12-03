#!/usr/bin/env python3
"""Start the packaged mod in an isolated, installed Forge server, then save and stop it."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time

from verify_runtime_smoke import verify_log


def install(work, java, version):
    name = f"forge-{version}-installer.jar"
    url = f"https://maven.minecraftforge.net/net/minecraftforge/forge/{version}/{name}"
    installer = work / name
    download = ["curl", "--fail", "--silent", "--show-error", "--location", "--retry", "3", "--max-time", "120"]
    subprocess.run([*download, "--output", installer, url], check=True)
    checksum = subprocess.check_output([*download, url + ".sha1"], text=True).split()[0]
    if hashlib.sha1(installer.read_bytes()).hexdigest() != checksum:
        raise ValueError("Forge installer checksum mismatch")
    log = work / "installer-output.log"
    with log.open("w") as output:
        result = subprocess.run([java, "-jar", installer, "--installServer"], cwd=work,
                                timeout=900, stdout=output, stderr=subprocess.STDOUT)
    if result.returncode:
        print("\n".join(log.read_text(errors="replace").splitlines()[-50:]), flush=True)
        result.check_returncode()


def wait_for(process, output, pattern, timeout):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        for line in output:
            if re.search(pattern, line):
                return
        if process.poll() is not None:
            raise RuntimeError(f"Server exited with status {process.returncode} before {pattern}")
        time.sleep(0.25)
    raise TimeoutError(f"Server did not report {pattern}")


def run(work, archive, java, version, libraries):
    if libraries is None:
        install(work, java, version)
    else:
        (work / "libraries").symlink_to(libraries.resolve(), target_is_directory=True)
    relative_args = Path("libraries/net/minecraftforge/forge") / version / "unix_args.txt"
    if not (work / relative_args).is_file():
        raise FileNotFoundError(f"Missing the server launch arguments for Forge {version}")
    (work / "mods").mkdir(exist_ok=True)
    shutil.copy2(archive, work / "mods" / archive.name)
    (work / "eula.txt").write_text("eula=true\n")
    (work / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nview-distance=3\n"
        "simulation-distance=3\nlevel-seed=1\n"
    )
    console = work / "console.log"
    with console.open("w") as stdout, console.open(errors="replace") as output:
        process = subprocess.Popen([java, "-Xms256m", "-Xmx3g", "@" + str(relative_args), "nogui"],
                                   cwd=work, stdin=subprocess.PIPE, stdout=stdout,
                                   stderr=subprocess.STDOUT, text=True)
        try:
            wait_for(process, output, r"Done \([\d.]+s\)!", 360)
            # This command resolves the mod's live dimension from the installed server registry.
            process.stdin.write("execute in stardewcraft:stardew_valley run say PLAYER_JAR_VALLEY_READY\n")
            process.stdin.flush()
            wait_for(process, output, r"\[Server\] PLAYER_JAR_VALLEY_READY", 30)
            time.sleep(5)
            process.stdin.write("stop\n")
            process.stdin.flush()
            if process.wait(timeout=120):
                raise RuntimeError(f"Server exited with status {process.returncode}")
            verify_log((work / "logs/latest.log").read_text(errors="replace"), "dedicated-world")
        except BaseException:
            print("\n".join(console.read_text(errors="replace").splitlines()[-80:]), flush=True)
            raise
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
            process.stdin.close()
    print(f"PASS installed Forge {version} loaded {archive.name}, resolved the valley and saved all dimensions")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path, nargs="?", help="reobfuscated Forge install JAR (defaults to build/libs)")
    parser.add_argument("--libraries", type=Path, help="reuse the libraries directory of a matching Forge server installation")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    props = dict(line.split("=", 1) for line in
                 (root / "gradle.properties").read_text().splitlines()
                 if line.strip() and not line.lstrip().startswith("#") and "=" in line)
    version = f"{props['minecraft_version']}-{props['forge_version']}"
    java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if "JAVA_HOME" in os.environ else "java"
    archive = args.archive or root / "build/libs" / f"{props['mod_id']}-{props['mod_version']}.jar"
    with tempfile.TemporaryDirectory(prefix="stardew-forge-player-") as name:
        run(Path(name), archive.resolve(strict=True), java, version, args.libraries)


if __name__ == "__main__":
    main()
