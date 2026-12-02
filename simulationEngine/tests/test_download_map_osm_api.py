import xml.etree.ElementTree as ET

import pytest

from tools.download_map_osm_api import build_osm_xml, collect, is_drivable

TILE = """
<osm>
  <node id="1" lat="28.60" lon="77.20"/>
  <node id="2" lat="28.61" lon="77.21"><tag k="highway" v="traffic_signals"/></node>
  <node id="3" lat="28.62" lon="77.22"/>
  <node id="4" lat="28.63" lon="77.23"/>
  <way id="10"><nd ref="1"/><nd ref="2"/><nd ref="3"/><tag k="highway" v="primary"/><tag k="oneway" v="yes"/></way>
  <way id="11"><nd ref="3"/><nd ref="4"/><tag k="highway" v="footway"/></way>
  <way id="12"><nd ref="1"/><nd ref="4"/><tag k="building" v="yes"/></way>
</osm>
"""


@pytest.mark.parametrize(
    "tags",
    [{"highway": "primary"}, {"highway": "residential"}, {"highway": "motorway_link"}, {"highway": "tertiary", "oneway": "yes"}],
)
def test_roads_a_car_can_use_are_drivable(tags):
    assert is_drivable(tags)


@pytest.mark.parametrize(
    "tags",
    [
        {"highway": "footway"},
        {"highway": "cycleway"},
        {"highway": "service"},
        {"building": "yes"},
        {"highway": "residential", "access": "private"},
        {"highway": "residential", "motor_vehicle": "no"},
        {"highway": "residential", "area": "yes"},
        {},
    ],
)
def test_other_ways_are_not_drivable(tags):
    assert not is_drivable(tags)


def test_only_drivable_ways_are_kept():
    nodes, ways = {}, {}

    collect(ET.fromstring(TILE), nodes, ways)

    assert set(ways) == {"10"}
    assert ways["10"][0] == ["1", "2", "3"]
    assert ways["10"][1] == {"highway": "primary", "oneway": "yes"}


def test_the_joined_document_holds_only_the_nodes_the_kept_ways_use():
    nodes, ways = {}, {}
    collect(ET.fromstring(TILE), nodes, ways)

    document = build_osm_xml(nodes, ways)

    assert sorted(node.get("id") for node in document.findall("node")) == ["1", "2", "3"]
    assert [way.get("id") for way in document.findall("way")] == ["10"]
    signals = [node for node in document.findall("node") if node.get("id") == "2"][0]
    assert signals.find("tag").get("v") == "traffic_signals"


def test_ways_from_two_tiles_are_joined():
    second_tile = """
    <osm>
      <node id="3" lat="28.62" lon="77.22"/><node id="5" lat="28.64" lon="77.24"/>
      <way id="13"><nd ref="3"/><nd ref="5"/><tag k="highway" v="secondary"/></way>
    </osm>"""
    nodes, ways = {}, {}

    collect(ET.fromstring(TILE), nodes, ways)
    collect(ET.fromstring(second_tile), nodes, ways)

    assert set(ways) == {"10", "13"}
    assert len(build_osm_xml(nodes, ways).findall("node")) == 4
