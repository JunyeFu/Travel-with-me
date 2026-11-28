"""Build the Android itinerary export asset from a regional Geofabrik extract."""

import argparse
import gzip
from collections import Counter
from hashlib import sha256
import json
from pathlib import Path

import osmium
from shapely.geometry import LineString, Polygon, box
from shapely.ops import unary_union


ROADS = {
    "residential": 0, "unclassified": 0, "tertiary": 1, "secondary": 2,
    "primary": 3, "trunk": 4, "motorway": 5,
}


def extract_outline(path):
    shells, holes = [], []
    ring = None
    for line in path.read_text(encoding="ascii").splitlines()[1:]:
        if line == "END":
            if ring is None:
                break
            target.append(Polygon(ring))
            ring = None
        elif ring is None:
            target = holes if line.startswith("!") else shells
            ring = []
        else:
            ring.append(tuple(map(float, line.split())))
    return unary_union(shells).difference(unary_union(holes))


def pbf_bounds(path):
    reader = osmium.io.Reader(str(path))
    try:
        bounds = reader.header().box()
        if bounds.valid():
            return box(bounds.bottom_left.lon, bounds.bottom_left.lat, bounds.top_right.lon, bounds.top_right.lat)
    finally:
        reader.close()


def coordinates(nodes):
    return [(node.lon, node.lat) for node in nodes if node.location.valid()]


def quantize(points):
    return [round(axis * 1_000_000) for point in points for axis in point]


def matching_parts(geometry, kind):
    if geometry.is_empty:
        return
    if geometry.geom_type == kind:
        yield geometry
    elif hasattr(geometry, "geoms"):
        for member in geometry.geoms:
            yield from matching_parts(member, kind)


def features_in(pbf, clip):
    west, south, east, north = clip.bounds

    def intersects_window(points):
        lons, lats = zip(*points)
        return (min(lons) <= east and max(lons) >= west and
                min(lats) <= north and max(lats) >= south)

    for item in osmium.FileProcessor(pbf).with_locations().with_areas():
        if item.is_way():
            road = ROADS.get(item.tags.get("highway"))
            river = item.tags.get("waterway") in ("river", "canal")
            if road is None and not river:
                continue
            points = coordinates(item.nodes)
            if len(points) < 2 or not intersects_window(points):
                continue
            geometry = clip.intersection(LineString(points)).simplify(0.000025)
            for line in matching_parts(geometry, "LineString"):
                yield [6 if river else road, quantize(line.coords), item.tags.get("name") if river else None]
        elif item.is_area() and (item.tags.get("natural") == "water" or item.tags.get("waterway") == "riverbank"):
            for ring in item.outer_rings():
                outer = coordinates(ring)
                if len(outer) < 4 or not intersects_window(outer):
                    continue
                holes = [points for inner in item.inner_rings(ring) if len(points := coordinates(inner)) >= 4]
                geometry = Polygon(outer, holes)
                if not geometry.is_valid:
                    geometry = geometry.buffer(0)
                cut = clip.intersection(geometry).simplify(0.000025)
                for region in matching_parts(cut, "Polygon"):
                    rings = [quantize(region.exterior.coords), *(quantize(r.coords) for r in region.interiors)]
                    yield [7, rings, None]


def digest(path):
    with path.open("rb") as source:
        value = sha256()
        for chunk in iter(lambda: source.read(1024 * 1024), b""):
            value.update(chunk)
        return value.hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pbf", type=Path)
    parser.add_argument("outline", type=Path)
    parser.add_argument("output", type=Path, help="output directory passed to Gradle as exportMapAssets")
    parser.add_argument("--bounds", nargs=4, type=float, required=True, metavar=("W", "S", "E", "N"))
    args = parser.parse_args()
    west, south, east, north = args.bounds
    if not (-180 <= west < east <= 180 and -90 <= south < north <= 90):
        parser.error("bounds must be a WGS84 rectangle")
    clip = box(west, south, east, north)
    if not extract_outline(args.outline).covers(clip):
        parser.error("the entire rectangle must lie inside the extract outline")
    header_bounds = pbf_bounds(args.pbf)
    if header_bounds is not None and not header_bounds.covers(clip):
        parser.error("the entire rectangle must also lie inside the PBF header bounds")
    features = sorted(features_in(args.pbf, clip), key=lambda feature: feature[0])
    if not features:
        parser.error("no road or water geometry found in the rectangle")
    args.output.mkdir(parents=True, exist_ok=True)
    asset = args.output / "export-basemap-osm.dat"
    body = json.dumps({"bounds": clip.bounds, "features": features}, separators=(",", ":"))
    asset.write_bytes(gzip.compress(body.encode("utf-8"), mtime=0))
    print(json.dumps({"dataSha256": digest(asset), "sizeBytes": asset.stat().st_size,
                      "sourcePbfSha256": digest(args.pbf), "sourceOutlineSha256": digest(args.outline),
                      "boundsWgs84": clip.bounds, "featuresByLayer": dict(Counter(feature[0] for feature in features))},
                     indent=2))


if __name__ == "__main__":
    main()
