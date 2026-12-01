import networkx as nx
import osmnx as ox
import pytest
from shapely.geometry import LineString

GRID_SIZE = 3


@pytest.fixture
def map_file(tmp_path, monkeypatch):
    """A small 3x3 road grid, so tests need no download. Every junction links to its neighbours both ways."""
    graph = nx.MultiDiGraph(crs="EPSG:4326")
    for row in range(GRID_SIZE):
        for column in range(GRID_SIZE):
            graph.add_node(row * GRID_SIZE + column, x=77.2 + column * 0.001, y=28.6 + row * 0.001)
    for row in range(GRID_SIZE):
        for column in range(GRID_SIZE):
            node = row * GRID_SIZE + column
            if column + 1 < GRID_SIZE:
                graph.add_edge(node, node + 1, length=100.0)
                graph.add_edge(node + 1, node, length=100.0)
            if row + 1 < GRID_SIZE:
                graph.add_edge(node, node + GRID_SIZE, length=100.0)
                graph.add_edge(node + GRID_SIZE, node, length=100.0)

    path = tmp_path / "test_grid.graphml"
    ox.save_graphml(graph, path)
    monkeypatch.setenv("ENGINE_MAP_FILE", str(path))
    return path


@pytest.fixture
def curved_road_map_file(tmp_path, monkeypatch):
    """Two junctions joined by one two-way road that bends in the middle."""
    graph = nx.MultiDiGraph(crs="EPSG:4326")
    graph.add_node(1, x=77.2000, y=28.6000)
    graph.add_node(2, x=77.2010, y=28.6000)
    bend = LineString([(77.2000, 28.6000), (77.2005, 28.6003), (77.2010, 28.6000)])
    graph.add_edge(1, 2, length=100.0, geometry=bend)
    graph.add_edge(2, 1, length=100.0, geometry=LineString(list(bend.coords)[::-1]))

    path = tmp_path / "curved_road.graphml"
    ox.save_graphml(graph, path)
    monkeypatch.setenv("ENGINE_MAP_FILE", str(path))
    return path
