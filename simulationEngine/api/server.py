"""HTTP API of the Simulation Engine.

The backend calls this service over HTTP with JSON. It runs the Mesa city model for a given seed and
returns where each vehicle was after every step, so the result can be shown in the UI.

Start it from the ``simulationEngine`` directory::

    uvicorn api.server:app --port 8000
"""

import os
import random
import threading
from functools import lru_cache
from http import HTTPStatus

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

import simulation.city_model as city_model
from environment.road_network import RoadNetwork
from simulation.city_model import CityModel

DEFAULT_MAP_FILE = "new_delhi_drive.graphml"
MAX_SEED = 2**53 - 1  # the largest whole number a browser can hold exactly
MAX_STEPS = 200
MAX_VEHICLES = 100
PROBLEM_JSON = "application/problem+json"


class CamelModel(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class SimulateRequest(CamelModel):
    seed: int = Field(ge=0, le=MAX_SEED)
    steps: int = Field(ge=1, le=MAX_STEPS)
    vehicle_count: int = Field(ge=1, le=MAX_VEHICLES)


class PositionResponse(CamelModel):
    latitude: float
    longitude: float


class VehicleResponse(CamelModel):
    vehicle_id: int
    positions: list[PositionResponse]


class SimulateResponse(CamelModel):
    seed: int
    steps: int
    vehicle_count: int
    vehicles: list[VehicleResponse]


class RoadResponse(CamelModel):
    positions: list[PositionResponse]


class MapResponse(CamelModel):
    roads: list[RoadResponse]


class HealthResponse(CamelModel):
    status: str


class MapFileNotFoundError(Exception):
    """The road-network file has not been generated yet."""


app = FastAPI(title="Simulation Engine")

# The model draws from Python's global random module, so a run is seeded through it. The lock stops two
# requests from interleaving their random numbers, which would make a seeded run unrepeatable.
_run_lock = threading.Lock()


@lru_cache(maxsize=2)
def _load_road_network(map_path: str) -> RoadNetwork:
    """Load a road network once. Parsing a city-sized GraphML file takes seconds, and a run only reads it."""
    return RoadNetwork(map_path)


# CityModel builds its own RoadNetwork on every run. Pointing its name at the cached loader keeps CityModel
# itself unchanged.
city_model.RoadNetwork = _load_road_network


def _map_file() -> str:
    return os.environ.get("ENGINE_MAP_FILE", DEFAULT_MAP_FILE)


def _map_path() -> str:
    # The same path CityModel works out for its map file: a name under maps/, or a full path.
    return str(city_model.BASE_DIR / "maps" / _map_file())


def _missing_map_error() -> MapFileNotFoundError:
    return MapFileNotFoundError(
        f"The road network {_map_file()} was not found. Generate it with tools/map_test.py "
        "or tools/download_map_osm_api.py."
    )


@lru_cache(maxsize=2)
def _road_polylines(map_path: str) -> tuple[RoadResponse, ...]:
    """The roads of the map as lines, each drawn once. A two-way street is one line, not two.

    A road that bends keeps its shape, because OSMnx stores the bend as the edge's geometry. Coordinates are
    rounded to 5 decimals, about a metre, which keeps the answer small.
    """
    graph = _load_road_network(map_path).graph
    drawn = set()
    roads = []
    for start, end, data in graph.edges(data=True):
        pair = tuple(sorted((str(start), str(end))))
        if pair in drawn:
            continue
        drawn.add(pair)
        geometry = data.get("geometry")
        if geometry is not None:
            points = [(latitude, longitude) for longitude, latitude in geometry.coords]
        else:
            points = [
                (graph.nodes[node]["y"], graph.nodes[node]["x"]) for node in (start, end)
            ]
        roads.append(
            RoadResponse(
                positions=[
                    PositionResponse(latitude=round(float(latitude), 5), longitude=round(float(longitude), 5))
                    for latitude, longitude in points
                ]
            )
        )
    return tuple(roads)


def problem(status: int, detail: str, **extensions) -> JSONResponse:
    """Build an RFC 9457 Problem Details response."""
    body = {"type": "about:blank", "title": HTTPStatus(status).phrase, "status": status, "detail": detail}
    body.update(extensions)
    return JSONResponse(status_code=status, content=body, media_type=PROBLEM_JSON)


@app.exception_handler(RequestValidationError)
async def handle_validation_error(_: Request, error: RequestValidationError) -> JSONResponse:
    issues = [
        {"field": ".".join(str(part) for part in issue["loc"][1:]), "message": issue["msg"]}
        for issue in error.errors()
    ]
    return problem(422, "The request is not valid.", errors=issues)


@app.exception_handler(MapFileNotFoundError)
async def handle_missing_map(_: Request, error: MapFileNotFoundError) -> JSONResponse:
    return problem(503, str(error))


def _position(graph, node_id) -> PositionResponse:
    node = graph.nodes[node_id]
    return PositionResponse(latitude=float(node["y"]), longitude=float(node["x"]))


def run_simulation(request: SimulateRequest) -> SimulateResponse:
    """Run the city model for ``request.steps`` steps and record every vehicle's position after each step."""
    with _run_lock:
        random.seed(request.seed)
        try:
            model = CityModel(map_file=_map_file(), num_agents=request.vehicle_count)
        except FileNotFoundError as error:
            raise _missing_map_error() from error

        graph = model.road_network.graph
        tracks = [[_position(graph, vehicle.current_node)] for vehicle in model.vehicles]
        for _ in range(request.steps):
            model.step()
            for track, vehicle in zip(tracks, model.vehicles):
                track.append(_position(graph, vehicle.current_node))

    return SimulateResponse(
        seed=request.seed,
        steps=request.steps,
        vehicle_count=request.vehicle_count,
        vehicles=[
            VehicleResponse(vehicle_id=index, positions=positions)
            for index, positions in enumerate(tracks, start=1)
        ],
    )


@app.get("/health", response_model=HealthResponse, response_model_by_alias=True)
def get_health() -> HealthResponse:
    return HealthResponse(status="UP")


@app.get("/map", response_model=MapResponse, response_model_by_alias=True)
def get_map() -> MapResponse:
    """The road network the simulation runs on, so that the UI can draw the city."""
    try:
        return MapResponse(roads=list(_road_polylines(_map_path())))
    except FileNotFoundError as error:
        raise _missing_map_error() from error


@app.post("/simulate", response_model=SimulateResponse, response_model_by_alias=True)
def simulate(request: SimulateRequest) -> SimulateResponse:
    return run_simulation(request)
