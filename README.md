# Resilient City Planning Simulator

The Resilient City Planning Simulator, built by CS7CS3 Group 11. This repository holds the backend, the frontend and the Python Simulation Engine.

## Repository layout

| Folder | What it is | Docs |
|---|---|---|
| `backend/` | Spring Boot modular monolith (Java 25, Maven multi-module, hexagonal architecture) | [backend/README.md](backend/README.md) |
| `frontend/` | React UI (Vite + TypeScript + npm), served by Firebase Hosting | [frontend/README.md](frontend/README.md) |
| `simulationEngine/` | Python Simulation Engine (Mesa + OSMnx, with a FastAPI HTTP API that the backend calls) | [simulationEngine/README.md](simulationEngine/README.md) |
| `tools/set-role/` | Small script that assigns a user's role (a Firebase custom claim) | [tools/set-role/README.md](tools/set-role/README.md) |
| `docs/` | Coding standards, review instructions and the pull request template | See below |
| `compose.yaml`, `.env.example` | Runs every part together in Docker | [Run everything in Docker](#run-everything-in-docker) |

## Contributing

- [docs/CODING_STANDARDS.md](docs/CODING_STANDARDS.md): the coding standards for the whole repository, followed by developers and AI agents.
- [docs/REVIEW.md](docs/REVIEW.md): how to review a branch, written for AI agents and also usable as a checklist by developers.
- [docs/PULL_REQUEST_TEMPLATE.md](docs/PULL_REQUEST_TEMPLATE.md): the pull request description. GitHub fills new pull requests with it.
- [AGENTS.md](AGENTS.md): the entry point for AI agents, pointing to the documents above.

## How the pieces talk

```
React UI ──/api──▶ Backend ──HTTP/JSON──▶ Python Simulation Engine ──▶ five external services
(Firebase Hosting)  (Cloud Run)                                        (Map Data, Knowledge Base,
                       │                                                Shelter Data, Sensor/Data,
                       ▼                                                Inventory/Staff)
              PostgreSQL + PostGIS
```

- The UI calls the backend only through `/api`. In production Firebase Hosting forwards `/api` to the backend; locally the Vite dev server proxies it to `http://localhost:8080`.
- Firebase Authentication issues the tokens that identify users and their roles.
- Only the Simulation Engine calls the external services. The UI also fetches Map Data directly.

## Quick start

Backend (Java 25, Maven, Docker running for the database tests), from `backend/`:

```bash
mvn test
```

Frontend (Node 22, see `frontend/.nvmrc`), from `frontend/`:

```bash
npm install
npm run dev      # http://localhost:5173, /api proxied to the backend on :8080
npm test
```

See each part's README for the full set of commands.

## Run everything in Docker

`compose.yaml` builds an image for each of our parts and starts them together with the services they need. You need only Docker Desktop (running) and Git: no Java, Node or Python on your machine.

| Container | Image | What it does | Reachable from your machine |
|---|---|---|---|
| `frontend` | Built from `frontend/Dockerfile` | nginx serves the built UI and forwards `/api` to the backend, so the UI and the API share one origin, as CloudFront does in the deployed system | Yes, <http://localhost:8080> |
| `backend` | Built from `backend/Dockerfile` | The Spring Boot backend | No |
| `engine` | Built from `simulationEngine/Dockerfile` | The Simulation Engine's HTTP API. It reads the map from `simulationEngine/maps`, mounted read-only | No |
| `postgres` | `postgis/postgis:17-3.5` | Records | No |
| `rabbitmq` | `rabbitmq:4-management` | The run queue | Only its console, <http://localhost:15672> (`guest` / `guest`) |

```
browser ──▶ frontend (nginx) ──/api──▶ backend ──HTTP/JSON──▶ engine
                                         │  ▲
                                   JDBC  │  │ consume runs
                                         ▼  │
                                    postgres  rabbitmq
```

The containers find each other by name on a private Compose network (for example, the backend calls `http://engine:8000`).

### First time

1. **Fill in the settings.** Copy `.env.example` to `.env` (Git ignores it) and fill it in: the Firebase values (see [docs/auth.md](docs/auth.md)) and a database password of your choice.
   ```bash
   # macOS / Linux
   cp .env.example .env
   ```
   ```powershell
   # Windows (PowerShell)
   Copy-Item .env.example .env
   ```
2. **Download the map** into `simulationEngine/maps` (Git ignores it). This runs the engine's download tool in a one-off container and takes about a minute:
   ```bash
   docker compose run --rm map-download
   ```
3. **Build and start everything:**
   ```bash
   docker compose up --build -d --wait
   ```
   The first build takes several minutes. Open <http://localhost:8080> and sign in.

### Check that the parts talk to each other

| Link | How to check | Expected |
|---|---|---|
| UI → backend | `curl http://localhost:8080/api/health` | `{"status":"UP"}` |
| Backend → PostGIS | `docker compose exec postgres psql -U resilientcity -d resilientcity -c "SELECT id, name FROM district;"` | The three starting districts, `D01` to `D03` |
| UI → backend → engine | Sign in as a planner and press "Run simulation" | Vehicles drive around the map |
| UI → backend → PostGIS | After pressing "Run simulation", run `docker compose exec postgres psql -U resilientcity -d resilientcity -c "SELECT * FROM simulation_run ORDER BY id;"` | One row per run, with the seed, steps and vehicle count you chose, the vehicles simulated and the completion time (UTC) |
| RabbitMQ → backend → engine | Publish `{"runId":"77","scenarioId":"5","seed":99}` to the `runs` queue in the RabbitMQ console (see [backend/README.md](backend/README.md#check-it-on-your-computer-1), step 4), then `docker compose logs backend` | `Run 77 finished: 30 vehicles over 60 steps` |

### Everyday commands

```bash
docker compose ps                 # which containers are running and healthy
docker compose logs -f backend    # follow one container's log
docker compose up --build -d      # rebuild and restart after changing code
docker compose down               # stop everything; the database is kept
docker compose down -v            # stop everything and delete the database
```

The `VITE_*` values are written into the UI when its image is built, so run `docker compose up --build` after changing them.

| Problem | Likely cause |
|---|---|
| `Set FIREBASE_PROJECT_ID in .env` (or `POSTGRES_PASSWORD`) | `.env` is missing or the value is empty. See step 1. |
| `Port is already allocated` | Something else uses port 8080 or 15672, often the backend started with Maven. Stop it, or set `UI_PORT` or `RABBITMQ_CONSOLE_PORT` in `.env`. |
| `password authentication failed` in the backend log | The database was created with a different password. Run `docker compose down -v` and start again. |
| The map says "not available" | `simulationEngine/maps` has no map. Repeat step 2. |
| Sign-in fails | The `VITE_FIREBASE_*` values are missing or wrong. Fix `.env`, then rebuild with `docker compose up --build -d`. |
