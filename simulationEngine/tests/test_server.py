import pytest
from fastapi.testclient import TestClient

from api.server import app

client = TestClient(app)

BODY = {"seed": 15, "steps": 5, "vehicleCount": 4}

# The latitude and longitude of the nine junctions in the test map (see conftest.py).
JUNCTIONS = {
    (round(28.6 + row * 0.001, 6), round(77.2 + column * 0.001, 6)) for row in range(3) for column in range(3)
}


def simulate(**overrides):
    return client.post("/simulate", json={**BODY, **overrides})


def test_health_reports_up():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "UP"}


def test_simulate_returns_every_vehicle_position_after_each_step(map_file):
    response = simulate()

    assert response.status_code == 200
    body = response.json()
    assert (body["seed"], body["steps"], body["vehicleCount"]) == (15, 5, 4)
    assert [vehicle["vehicleId"] for vehicle in body["vehicles"]] == [1, 2, 3, 4]
    for vehicle in body["vehicles"]:
        assert len(vehicle["positions"]) == 6  # the start plus one position per step


def test_vehicles_stay_on_the_road_network(map_file):
    body = simulate().json()

    for vehicle in body["vehicles"]:
        for position in vehicle["positions"]:
            assert (round(position["latitude"], 6), round(position["longitude"], 6)) in JUNCTIONS


def test_the_same_seed_gives_the_same_result(map_file):
    assert simulate(seed=7, steps=20).json() == simulate(seed=7, steps=20).json()


def test_a_different_seed_gives_a_different_result(map_file):
    assert simulate(seed=7, steps=20).json() != simulate(seed=8, steps=20).json()


@pytest.mark.parametrize(
    ("field", "value"),
    [("seed", -1), ("steps", 0), ("steps", 201), ("vehicleCount", 0), ("vehicleCount", 101)],
)
def test_a_value_out_of_range_returns_problem_details_naming_the_field(map_file, field, value):
    response = simulate(**{field: value})

    assert response.status_code == 422
    assert response.headers["content-type"].startswith("application/problem+json")
    assert response.json()["errors"][0]["field"] == field


def test_map_returns_every_road_once_with_its_end_points(map_file):
    response = client.get("/map")

    assert response.status_code == 200
    roads = response.json()["roads"]
    assert len(roads) == 12  # a 3x3 grid has 12 streets, and each two-way street is drawn once
    for road in roads:
        assert len(road["positions"]) == 2
        for position in road["positions"]:
            assert (round(position["latitude"], 6), round(position["longitude"], 6)) in JUNCTIONS


def test_map_keeps_the_bend_of_a_curved_road(curved_road_map_file):
    roads = client.get("/map").json()["roads"]

    assert len(roads) == 1
    assert len(roads[0]["positions"]) == 3
    assert roads[0]["positions"][1] == {"latitude": 28.6003, "longitude": 77.2005}


def test_map_rounds_coordinates_to_five_decimals(map_file):
    for road in client.get("/map").json()["roads"]:
        for position in road["positions"]:
            assert position["latitude"] == round(position["latitude"], 5)
            assert position["longitude"] == round(position["longitude"], 5)


def test_a_missing_map_returns_503_problem_details_for_the_map_too(tmp_path, monkeypatch):
    monkeypatch.setenv("ENGINE_MAP_FILE", str(tmp_path / "does-not-exist.graphml"))

    response = client.get("/map")

    assert response.status_code == 503
    assert response.headers["content-type"].startswith("application/problem+json")


def test_a_missing_road_network_returns_503_problem_details(tmp_path, monkeypatch):
    monkeypatch.setenv("ENGINE_MAP_FILE", str(tmp_path / "does-not-exist.graphml"))

    response = simulate()

    assert response.status_code == 503
    assert response.headers["content-type"].startswith("application/problem+json")
    assert "tools/map_test.py" in response.json()["detail"]
