"""Make the main checkout's source tile guide discoverable in a linked worktree."""
import subprocess
from pathlib import Path


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def main():
    checkout = Path(git("rev-parse", "--show-toplevel"))
    primary = Path(git("worktree", "list", "--porcelain").splitlines()[0].removeprefix("worktree "))
    guide = primary / "docs/parity/worktree.md"
    if checkout == primary or not guide.is_file():
        return

    for name in ("AGENTS.md", "CLAUDE.md"):
        destination = checkout / name
        if destination.exists() or destination.is_symlink():
            continue
        # The bridge stays local. A branch with versioned instructions owns the entry point.
        ignored = subprocess.run(["git", "-C", str(checkout), "check-ignore", "-q", "--", name])
        if ignored.returncode == 0:
            try:
                destination.symlink_to(guide)
            except FileExistsError:
                continue


if __name__ == "__main__":
    main()
