import sqlite3
import unittest
from unittest.mock import patch

import fixtures
import paired
import sample


class FixturesTest(unittest.TestCase):
    def test_counts_and_canonical_digest(self):
        hashes = {
            "empty": "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            "small": "10edb3e06f2320745c7ba6d7fbb3fd932009ef798d8f521451e7e36a3fdb41fc",
            "large": "b0c12398a2dea577b9ca450bbbb3f2ddbc80e11f49b0c15ebd4ca5ce492b708b",
        }
        for size, (places, routes, length) in fixtures.SIZES.items():
            self.assertEqual(fixtures.describe(fixtures.items(size)), dict(
                places=places, routes=routes, waypoints=length * routes, sha256=hashes[size]))

    def test_real_coordinates_and_integer_json_numbers_preserve_digest(self):
        rows = list(fixtures.items("small"))
        expected = fixtures.describe(rows)
        db = sqlite3.connect(":memory:")
        self.addCleanup(db.close)
        for row in rows:
            if row["kind"] == "place":
                row["point"] = list(db.execute(
                    "SELECT CAST(? AS REAL), CAST(? AS REAL)", row["point"]).fetchone())
            else:
                row["speed"] = int(row["speed"])
                row["points"][0][0] = int(row["points"][0][0])
        self.assertEqual(fixtures.describe(rows), expected)
        rows[1]["point"][0] += 0.0001
        self.assertNotEqual(fixtures.describe(rows)["sha256"], expected["sha256"])

    def test_duplicates_and_dateline(self):
        rows = list(fixtures.items("small"))
        self.assertEqual(len({r["id"] for r in rows}), len(rows))
        self.assertEqual(rows[0]["name"], rows[11]["name"])
        points = rows[0]["points"]
        self.assertGreater(points[0][1] - points[1][1], 359)
        self.assertEqual(points[1], points[2])


class PairedTest(unittest.TestCase):
    def pairs(self, values):
        def run(i, bits, value):
            return dict.fromkeys(paired.CONDITIONS, "fixed") | dict(
                valid=True, exit_reason=None, run_id=i, bits=bits, candidate=bits,
                apk=bits, pss_peak=value)
        return [(run(i * 2, "00000", a), run(i * 2 + 1, "00100", b))
                for i, (a, b) in enumerate(values)]

    def test_effect_and_repeat_criteria_are_distinct(self):
        result = paired.compare(self.pairs([(100, 90), (101, 96), (99, 100)]), "pss_peak")
        self.assertEqual(result["median_gain_pct"], 5.0)
        self.assertTrue(result["meets_effect_threshold"])
        self.assertTrue(result["repeat_to_five"])
        noisy = paired.compare(self.pairs([(100, 90), (110, 100), (90, 80)]), "pss_peak")
        self.assertFalse(noisy["meets_effect_threshold"])
        mixed = paired.compare(self.pairs([(100, 90)] * 3 + [(100, 110)] * 2), "pss_peak")
        self.assertFalse(mixed["meets_effect_threshold"])

    def test_reject_mixed_or_incomplete_runs(self):
        for change in ({"pss_peak": None}, {"valid": False}, {"size": "existing"}, {"run_id": 0}):
            pairs = self.pairs([(100, 90)] * 3)
            pairs[1][1].update(change)
            with self.assertRaises(ValueError):
                paired.compare(pairs, "pss_peak")


class SamplerTest(unittest.TestCase):
    def test_units_and_exact_pid(self):
        data = "rss 2048\nProc 101 total: 0\n Proc 10 total: 3145728\nthreads 0"
        row = sample.counters("10", data)
        self.assertEqual((row["gpu"], row["rss"], row["snapshots"]), (3, 2, 0))
        self.assertIsNone(sample.counters("1", data)["gpu"])
        self.assertIsNone(sample.counters("1", None)["rss"])
        self.assertEqual(sample.heaps("TOTAL PSS: 512 TOTAL RSS: 0 TOTAL SWAP PSS: 1024\n"
                                      "Java Heap: 0\nNative Heap: 256\nCode: 4096"),
                         dict(pss=0.5, swap_pss=1, java=0, native=0.25, code=4))

    def test_pid_change_invalidates_mid_sample(self):
        with patch("sample.shell", side_effect=["10\nrss 2048", "TOTAL PSS: 512", "11"]):
            rows = sample.collect("10", 1, "map")
        summary = sample.summarize(rows, 1, "map")
        self.assertFalse(summary["valid"])
        self.assertIn("pid_changed", summary["errors"])
        self.assertIsNone(summary["pss_peak"])

    def test_process_gone_or_incomplete(self):
        for data, error in [("missing", "process_gone"), (None, "pid_unavailable")]:
            with patch("sample.shell", return_value=data):
                self.assertEqual(sample.collect("10", 1, "map")[0]["error"], error)
        rows = [dict(tick=0, error=None, gpu=None, pss=2.0)]
        result = sample.summarize(rows, 1, "map")
        self.assertFalse(result["valid"])
        self.assertEqual(result["errors"], ["incomplete"])
        self.assertEqual(result["missing"], ["gpu"])
        self.assertIsNone(result["gpu_peak"])

    def test_exit_classification(self):
        data = "ApplicationExitInfo #0:\n pid=11 reason=16\nApplicationExitInfo #1:\n pid=1 reason=3"
        self.assertEqual(sample.exit_reason("11", data), "PACKAGE_UPDATED")
        self.assertEqual(sample.exit_reason("1", data), "LOW_MEMORY")
        self.assertIsNone(sample.exit_reason("111", data))
        self.assertIsNone(sample.exit_reason("11", data, data))

    def test_cold_requires_a_new_process(self):
        with patch("sample.shell", return_value="10"):
            self.assertIsNone(sample.start_pid("cold"))
        with patch("sample.shell", side_effect=["", "12"]):
            self.assertEqual(sample.start_pid("cold"), "12")

    def test_rejects_splits_and_missing_apk_paths(self):
        for data in (None, "", "package:/data/app/test/base.apk\npackage:/data/app/test/other.apk"):
            with patch("sample.shell", return_value=data) as adb:
                self.assertIsNone(sample.installed())
                self.assertEqual(1, adb.call_count)


if __name__ == "__main__":
    unittest.main()
