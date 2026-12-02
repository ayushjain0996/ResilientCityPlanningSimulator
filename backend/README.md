# Resilient City Planning Simulator: Backend

This is the backend service of the Resilient City Planning Simulator, built by CS7CS3 Group 11. It is a Spring Boot modular monolith, organised as a hexagonal architecture.

In the overall system:

- A **React UI** on Firebase Hosting calls this backend over REST/JSON, through `/api`.
- **Firebase Authentication** issues the tokens that identify users and their roles.
- **Records** are stored in PostgreSQL with PostGIS.
- Simulations run in a separate **Python Simulation Engine** (Mesa + FastAPI), which the backend calls over HTTP/JSON.
- The five external services (Map Data, Knowledge Base, Shelter Data, Sensor/Data and Inventory/Staff) are called only by the Simulation Engine, never by this backend.

## Tech stack

| | |
|---|---|
| Language | Java 25 |
| Build | Maven, multi-module |
| Framework | Spring Boot 4.0 (the parent POM manages the versions of all Spring and test libraries and plugins) |
| Records | PostgreSQL + PostGIS, through Spring Data JPA and Hibernate Spatial (JTS geometries) |
| Tests | JUnit 5, AssertJ, Mockito, Testcontainers (a real PostGIS database for the application tests) |

Libraries are added when the feature that needs them is implemented, not in advance.

The coding standards for this project, which both developers and AI agents follow, are in [docs/CODING_STANDARDS.md](../docs/CODING_STANDARDS.md). For an overview of the whole repository, see the [root README](../README.md).

## Build and run

Run these commands from the `backend/` folder:

```bash
mvn test                                  # build all modules and run the tests (Docker must be running)
mvn spring-boot:run -pl application -am   # start the backend on http://localhost:8080
mvn package                               # runnable jar: application/target/application-0.0.1-SNAPSHOT.jar
```

`mvn test` needs Docker because the application tests start a throwaway PostGIS container with Testcontainers. Starting the backend needs a PostGIS database; see [Records](#records-postgresql--postgis).

### Environment variables

| Variable | Needed | Meaning |
|---|---|---|
| `FIREBASE_PROJECT_ID` | To run the app (the tests set their own) | The Firebase project that issues the ID tokens. The backend accepts only tokens whose issuer is `https://securetoken.google.com/<id>` and whose audience is `<id>` |
| `CORS_ALLOWED_ORIGINS` | No | Comma-separated browser origins allowed to call `/api`. Defaults to `http://localhost:5173`. Not needed when the UI and the API share one origin (Vite proxy, Firebase Hosting) |
| `ENGINE_BASE_URL` | No | Where the Python Simulation Engine listens. Defaults to `http://localhost:8000` |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | To run the app | The PostGIS database user and password (see [Records](#records-postgresql--postgis)). The app does not start without them or without a running database |

For example, in PowerShell, with PostGIS running as described under [Records](#records-postgresql--postgis): `$env:FIREBASE_PROJECT_ID = "resilient-city-planning"`, then `java -jar application/target/application-0.0.1-SNAPSHOT.jar`.

### Authentication

Every request must carry `Authorization: Bearer <Firebase ID token>`, except `GET /api/health`, which is public on purpose. Spring Security's OAuth2 resource server verifies the token itself (signature, issuer, audience and expiry), using Google's public keys, which it fetches on first use, so the backend needs internet access to Google.

The user's role comes from the custom claim `role` (`PLANNER`, `EMERGENCY_SERVICES_MANAGER` or `AUDITOR`), which is set only on a trusted machine with the Firebase Admin SDK. It becomes the authority `ROLE_<role>`, so a method can use `@PreAuthorize("hasRole('PLANNER')")`. `GET /api/me` returns the caller's `uid`, `email` and `role` from the token.

The rules live in `SecurityConfig` (module `config`), and `MeController` is in `adapter.inbound.web`. The `uid` from the token is what later features should record as "who" for the audit log.

## Simulation Engine link

The backend is the only caller of the Python Simulation Engine (see [simulationEngine/README.md](../simulationEngine/README.md)). The UI asks the backend, the backend asks the engine over HTTP with JSON, and the result travels back the same way.

```
React UI --POST /api/simulations--> backend --POST /simulate--> Simulation Engine
         <------- JSON result ------    |     <---- JSON result ---
                                        +--INSERT--> simulation_run (Records)
```

After the engine answers, `SimulationOrchestrator` saves the run in Records (see [Records](#records-postgresql--postgis)) and then returns the result.

| Part | Where |
|---|---|
| Input, result, saved-run and map records (`SimulationInput`, `SimulationResult`, `SimulationRun`, `VehicleTrack`, `Position`, `RoadNetwork`, `Road`) | `domain.simulation` |
| `RunSimulationUseCase`, `GetRoadNetworkUseCase` (what the backend offers), `RunSimulationPort`, `LoadRoadNetworkPort` (what it needs from the engine) and `SaveRunRecordsPort` (what it needs from Records) | `port.in`, `port.out` |
| `SimulationOrchestrator`, the smallest version of the Simulation Orchestrator, and `RoadNetworkProvider` | `service.orchestration` |
| `SimulationEngineClient` (HTTP client, 5 s connect and 120 s read timeout) | `adapter.outbound.simulation` |
| `SimulationController` (`POST /api/simulations`), `RoadNetworkController` (`GET /api/road-network`) and `SimulationExceptionHandler` | `adapter.inbound.web` |

`GET /api/road-network` returns the roads of the city as lines (`{"roads":[{"positions":[{"latitude":..,"longitude":..}, ...]}, ...]}`), so that the UI can draw the map. Any signed-in user with a role may call it.

`POST /api/simulations` takes `{"seed": 15, "steps": 20, "vehicleCount": 10}` and returns the engine's tracks. Only a **PLANNER** may call it (`403` otherwise). A value out of range is `400`, an engine that cannot be reached or answers badly is `502`, and a run that cannot be saved in Records is `503`, all as Problem Details. The call waits for the result, which suits this small simulation; the asynchronous run API (`202` with a run ID, then polling) replaces it.

## Records (PostgreSQL + PostGIS)

Records are stored in PostgreSQL with the PostGIS extension, which adds map types such as points and polygons. For now it holds the starting districts and every finished simulation run.

### What it does

1. **On startup, Spring creates the tables and loads the starting data.** It runs `schema.sql` (enables PostGIS, creates the `district` table, whose `centre` column is a PostGIS point, and creates the `simulation_run` table) and then `data.sql` (three Dublin districts, `D01` to `D03`). Both scripts are safe to run on every start: they use `IF NOT EXISTS` and `ON CONFLICT DO NOTHING`.
2. **Hibernate checks the tables match the entities** (`spring.jpa.hibernate.ddl-auto=validate`). It never creates or changes tables itself; the SQL scripts own the schema.

3. **Every finished simulation is saved.** After the Simulation Engine answers, `SimulationOrchestrator` saves a row in `simulation_run`: the seed, the steps and vehicle count asked for, how many vehicle tracks came back, and the completion time from the injected `Clock`. The database gives each row its ID. This happens for `POST /api/simulations` (the UI's "Run simulation" button) and for runs taken off the run queue. If the engine fails, nothing is saved.

Nothing in the running backend saves or loads districts yet. The application tests (`ResilientCityPlanningSimulatorApplicationTests`) prove the district and run save paths against a real PostGIS database.

Where the code lives:

| Part | Where |
|---|---|
| The district (ID, name, centre point) | `domain`: `District`, `DistrictId`, `Coordinates` |
| "Save and load districts" | `port.out`: `DistrictRecordsPort`, implemented by `adapter.outbound.persistence.DistrictPersistenceAdapter` |
| The `district` table | `adapter.outbound.persistence`: `DistrictEntity`, `DistrictJpaRepository` |
| A finished run (inputs with seed, vehicles simulated, completion time) | `domain.simulation`: `SimulationRun` |
| "Save a run" | `port.out`: `SaveRunRecordsPort`, implemented by `adapter.outbound.persistence.RunPersistenceAdapter` |
| The `simulation_run` table | `adapter.outbound.persistence`: `RunEntity`, `RunJpaRepository` |
| Table definitions and starting data | `adapter/src/main/resources/ie/tcd/resilientcity/adapter/outbound/persistence/` (`schema.sql`, `data.sql`) |
| Database address and SQL script locations | `application.properties` (`spring.datasource.*`, `spring.sql.init.*`) |
| Database failures | Rethrown as `domain.exception.RecordsAccessException` |

The SQL scripts live in the persistence package, not in `application`, so that SQL doesn't leave `adapter.outbound.persistence`.

### Check it on your computer

You need JDK 25, Maven and Docker Desktop (running).

1. **Run the tests.** Testcontainers starts and removes its own PostGIS container.
   ```bash
   mvn test
   ```
2. **Set the database user and password.** `application.properties` reads them from the `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` environment variables, so no credentials are committed. Copy `.env.example` to `.env`, choose a password, and load it into your terminal. Do this in every new terminal you use for the steps below.
   ```bash
   # macOS / Linux (bash or zsh)
   cp .env.example .env
   set -a; source .env; set +a
   ```
   ```powershell
   # Windows (PowerShell)
   Copy-Item .env.example .env
   Get-Content .env | Where-Object { $_ -match '^[A-Z_]+=' } | ForEach-Object { $name, $value = $_ -split '=', 2; Set-Item "env:$name" $value }
   ```
   If you run the backend from your IDE instead, set the same two variables in its run configuration.
3. **Start PostGIS** in Docker, using the user and password you just loaded. If the name is already in use, run `docker start postgis-demo` instead.
   ```bash
   # macOS / Linux (bash or zsh)
   docker run -d --name postgis-demo -e POSTGRES_DB=resilientcity -e POSTGRES_USER="$SPRING_DATASOURCE_USERNAME" -e POSTGRES_PASSWORD="$SPRING_DATASOURCE_PASSWORD" -p 5432:5432 postgis/postgis:17-3.5
   ```
   ```powershell
   # Windows (PowerShell)
   docker run -d --name postgis-demo -e POSTGRES_DB=resilientcity -e POSTGRES_USER=$env:SPRING_DATASOURCE_USERNAME -e POSTGRES_PASSWORD=$env:SPRING_DATASOURCE_PASSWORD -p 5432:5432 postgis/postgis:17-3.5
   ```
4. **Build the modules, then start the backend** in the same terminal. RabbitMQ is optional here; without it the log shows connection errors for the run queue, but Records still works.
   ```bash
   mvn install -DskipTests
   mvn spring-boot:run -pl application
   ```
5. **Look at the table.** You should see the three starting districts, `D01` to `D03`. The centres are stored as PostGIS points with SRID 4326 (WGS 84):
   ```bash
   # macOS / Linux (bash or zsh)
   docker exec postgis-demo psql -U "$SPRING_DATASOURCE_USERNAME" -d resilientcity -c "SELECT id, name, ST_AsText(centre) FROM district ORDER BY id;"
   ```
   ```powershell
   # Windows (PowerShell)
   docker exec postgis-demo psql -U $env:SPRING_DATASOURCE_USERNAME -d resilientcity -c "SELECT id, name, ST_AsText(centre) FROM district ORDER BY id;"
   ```
   After you run a simulation (needs the Simulation Engine as well), each run appears in `simulation_run`:
   ```bash
   docker exec postgis-demo psql -U "$SPRING_DATASOURCE_USERNAME" -d resilientcity -c "SELECT * FROM simulation_run ORDER BY id;"
   ```
6. **Clean up.** Press `Ctrl+C` in the backend window, then remove the container:
   ```bash
   docker rm -f postgis-demo
   ```

`application.properties` holds no credentials: the backend won't start unless `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` are set. The database address defaults to the local PostGIS container; elsewhere, set `SPRING_DATASOURCE_URL` to override it. Only `.env.example` is committed; never commit a `.env` file.

If it doesn't work:

| Problem | Likely cause |
|---|---|
| `Could not resolve placeholder 'SPRING_DATASOURCE_PASSWORD'` (or `..._USERNAME`) | The variables aren't set in this terminal. Repeat step 2. |
| `password authentication failed` | The container was created with a different password. Remove it (`docker rm -f postgis-demo`) and repeat step 3. |
| `Connection to localhost:5432 refused` | PostGIS isn't running yet, or is still starting. Wait a few seconds. |
| `Port is already allocated` | Another database is using port 5432. Stop it, or map PostGIS to another port (`-p 5433:5432`) and set `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/resilientcity`. |
| `Schema validation: missing table [district]` | The SQL scripts didn't run. Check `spring.sql.init.mode=always` is set. |
| `type "geometry" does not exist` | The database is plain PostgreSQL without PostGIS. Use the `postgis/postgis` image. |
| Tests fail with `Could not find a valid Docker environment` | Docker Desktop isn't running. |

## Run queue (RabbitMQ)

Simulation runs are handed from the backend to the worker through a RabbitMQ queue called `runs`. This section explains what happens and how to check it on your own computer.

### What it does

Think of a restaurant. The backend is the waiter, the queue is the order rail, and the run worker is the cook.

1. Something creates a run and calls `RunQueuePort.enqueueRun`. `RabbitRunQueueAdapter` (the waiter) writes it as a JSON message, for example `{"runId":"77","scenarioId":"5","seed":99}`, and puts it on the `runs` queue.
2. RabbitMQ holds the message until the worker is free. The worker takes **one job at a time** (`spring.rabbitmq.listener.simple.prefetch=1`).
3. `RunWorker` (the cook) receives the message, turns it back into a `QueuedRun` and hands it to `ExecuteRunUseCase`.

Where the code lives:

| Part | Where |
|---|---|
| The run (run ID, scenario ID, seed) | `domain`: `QueuedRun`, `RunId`, `ScenarioId`, `Seed` |
| "Put a run on the queue" | `port.out`: `RunQueuePort`, implemented by `adapter.outbound.messaging.RabbitRunQueueAdapter` |
| "Execute this run" | `port.in`: `ExecuteRunUseCase`, implemented by `service.orchestration.RunExecutor`. It runs the queued run's seed in the Simulation Engine through the same `SimulationOrchestrator` as `POST /api/simulations` (60 steps and 30 vehicles for now, because a queued run carries only its seed) and logs the outcome. The orchestrator saves the run in the `simulation_run` table |
| Taking jobs off the queue | `adapter.inbound.worker.RunWorker` |
| The `runs` queue and the JSON translator | `config.RabbitConfig` |
| Queue name and RabbitMQ address | `application.properties` (`resilientcity.queue.runs`, `spring.rabbitmq.*`) |

### What I proved: a job can travel the whole route. A run goes on the queue, waits, comes out, and reaches the place where the work will happen. The line Executing QueuedRun[...] is the proof it arrived.

### Check it on your computer

You need JDK 25, Maven, Git and Docker Desktop (running).

1. **Run the tests.** They don't need RabbitMQ.
   ```bash
   mvn test
   ```
2. **Start RabbitMQ** in Docker. The first run downloads it. Wait about 20 seconds afterwards. If the name is already in use, run `docker start rabbit-demo` instead.
   ```bash
   docker run -d --name rabbit-demo -p 5672:5672 -p 15672:15672 rabbitmq:4-management
   ```
3. **Build the modules, then start the backend.** The log should show `Created new connection` to `localhost:5672`. That means the worker is connected. Leave it running.
   ```bash
   mvn install -DskipTests
   mvn spring-boot:run -pl application
   ```
4. **Send one run by hand.** Open <http://localhost:15672> and log in with `guest` / `guest`. Go to **Queues and Streams**, click **runs**, then open **Publish message**. Set the property `content_type` to `application/json`, use this payload, and click **Publish message**:
   ```json
   {"runId":"77","scenarioId":"5","seed":99}
   ```
5. **Look at the backend log.** Within a second you should see:
   ```
   Executing QueuedRun[runId=RunId[value=77], scenarioId=ScenarioId[value=5], seed=Seed[value=99]]
   ```
   If the Simulation Engine is running (see [simulationEngine/README.md](../simulationEngine/README.md)), a second line follows when the simulation is done:
   ```
   Run 77 finished: 30 vehicles over 60 steps
   ```
   If the engine is not running, the log shows `Run 77 could not be simulated` with the reason, and the job is finished: it is not put back on the queue.
6. **Clean up.** Press `Ctrl+C` in the backend window, then remove the container:
   ```bash
   docker rm -f rabbit-demo
   ```

If it doesn't work:

| Problem | Likely cause |
|---|---|
| `release version 25 not supported` | Maven is using an older Java. Point `JAVA_HOME` at JDK 25 and open a new terminal. |
| `Cannot connect to the Docker daemon` | Docker Desktop isn't running. |
| `Port is already allocated` | Another program, often an older RabbitMQ container, is using port 5672 or 15672. |
| The log shows connection refused | RabbitMQ is still starting. Wait 20 seconds. |
| Message published but nothing in the log | Check that `content_type` is exactly `application/json`. |

Not yet covered: failed jobs. Retries with a limit and a dead-letter queue are future work.

---

## Hexagonal architecture

### The idea

The **hexagon** is the inside of the application: the domain model, the ports, and the services that hold the business rules and coordinate planning and simulation. It doesn't know about HTTP, databases, Spring or the Python engine.

Everything outside, such as the UI, the database and the Simulation Engine, connects to the hexagon through **ports** and **adapters**:

- A **port** is an interface that the hexagon owns. It describes, in business terms, something the hexagon offers or something it needs.
- An **adapter** is the technology-specific code that connects one port to the outside world, such as a REST controller or a JPA repository.

There are two kinds of each:

| | Input (driving) side | Output (driven) side |
|---|---|---|
| Who starts the call | The outside world calls the hexagon | The hexagon calls the outside world |
| Port | `port.in`: what the backend offers, e.g. `startRun`, `savePlanVersion` | `port.out`: what the backend needs, e.g. `saveRunRecords`, `runSimulation` |
| Implemented by | Services in the `service` module | Adapters in `adapter.outbound` |
| Called by | Adapters in `adapter.inbound`, e.g. REST controllers | Services in the `service` module |
| Examples | REST API for the UI, the run worker | Records (PostgreSQL), Simulation Engine client |

### The dependency rule

All dependencies point **inwards**, towards the domain. The domain depends on nothing, the ports depend only on the domain, and nothing in the core depends on an adapter.

```
                      domain        records, POJOs, enums
                        ▲
                        │
                       port         interfaces only
                      ▲    ▲
                      │    │
                service    adapter
                   ▲          ▲
                config ───────┤  runtime scope only
                   ▲          │
             application ─────┘  runtime scope only
```

On the output side this works by **dependency inversion**. A service needs Records, but it doesn't depend on the Records code. Instead:

1. The `port` module defines an interface such as `SaveRunRecordsPort` in `port.out`.
2. The service only uses that interface.
3. The persistence adapter implements the interface.
4. At runtime, Spring passes the adapter in as the implementation.

So the database code depends on the core, not the other way round.

### Why we structure it this way

- **We can replace technologies.** The database, the simulation engine or the API style can change without touching the business rules.
- **The core is easy to test.** `domain`, `port` and `service` are plain Java, so their tests run in milliseconds with fake ports, without Spring, a database or the Python service.
- **The architecture document maps directly onto the code.** Each functional component (Plan Manager, Validator, Orchestrator, Analyser, Records and so on) has one obvious home.
- **Mistakes are caught by the compiler, not code review.** See the next section.

### How Maven enforces the rules

Each layer is a separate Maven module, so a dependency that breaks the rule fails to compile:

| Module | Compile-time dependencies | Spring? | What it can't do |
|---|---|---|---|
| `domain` | none | No | Import Spring, ports, adapters or anything else in the project |
| `port` | `domain` | No | Import Spring, services or adapters |
| `service` | `domain`, `port` | No | Import Spring or adapter classes |
| `adapter` | `domain`, `port` | Spring Framework only (`spring-webmvc`, `spring-rabbit`, `spring-data-jpa`) | Import services; it goes through ports instead |
| `config` | `domain`, `port`, `service` (plus `adapter` at **runtime** only) | Spring Framework only (`spring-context`) | Reference adapter classes; beans are wired against port interfaces |
| `application` | `config` (plus `adapter` at **runtime** only) | Spring Boot (`spring-boot-starter-web`, `-amqp`, `-data-jpa`) | Not applicable; it only starts the app |

**Runtime scope:** `config` and `application` depend on `adapter` with `<scope>runtime</scope>`. The adapters are on the classpath when the app runs, so Spring finds and wires them, but they're absent at compile time, so no code there can import an adapter class.

### What each core module may contain

Maven controls which modules can see each other, but not what kind of type goes in each one. These two rules are conventions that code review must check:

| Module | Allowed | Not allowed |
|---|---|---|
| `domain` | `record`s, POJOs (fields, constructors, getters/setters, `equals`/`hashCode`/`toString`), `enum`s, compact-constructor checks that reject invalid values, and all of the project's exceptions (in `domain.exception`) | Business logic, calculations, interfaces, framework annotations (Spring, JPA, Jackson) |
| `port` | `interface`s only, whose method signatures use `domain` types | Classes, records, enums, default methods containing logic |

Business rules, such as resilience scoring, fairness measures, shortfall detection and deciding when a result is Partial or Flagged, belong in `service`, not `domain`.

### Design decisions

- **The ports are a separate module, not part of `service`.** The adapters need the ports and the application needs the adapters, so ports inside `service` would create a circular dependency between Maven modules. Keeping them apart from `domain` also separates the data (`domain`) from the contracts (`port`).
- **`domain` holds data only.** All behaviour lives in `service`, so the model stays simple to create, compare and pass between layers.
- **All adapters are in one module, split into `adapter.inbound` and `adapter.outbound`.** The names avoid `in` and `out` because `in` is a reserved word in Java.
- **Only `application` depends on Spring Boot.** `adapter` and `config` use plain Spring Framework libraries (`spring-webmvc`, `spring-context`), so they are ordinary libraries. The Spring Boot starters, which bring auto-configuration and the embedded Tomcat server, belong in `application` only. When a feature needs a new technology, add the plain library (e.g. `spring-data-jpa`) to the module that uses it, and the matching starter (e.g. `spring-boot-starter-data-jpa`) to `application`. This also stops IDE tools such as the Spring Boot Dashboard from listing `adapter` and `config` as runnable apps.
- **Services have no Spring annotations.** `config` registers them as `@Bean`s, so the service code stays plain Java.
- **The main class is in the root package `ie.tcd.resilientcity`,** even though it lives in the `application` module. Spring only scans the main class's package and the ones below it, so this lets it find `config.*` and `adapter.*` automatically.

---

## Modules

The root package is `ie.tcd.resilientcity`.

### `domain`: the data model

Package: `ie.tcd.resilientcity.domain`

Records, POJOs and enums only. They describe plans and plan versions, scenarios and their inputs, simulation runs with their seeds, run results, evaluations, reviews, and the user roles (Planner, Emergency Services Manager, Auditor). No business logic, apart from compact-constructor checks that reject invalid values.

The `domain.exception` package holds every exception class in the project. No other module defines its own exceptions.

### `port`: the contracts of the hexagon

Package: `ie.tcd.resilientcity.port`

Interfaces only, using `domain` types in their signatures.

| Package | Contents |
|---|---|
| `port.in` | **Input ports.** Plan Manager operations (`setScenarioInputs`, `savePlanVersion`, `recordFinalisation`, `saveReview`, `markFlagged`), the Simulation Orchestrator's `startRun`, and the `startAssessment` interface shared by every use-case manager |
| `port.out` | **Output ports.** Records (`saveRunRecords`, `saveMapData`, `loadMapData`, plan versions, audit log), the run queue, and the Simulation Engine's `runSimulation` |

The five external services have no ports here because the Simulation Engine calls them, not the backend.

### `service`: the backend's functional components

Package: `ie.tcd.resilientcity.service`

These classes implement the input ports and contain all the business rules, working on `domain` objects. They reach the outside world only through output ports.

| Component | Responsibility |
|---|---|
| **Plan Manager** | Stores scenario inputs and plan versions, records finalisations and reviews, and is the single entry point for simulation requests |
| **Validator** | Checks inputs before any run starts and marks missing data as Partial. It never starts a run itself |
| **Simulation Orchestrator** | Routes validated requests to the right use-case manager, sends runs to the Simulation Engine, saves them with their seeds in Records, and passes results to the Analyser |
| **Analyser** | Evaluates run results, calculates KPIs and finds shortfalls |
| **Use-case managers** | One sub-package per use case (UC-01, UC-02 and UC-04 to UC-12), each implementing the common `startAssessment` interface |

### `adapter`: connections to the outside world

Package: `ie.tcd.resilientcity.adapter`

| Package | Role |
|---|---|
| `adapter.inbound.web` | The REST/JSON API that the React UI calls through Firebase Hosting. It exposes the UI's requests (`submitGrowthRequest`, `submitScoringRequest`, `revisePlan`, `finalisePlan`, `submitReview`, …) and the run-status endpoint the UI polls. It also holds the backend part of the **Authenticator**, which checks the Firebase token and the user's role on every request. Controllers call input ports only, never outbound adapters directly |
| `adapter.inbound.worker` | The run worker. It listens to the RabbitMQ `runs` queue, one job at a time (`prefetch=1`), turns each message into a `QueuedRun` and hands it to the `ExecuteRunUseCase` input port |
| `adapter.outbound.persistence` | The **Records** component on PostgreSQL + PostGIS. It stores plans and plan versions, scenario inputs, runs with their inputs, seeds and results, map data saved by the UI, reviews, and the audit log. It converts between domain objects and storage models, and storage-specific types such as JPA entities must not leak outside this package. So far it holds districts (`DistrictPersistenceAdapter`) and finished simulation runs (`RunPersistenceAdapter`), and its table scripts are in the matching resources folder |
| `adapter.outbound.messaging` | Puts runs on the RabbitMQ `runs` queue. `RabbitRunQueueAdapter` implements `RunQueuePort` and sends a JSON `RunMessage` (run ID, scenario ID, seed) |
| `adapter.outbound.simulation` *(planned)* | The HTTP/JSON client for the Python Simulation Engine |

### `config`: Spring wiring

Package: `ie.tcd.resilientcity.config`

`@Configuration` classes that register the plain-Java services as Spring beans. Each service's dependencies are declared as output-port interfaces, and Spring injects the matching adapter at runtime. This is also where cross-cutting setup goes, such as the security and role rules for the Authenticator, CORS and JSON settings. `RabbitConfig` declares the durable `runs` queue and the JSON message converter.

### `application`: entry point

Package: `ie.tcd.resilientcity`

The `@SpringBootApplication` class and `application.properties`. This module builds the runnable jar that is deployed as the backend container on Cloud Run.

---

## Adding a feature

For example, to add a use case:

1. **Domain:** add the records, POJOs or enums the use case needs. No logic.
2. **Port:** add an input port interface for the operation in `port.in`, and output port interfaces in `port.out` for anything the use case needs from outside.
3. **Service:** implement the input port in `service.usecase.<name>`, putting the business rules here and using only output ports. Unit-test it with fake ports.
4. **Adapter:** add a controller in `adapter.inbound.web` that calls the input port. Implement any new output ports in `adapter.outbound.*`, annotated with `@Component` or `@Repository`.
5. **Config:** register the service as a `@Bean`, taking its output ports as parameters.
6. **Dependencies:** add a library to the module that needs it, at the point you need it. Use plain Spring Framework libraries in `adapter` and `config`, and put Spring Boot starters in `application` only.
