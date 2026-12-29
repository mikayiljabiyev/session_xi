"""Take a verified SQLite snapshot without retaining active browser sessions."""
import argparse
import os
from pathlib import Path
import sqlite3
from contextlib import closing

def backup(source, destination):
    with closing(sqlite3.connect(source.resolve().as_uri() + "?mode=ro", uri=True)) as live:
        # Exclusive creation avoids replacing any previous backup.
        os.close(os.open(destination, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600))
        with closing(sqlite3.connect(destination)) as copy:
            live.backup(copy)
            copy.execute("PRAGMA secure_delete=ON")
            tables = {row[0] for row in copy.execute("SELECT name FROM sqlite_master WHERE type='table'")}
            for table in ("logins", "devices"):
                if table in tables:
                    copy.execute("DELETE FROM " + table)
            copy.commit()
            if copy.execute("PRAGMA integrity_check").fetchall() != [("ok",)]:
                raise RuntimeError("Snapshot failed integrity check")

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("destination", type=Path)
    args = parser.parse_args()
    backup(args.source, args.destination)
    print("Verified backup", args.destination)
