"""Canonical synthetic library. Only emit counts and digests on stdout."""
import hashlib
import json

SIZES = {"empty": (0, 0, 0), "small": (20, 5, 8), "large": (200, 100, 1000)}
SEED = 451


def items(size):
    places, routes, length = SIZES[size]
    for index in range(places + routes):
        # Interleave the two kinds so the first screen already contains routes.
        route = index % 3 == 0 and index // 3 < routes
        item = dict(id=f"fixture-{index}", name=f"Favorite {index % 11}",
                    created_at=1700000000000 + index, sort_order=index // 2)
        lat = (index + SEED) % 40
        if route:
            def point(i):
                step = i if i < 2 else i - 1
                return [step % 11 / 10000 + lat, ((359999 + step * 2) % 360000 - 180000) / 1000]

            item.update(kind="route", revision=f"rev-{index}", speed=2.0, mode="Loop",
                        points=[point(i) for i in range(length)])
        else:
            item.update(kind="place", point=[lat, index % 180])
        yield item


def describe(rows):
    digest = hashlib.sha256()
    places = routes = points = 0
    for item in rows:
        digest.update((json.dumps(item, sort_keys=True, separators=(",", ":")) + "\n").encode())
        if item["kind"] == "place":
            places += 1
        else:
            routes += 1
            points += len(item["points"])
    return dict(places=places, routes=routes, waypoints=points, sha256=digest.hexdigest())


if __name__ == "__main__":
    for size in SIZES:
        print(size, json.dumps(describe(items(size))))
