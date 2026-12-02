Docker Desktop is installed and the whole stack is running from ⁠ compose.yaml ⁠. The queue path works end to end against a real RabbitMQ, which had only been unit-tested before. I haven't tried signing in through the browser, because I don't have your test account's password.

## Install
•⁠  ⁠There was no ⁠ winget ⁠, so I downloaded the installer from docker.com. Its signature checked out as Docker Inc, and I installed Docker 29.10.1 with the WSL 2 backend.
•⁠  ⁠The installer needed administrator rights, so Windows asked you to approve a UAC prompt. It went through.

## What's running
All five containers are up, and the four with health checks report healthy. The UI is at http://localhost:8080 and the RabbitMQ console is at http://localhost:15672 (login ⁠ guest ⁠ / ⁠ guest ⁠).

| Link | Result |
|---|---|
| UI → backend | ⁠ /api/health ⁠ returns ⁠ {"status":"UP"} ⁠ through nginx. |
| Auth | ⁠ /api/road-network ⁠ and ⁠ /api/me ⁠ return 401 without a token. |
| Backend → PostGIS | The ⁠ district ⁠ table has D01 City Centre, D02 Docklands and D03 Rathmines. |
| RabbitMQ → backend → engine | I published ⁠ {"runId":"77","scenarioId":"5","seed":99} ⁠ to queue ⁠ runs ⁠. The backend logged ⁠ Run 77 finished: 30 vehicles over 60 steps ⁠. The engine logged ⁠ POST /simulate 200 ⁠. |

The backend needs about 40 seconds to start. Until then nginx returns a 502, which is what I saw on my first check.

## Changes on your machine
•⁠  ⁠*Branch:* you are now on a local branch ⁠ ayush/docker-thin-slice ⁠, tracking Ayush's branch. I made no commits. Switch back with ⁠ git checkout Aarav-Engine-Link ⁠. Your ⁠ CLAUDE.md ⁠ change and ⁠ simulator/ ⁠ came along untouched.
•⁠  ⁠*⁠ .env ⁠:* I created ⁠ .env ⁠ from the ⁠ VITE_FIREBASE_* ⁠ values in your ⁠ frontend/.env.local ⁠ and set a random database password. It is git-ignored.
•⁠  ⁠*Map:* the existing ⁠ simulationEngine/maps/new_delhi_drive.graphml ⁠ was reused, so the download step wasn't needed.

## Your part
Open http://localhost:8080, sign in as the Planner, and press Run. That is the one link I couldn't test.

To stop everything, run ⁠ docker compose down ⁠ in the repo folder. It keeps the database, and ⁠ down -v ⁠ deletes it. Docker holds port 8080 while it runs, so the Vite dev server and the local backend from the handoff can't run at the same time.