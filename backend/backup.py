"""Create a private SQLite snapshot and optionally rotate scheduled backups."""
import argparse
from contextlib import closing
from datetime import datetime, timezone
import os
from pathlib import Path
import re
import sqlite3
from tempfile import TemporaryDirectory


def backup(source, destination):
    # Publish only a checked, closed database. A hard link cannot replace an existing file.
    with TemporaryDirectory(dir=destination.parent) as work:
        snapshot = Path(work) / "snapshot.sqlite"
        os.close(os.open(snapshot, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600))
        with closing(sqlite3.connect(source.resolve().as_uri() + "?mode=ro", uri=True)) as live, \
                closing(sqlite3.connect(snapshot)) as copy:
            live.backup(copy)
            copy.execute("PRAGMA journal_mode=DELETE")
            copy.execute("PRAGMA secure_delete=ON")
            tables = {r[0] for r in copy.execute("SELECT name FROM sqlite_master WHERE type='table'")}
            if not {"coaches", "plans"} <= tables:
                raise RuntimeError("Expected a Session XI database")
            for table in ("logins", "devices"):
                if table in tables:
                    copy.execute("DELETE FROM " + table)
            if "settings" in tables:
                copy.execute("UPDATE settings SET recovery=NULL")
            copy.commit()
            if copy.execute("PRAGMA integrity_check").fetchall() != [("ok",)]:
                raise RuntimeError("Snapshot failed integrity check")
            if copy.execute("PRAGMA foreign_key_check").fetchone():
                raise RuntimeError("Snapshot contains broken references")
        os.link(snapshot, destination)


def rotate(source, folder, keep):
    if keep < 1 or folder.resolve() == source.resolve().parent:
        raise ValueError("Use a separate backup folder and retain at least one snapshot")
    folder.mkdir(mode=0o700, parents=True, exist_ok=True)
    if folder.is_symlink() or folder.stat().st_mode & 0o077:
        raise ValueError("Backup directory must be private to its owner")
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    latest = folder / ("session-xi-" + stamp + ".sqlite")
    backup(source, latest)
    previous = sorted(p for p in folder.iterdir() if p != latest
                      and re.fullmatch(r"session-xi-\d{8}T\d{12}Z\.sqlite", p.name)
                      and not p.is_symlink() and p.is_file())
    for old in previous[:max(0, len(previous) + 1 - keep)]:
        old.unlink()
    return latest


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    parser.add_argument("--rotate", type=int, metavar="KEEP", help="Use a private directory and retain KEEP snapshots")
    args = parser.parse_args()
    if args.rotate is None:
        backup(args.source, args.destination)
        result = args.destination
    else:
        result = rotate(args.source, args.destination, args.rotate)
    print("Verified backup", result)
