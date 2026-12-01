"""Download a drivable road network from the OpenStreetMap API, for when the Overpass servers are down.

``map_test.py`` asks an Overpass server for a whole place. Those servers are often slow or refuse requests, so
this tool uses the main OpenStreetMap API instead. That API only serves small areas, so the area is fetched in
small tiles and joined. The result is a GraphML file that the engine loads exactly like the one from
``map_test.py``.

Run it from the ``simulationEngine`` directory::

    python tools/download_map_osm_api.py

The default area is central New Delhi, about 3 km by 3 km, saved as ``maps/new_delhi_drive.graphml``. Choose
another area with ``--bbox WEST SOUTH EAST NORTH`` (degrees) and another file with ``--out``.
"""

import argparse
import time
import xml.etree.ElementTree as ET
from pathlib import Path

import osmnx as ox
import requests

API_URL = "https://api.openstreetmap.org/api/0.6/map"
HEADERS = {"User-Agent": "ResilientCityPlanningSimulator/1.0 (CS7CS3 Group 11 course project)"}
DEFAULT_BBOX = (77.205, 28.610, 77.235, 28.640)  # west, south, east, north: Connaught Place to India Gate
DEFAULT_OUT = Path(__file__).resolve().parents[1] / "maps" / "new_delhi_drive.graphml"
TILE_DEGREES = 0.01
MIN_TILE_DEGREES = 0.0025
PAUSE_SECONDS = 1.0

# Road types a car can use. Footpaths, cycleways, tracks and service roads are left out.
DRIVABLE_HIGHWAYS = {
    "motorway", "motorway_link", "trunk", "trunk_link", "primary", "primary_link",
    "secondary", "secondary_link", "tertiary", "tertiary_link", "unclassified", "residential",
    "living_street", "road",
}


class TooManyNodesError(Exception):
    """The API refuses a tile that holds more than 50,000 nodes. The tile has to be split."""


def is_drivable(tags: dict) -> bool:
    """Say whether a way with these tags is a road that cars may use."""
    if tags.get("highway") not in DRIVABLE_HIGHWAYS:
        return False
    if tags.get("area") == "yes":
        return False
    return tags.get("access") not in {"no", "private"} and tags.get("motor_vehicle") != "no"


def tags_of(element: ET.Element) -> dict:
    return {tag.get("k"): tag.get("v") for tag in element.findall("tag")}


def collect(tile: ET.Element, nodes: dict, ways: dict) -> None:
    """Add the nodes and the drivable ways of one downloaded tile to ``nodes`` and ``ways``."""
    for node in tile.findall("node"):
        nodes[node.get("id")] = (node.get("lat"), node.get("lon"), tags_of(node))
    for way in tile.findall("way"):
        tags = tags_of(way)
        if is_drivable(tags):
            ways[way.get("id")] = ([nd.get("ref") for nd in way.findall("nd")], tags)


def build_osm_xml(nodes: dict, ways: dict) -> ET.Element:
    """Make one OSM document from the collected ways and only the nodes those ways use."""
    root = ET.Element("osm", version="0.6")
    used = {ref for refs, _ in ways.values() for ref in refs}
    for node_id in sorted(used & nodes.keys(), key=int):
        lat, lon, tags = nodes[node_id]
        node = ET.SubElement(root, "node", id=node_id, lat=lat, lon=lon)
        for key, value in tags.items():
            ET.SubElement(node, "tag", k=key, v=value)
    for way_id, (refs, tags) in ways.items():
        way = ET.SubElement(root, "way", id=way_id)
        for ref in refs:
            if ref in nodes:
                ET.SubElement(way, "nd", ref=ref)
        for key, value in tags.items():
            ET.SubElement(way, "tag", k=key, v=value)
    return root


def fetch_tile(session: requests.Session, west: float, south: float, east: float, north: float) -> ET.Element:
    url = f"{API_URL}?bbox={west:.6f},{south:.6f},{east:.6f},{north:.6f}"
    for attempt in range(4):
        response = session.get(url, headers=HEADERS, timeout=120)
        if response.status_code == 400 and "too many nodes" in response.text.lower():
            raise TooManyNodesError(url)
        if response.status_code in {429, 500, 502, 503, 504}:
            time.sleep(5 * (attempt + 1))
            continue
        response.raise_for_status()
        return ET.fromstring(response.content)
    response.raise_for_status()
    raise RuntimeError(f"The OpenStreetMap API did not answer for {url}")


def download_area(session, west, south, east, north, nodes, ways) -> None:
    """Fetch one tile, splitting it in four when it holds too many nodes."""
    try:
        collect(fetch_tile(session, west, south, east, north), nodes, ways)
        print(f"  tile {west:.4f},{south:.4f} -> {east:.4f},{north:.4f}: {len(ways)} roads so far")
        time.sleep(PAUSE_SECONDS)
    except TooManyNodesError:
        if east - west <= MIN_TILE_DEGREES:
            raise
        middle_x, middle_y = (west + east) / 2, (south + north) / 2
        for tile in (
            (west, south, middle_x, middle_y), (middle_x, south, east, middle_y),
            (west, middle_y, middle_x, north), (middle_x, middle_y, east, north),
        ):
            download_area(session, *tile, nodes, ways)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--bbox", nargs=4, type=float, metavar=("WEST", "SOUTH", "EAST", "NORTH"), default=DEFAULT_BBOX)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    arguments = parser.parse_args()
    west, south, east, north = arguments.bbox

    nodes, ways = {}, {}
    with requests.Session() as session:
        x = west
        while x < east - 1e-9:
            y = south
            while y < north - 1e-9:
                download_area(session, x, y, min(x + TILE_DEGREES, east), min(y + TILE_DEGREES, north), nodes, ways)
                y += TILE_DEGREES
            x += TILE_DEGREES

    document = build_osm_xml(nodes, ways)
    arguments.out.parent.mkdir(parents=True, exist_ok=True)
    temporary = arguments.out.with_suffix(".osm")
    ET.ElementTree(document).write(temporary, encoding="utf-8", xml_declaration=True)

    graph = ox.graph_from_xml(temporary, bidirectional=False, simplify=True, retain_all=True)
    # Keep the part where a vehicle can always drive on, so that none gets stuck at a dead end.
    graph = ox.truncate.largest_component(graph, strongly=True)
    ox.save_graphml(graph, arguments.out)
    temporary.unlink()
    print(f"Saved {arguments.out}: {len(graph.nodes)} junctions and {len(graph.edges)} road segments")


if __name__ == "__main__":
    main()
