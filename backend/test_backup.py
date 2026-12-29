import sqlite3
import unittest
from contextlib import closing
from pathlib import Path
from tempfile import TemporaryDirectory
from backup import backup, rotate


class Snapshots(unittest.TestCase):
    def test_live_snapshot_and_retention(self):
        with TemporaryDirectory() as temp:
            source = Path(temp) / 'live.sqlite'
            folder = Path(temp) / 'backups'
            with closing(sqlite3.connect(source)) as live:
                live.executescript("""
                    PRAGMA journal_mode=WAL;
                    CREATE TABLE coaches(name);
                    CREATE TABLE devices(token);
                    CREATE TABLE settings(vault, recovery);
                    CREATE TABLE plans(title);
                    INSERT INTO plans VALUES('Rondo');
                    INSERT INTO settings VALUES('vault', 'old-code');
                    INSERT INTO devices VALUES('active');
                """)
                first = rotate(source, folder, 2)
                with self.assertRaises(FileExistsError):
                    backup(source, first)
                other = folder / 'manual.sqlite'
                other.touch()
                second = rotate(source, folder, 2)
                latest = rotate(source, folder, 2)
                self.assertEqual(set(folder.iterdir()), {other, second, latest})
                self.assertEqual(latest.stat().st_mode & 0o777, 0o600)
                self.assertEqual(live.execute("SELECT * FROM devices").fetchall(), [('active',)])
                with closing(sqlite3.connect(latest)) as restored:
                    self.assertEqual(restored.execute("SELECT * FROM plans").fetchall(), [('Rondo',)])
                    self.assertEqual(restored.execute("SELECT * FROM settings").fetchall(), [('vault', None)])
                    self.assertEqual(restored.execute("SELECT * FROM devices").fetchall(), [])
                with self.assertRaises(sqlite3.Error):
                    rotate(Path(temp) / 'missing', folder, 1)
                self.assertTrue(second.exists() and latest.exists())
