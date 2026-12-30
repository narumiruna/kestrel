import unittest
from unittest.mock import patch

import frames


class SurfaceTest(unittest.TestCase):
    layer = "SurfaceView[dev.narumi.kestrel/dev.narumi.kestrel.MainActivity](BLAST)#105"

    def test_only_native_buffer_layer(self):
        listing = (f"RequestedLayerState{{Background for {self.layer}}}\n"
                   f"RequestedLayerState{{{self.layer} parentId=104}}\n"
                   "SurfaceView[other/other.MainActivity](BLAST)#106")
        self.assertEqual(frames.map_layer(listing), self.layer)
        for bad in [None, "", "TX - " + self.layer, self.layer + "\n" + self.layer]:
            with self.assertRaises(ValueError):
                frames.map_layer(bad)

    def test_actual_not_desired_or_ready_with_no_gap_across_segments(self):
        a = frames.intervals("16666666\n0 0 0\n1 2000000 2\n3 12000000 4")
        b = frames.intervals("16666666\n5 500000000 6\n7 750000000 8")
        self.assertEqual(a, [10])
        self.assertEqual(b, [250])
        self.assertEqual(frames.p95([a, b]), 250)
        self.assertEqual(frames.p95([[10] * 18, [30, 900]]), 30)

    def test_reject_missing_wrapped_pending_or_unordered(self):
        full = "100\n" + "".join(f"1 {n} 1\n" for n in range(1, 128))
        for data in [None, "0", "100\n1 2 3", full, "100\n1 3 1\n2 3 2",
                     "100\n1 2 3\n5 9223372036854775807 2", "100\n1 0 3"]:
            with self.assertRaises(ValueError):
                frames.intervals(data)
        for segments in ([], [[1], []], [[float("nan")]], [[0]]):
            with self.assertRaises(ValueError):
                frames.p95(segments)

    def test_abort_if_surface_replaced(self):
        with patch.object(frames.sample, "shell", side_effect=[
            self.layer, "100\n1 2 1\n3 4 3", self.layer + "1"
        ]):
            with self.assertRaisesRegex(ValueError, "changed during"):
                frames.measure(self.layer)
