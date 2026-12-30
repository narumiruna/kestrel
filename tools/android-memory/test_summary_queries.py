"""Exercise the two DAO SQL projections with synthetic rows in process memory."""
from pathlib import Path
import sqlite3
import unittest

from fixtures import items


DAO = Path(__file__).resolve().parents[2] / "apps/android/src/main/java/dev/narumi/kestrel/core/library/db/LibraryDao.kt"


def query(name):
    before = DAO.read_text().split("abstract fun " + name + "(")[0]
    return before.split('"""')[-2]


class SummaryQueriesTest(unittest.TestCase):
    def test_large_library_geometry_scales_with_viewport(self):
        db = sqlite3.connect(":memory:")
        self.addCleanup(db.close)
        db.executescript("""
            CREATE TABLE library_items(id TEXT PRIMARY KEY, route_id TEXT, sort_order INT, created_at INT);
            CREATE INDEX manual ON library_items(sort_order);
            CREATE TABLE routes(id TEXT PRIMARY KEY, current_revision_id TEXT);
            CREATE TABLE waypoints(route_revision_id TEXT, sequence INT, lat REAL, lng REAL);
            CREATE INDEX revision_sequence ON waypoints(route_revision_id, sequence);
        """)
        revisions = []
        for item in items("large"):
            route = item["kind"] == "route"
            db.execute("INSERT INTO library_items VALUES (?,?,?,?)", (
                item["id"], item["id"] if route else None, item["sort_order"], item["created_at"]))
            if route:
                revisions.append(item["revision"])
                db.execute("INSERT INTO routes VALUES (?,?)", (item["id"], item["revision"]))
                db.executemany("INSERT INTO waypoints VALUES (?,?,?,?)", (
                    (item["revision"], i, *point) for i, point in reversed(list(enumerate(item["points"])))))
        summary = query("observeLibrarySummaries")
        plan = db.execute("EXPLAIN QUERY PLAN " + summary).fetchall()
        self.assertTrue(any("COVERING INDEX revision_sequence" in row[-1] for row in plan), plan)
        result = db.execute(summary).fetchall()
        self.assertEqual(len(result), 300)
        self.assertEqual(sum(row[-1] for row in result), 100000)
        self.assertEqual([row[0] for row in result], [item["id"] for item in items("large")])
        for count in (1, 3, 8):
            sql = query("observeRoutePoints").replace(":revisionIds", ",".join("?" * count))
            args = revisions[:count]
            self.assertRegex(str(db.execute("EXPLAIN QUERY PLAN " + sql, args).fetchall()),
                             r"SEARCH waypoints USING INDEX revision_sequence")
            rows = db.execute(sql, args).fetchall()
            self.assertEqual(len(rows), 1000 * count)
            self.assertEqual([row[:2] for row in rows],
                             [(key, i) for key in sorted(args) for i in range(1000)])
