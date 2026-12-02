# Simulation Engine

The Simulation Engine is the Python/Mesa component of the **Resilient City Planning Simulator**. It provides the environment for running agent-based city simulations using real-world road-network data obtained from OpenStreetMap.

The current implementation is a prototype demonstrating:

- Loading a real city road network using OSMnx.
- Storing the road network locally as a GraphML file.
- Representing vehicles as Mesa agents.
- Moving agents between connected road-network nodes.
- Visualising the road network and agents through Mesa/Solara.
- Running the simulation interactively using the Solara controls.

> **Current status:** Prototype / proof of concept. Vehicle behaviour is intentionally simple and uses random movement between connected road-network nodes.

## Project Structure

```text
simulationEngine/
│
├── agents/
│   ├── __init__.py
│   └── vehicle.py
│
├── environment/
│   ├── __init__.py
│   └── road_network.py
│
├── simulation/
│   ├── __init__.py
│   └── city_model.py
│
├── ui/
│   ├── __init__.py
│   └── app.py
│
├── tools/
│   ├── __init__.py
│   └── map_test.py
│
├── maps/
│   └── # generated .graphml map files
│
├── requirements.txt
├── .gitignore
└── README.md
```

### Directory responsibilities

| Directory | Purpose |
|---|---|
| `agents/` | Contains simulation agent types. New agent types can be added here as separate modules. |
| `environment/` | Contains abstractions for the external simulation environment, currently the OSMnx road network. |
| `simulation/` | Contains the Mesa model that coordinates agents, state, and simulation steps. |
| `ui/` | Contains the Solara user interface and visualisation components. |
| `tools/` | Contains development/utility scripts such as map generation. |
| `maps/` | Stores locally generated GraphML road-network files. |

### Files

| File | Purpose |
|---|---|
| `agents/vehicle.py` | Defines the `Vehicle` agent and its movement behaviour. |
| `environment/road_network.py` | Provides an abstraction over the OSMnx road network. |
| `simulation/city_model.py` | Defines the Mesa simulation model and manages agents and simulation steps. |
| `ui/app.py` | Provides the Solara/Mesa visualisation interface. |
| `tools/map_test.py` | Downloads the OpenStreetMap road network and stores it as GraphML when needed. |
| `requirements.txt` | Lists the Python dependencies required by the simulation engine. |

## Technologies

- Python
- Mesa
- OSMnx
- NetworkX
- Matplotlib
- Solara
- OpenStreetMap / Overpass API

## Installation

From the `simulationEngine` directory:

```bash
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
```

## Generating a Map

The simulator currently uses OpenStreetMap road-network data.

Run:

```bash
python3 tools/map_test.py
```

The script checks whether the required GraphML map already exists.

If the map exists, it is loaded from:

```text
maps/new_delhi_drive.graphml
```

If it does not exist, the script downloads the road network from OpenStreetMap through the configured Overpass API and saves it as a GraphML file.

The workflow is therefore:

```text
OpenStreetMap
      ↓
Overpass API
      ↓
OSMnx
      ↓
GraphML
      ↓
maps/
```

Subsequent runs use the locally stored GraphML file instead of downloading the map again.

### When the Overpass servers do not answer

`map_test.py` depends on an Overpass server, and the public ones are often slow, refuse requests or time out. `tools/download_map_osm_api.py` gets the same kind of map from the main OpenStreetMap API instead. That API only serves small areas, so the tool fetches the area in 1 km tiles, keeps the roads a car can use, joins them and saves a GraphML file that the engine loads in the same way.

```bash
python tools/download_map_osm_api.py
```

By default it saves central New Delhi (Connaught Place to India Gate, about 3 km by 3 km, roughly 950 junctions) as `maps/new_delhi_drive.graphml`, and it takes about a minute. Choose another area or file with `--bbox WEST SOUTH EAST NORTH --out maps/other.graphml`. The tool only keeps the part of the network where a vehicle can always keep driving, so a vehicle never gets stuck at a dead end. Its tests (`tests/test_download_map_osm_api.py`) need no network.

## Running the Simulation

First generate the map if it is not already present:

```bash
python3 tools/map_test.py
```

Then start the Solara UI from the `simulationEngine` directory:

```bash
solara run ui/app.py
```

Solara will normally start a local web server at:

```text
http://localhost:8765
```

Open the address in a browser.

The interface provides controls for:

- Resetting the simulation.
- Starting/stopping the simulation.
- Advancing the simulation by one step.
- Controlling the playback interval.
- Controlling the rendering interval.

The visualisation displays the OpenStreetMap road network together with the simulated vehicles.

## Running the HTTP API

The Spring Boot backend uses the engine through a small HTTP API (`api/server.py`, FastAPI). The Solara UI above is only a test view; the React frontend shows the results instead, through the backend.

```text
React UI  ->  Spring Boot backend  ->  this API  ->  Mesa model
         JSON               JSON
```

From the `simulationEngine` directory, with the map generated (see above):

```bash
pip install -r requirements.txt
uvicorn api.server:app --port 8000
```

| Method and path | What it does |
|---|---|
| `GET /health` | `{"status":"UP"}` |
| `GET /map` | The roads of the map as lines, so that the UI can draw the city. Each road appears once (a two-way street is one line), and a road that bends keeps its bends. Coordinates are rounded to about a metre |
| `POST /simulate` | Runs the city model and returns where every vehicle was after each step |

`POST /simulate` takes JSON (`camelCase`). The limits match the backend's:

```json
{"seed": 15, "steps": 20, "vehicleCount": 10}
```

`seed` is 0 to 9007199254740991, `steps` is 1 to 200 and `vehicleCount` is 1 to 100. The answer repeats the three values and adds one track per vehicle. Each track has `steps + 1` positions: the start, then one after every step.

```json
{
  "seed": 15, "steps": 20, "vehicleCount": 10,
  "vehicles": [
    {"vehicleId": 1, "positions": [{"latitude": 28.6259, "longitude": 77.2073}, {"latitude": 28.6249, "longitude": 77.2071}]}
  ]
}
```

- **Repeatable.** The same seed gives exactly the same answer. The model draws its randomness from Python's global `random` module, so the API seeds that module and runs one simulation at a time.
- **Errors** are Problem Details (RFC 9457): `422` for a value out of range, `503` if the map file has not been generated.
- **Which map.** The API loads `maps/new_delhi_drive.graphml`. Set the environment variable `ENGINE_MAP_FILE` to use another file (a name under `maps/`, or a full path). The map is read once and kept in memory.
- **Tests:** `pip install -r requirements-dev.txt`, then `pytest`. They use a tiny generated road grid, so they need no download.
- **In Docker:** `Dockerfile` builds an image that runs this API on port 8000, with `maps/` mounted from outside. To run it together with the backend and the UI, see "Run everything in Docker" in the [root README](../README.md#run-everything-in-docker).

## Code Organisation

The code is separated by responsibility so that additional functionality can be added without putting all simulation code into one directory.

### Agents

Each agent type belongs in `agents/`. For example, future agent types can be added as:

```text
agents/
├── vehicle.py
├── pedestrian.py
└── emergency_vehicle.py
```

The Mesa model imports the required agent classes from this package.

### Environment

`environment/road_network.py` isolates OSMnx/NetworkX road-network handling from the Mesa model. This allows the simulation model to work with a clear road-network interface rather than directly managing OSMnx operations.

### Simulation

`simulation/city_model.py` owns the Mesa model. It loads the road network, creates agents, advances the simulation, and collects simulation metrics.

### UI

`ui/app.py` is responsible for visualisation and Solara integration. Simulation logic should remain in the `simulation/` and `agents/` packages rather than being added to the UI.

### Tools

`tools/map_test.py` is a utility for preparing the local road-network data. It is not part of the simulation model itself.

## Current Simulation Behaviour

Each vehicle is represented as a Mesa agent.

A vehicle stores its current road-network node:

```text
Vehicle
   ↓
Current OSM node
   ↓
Connected road nodes
   ↓
Select neighbouring node
   ↓
Move
```

At each simulation step, every vehicle selects one of the connected road-network nodes and moves to it.

The current movement model is intentionally random and is used only to verify that Mesa agents can interact with a real road network.

## Map Representation

OSMnx represents the road network as a NetworkX `MultiDiGraph`.

The graph contains:

- Nodes representing locations/intersections in the road network.
- Edges representing road connections.
- Directed edges representing the direction of travel.
- Geographic coordinates associated with nodes.

The GraphML file preserves this network structure so that the simulation can load the map without repeatedly querying OpenStreetMap.

## Caching

OSMnx uses a local cache when:

```python
ox.settings.use_cache = True
```

is enabled.

The cache stores responses from external OSM/Overpass requests to avoid repeatedly downloading the same data.

The cache is a runtime optimisation and is not part of the simulation's persistent map data.

The following directories are therefore excluded from Git:

```text
cache/
__pycache__/
.venv/
```

## Map Storage and Deployment

For local development, maps are stored in:

```text
maps/
```

For future cloud deployment, map files can be stored in persistent cloud object storage, such as Azure Blob Storage.

A future deployment architecture can therefore use:

```text
Azure Blob Storage
        │
        │ map download
        ▼
Simulation Worker
        │
        ▼
OSMnx / Mesa
        │
        ▼
Simulation State
        │
        ▼
Backend / Frontend
```

The OSMnx cache should remain a local runtime cache rather than being treated as the application's persistent storage.

## Current Limitations

The current implementation is a prototype and does not yet implement:

- Realistic vehicle routing.
- Traffic congestion.
- Road capacity.
- Travel-time modelling.
- Traffic signals.
- Multiple transport modes.
- Scenario configuration from the frontend.
- Persistent simulation state.
- Multi-user simulation management.
- Cloud execution.
- React integration.
- Firebase/Azure integration.
- Real-time simulation updates through an API.

## Planned Development

The simulation engine will be extended incrementally.

### Stage 1 — Current prototype

```text
OSM map
   ↓
GraphML
   ↓
Environment / Road Network
   ↓
Mesa City Model
   ↓
Vehicle agents
   ↓
Solara visualisation
```

### Stage 2 — Realistic movement

Introduce:

- Destination nodes.
- Route calculation.
- Network distances.
- Travel time.
- Vehicle routing.
- Road characteristics.

### Stage 3 — City simulation

Introduce additional agent types and city-level behaviours such as:

- Vehicles.
- Pedestrians.
- Emergency services.
- Traffic congestion.
- Road closures.
- Infrastructure changes.

New agent implementations should be added under `agents/` rather than expanding a single agents module.

### Stage 4 — Backend integration

Connect the simulation engine to the Spring Boot backend so that simulation parameters can be supplied by the application.

```text
React
  ↓
Spring Boot
  ↓
Simulation Engine
  ↓
Mesa
```

### Stage 5 — Cloud execution

Deploy simulation workers to the cloud and use persistent storage for:

- Map data.
- Simulation configurations.
- Simulation results.

A queue-based architecture can subsequently be introduced to manage multiple simulation requests.

## Development Notes

The simulation engine is currently intended to run independently while the simulator architecture is being developed.

The main milestone is to establish a reliable connection between:

```text
Real-world geographic data
        ↓
Agent-based simulation
        ↓
Simulation results
        ↓
Web visualisation
```

The current New Delhi simulation is a proof of concept for this architecture rather than the final city simulation.
