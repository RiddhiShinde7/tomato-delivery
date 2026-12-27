# Running locally

Docker runs everything, including Java, Node, MySQL and Redis, so the steps are nearly the same on every system.

1. [Install Docker](#1-install-docker)
2. [Get the code](#2-get-the-code)
3. [Start the app](#3-start-the-app)
4. [Turn on AI answers](#4-turn-on-ai-answers-optional) (optional)

You need about 4 GB of free memory and 5 GB of free disk space. Ports 8080, 3306 and 6379 must be free.

> Tested on macOS with Apple silicon. The images are also published for Intel and AMD processors, but the Windows and
> Linux steps have not been run yet.

## 1. Install Docker

### Windows

1. Install [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/). Keep **Use WSL 2** selected
   if it asks, and restart if prompted.
2. Open Docker Desktop and wait until it says the engine is running.

Run the commands in this guide in PowerShell.

### macOS

1. Install [Docker Desktop](https://docs.docker.com/desktop/setup/install/mac-install/). Choose the version for your
   chip: Apple silicon or Intel.
2. Open Docker Desktop and wait until it says the engine is running.

[Colima](https://github.com/abiosoft/colima) works too. Give it at least 3 GB of memory:

```bash
colima start --cpu 2 --memory 4
```

### Linux

1. Install [Docker Engine](https://docs.docker.com/engine/install/) for your distribution, including the Compose plugin.
2. Allow your user to run Docker, then sign out and in again:

   ```bash
   sudo usermod -aG docker $USER
   ```

   Members of this group effectively have administrator rights. If you do not want that, put `sudo` before each
   `docker` command instead.

### Check it

Both commands should answer without an error:

```bash
docker info
```

```bash
docker compose version
```

## 2. Get the code

```bash
git clone https://github.com/ganeshp0001/tomato.git
```

```bash
cd tomato
```

Without Git, use **Code > Download ZIP** on GitHub, extract it, and open a terminal in that folder.

## 3. Start the app

```bash
docker compose up --build
```

The first start downloads and builds everything, which can take several minutes. It is ready when the log says
`Started TomatoApplication`.

| Open | For |
|---|---|
| http://localhost:8080 | The website. Use "Quick sign-in" to try each role |
| http://localhost:8080/docs | The API docs |
| http://localhost:8080/actuator/health | The health check, which should say `UP` |

To see a whole delivery, follow [Try a delivery](../README.md#try-a-delivery).

## 4. Turn on AI answers (optional)

Without a key, support answers from templates. To use Gemini:

1. Create a free key at https://aistudio.google.com/apikey.
2. Copy the example settings.

   Windows:

   ```powershell
   Copy-Item .env.example .env
   ```

   macOS and Linux:

   ```bash
   cp .env.example .env
   ```

3. Open `.env` in a text editor and put the key after `AI_API_KEY=`. Leave the database passwords as they are, because
   MySQL only reads them the first time it starts.
4. Start the app again with `docker compose up`.

Git ignores `.env`. Never commit it.

## Everyday commands

| To | Run |
|---|---|
| Stop, keeping the data | `Ctrl+C`, then `docker compose down` |
| Start in the background | `docker compose up -d` |
| Read the logs | `docker compose logs -f app` |
| Apply code changes | `docker compose up -d --build` |
| Run the load test | `docker compose run --rm simulator` |
| **Delete all data** and start again | `docker compose down -v` |

## Run the tests

Docker must be running. The backend tests also need JDK 17, and the frontend tests need Node 22.

| | Windows (PowerShell) | macOS and Linux |
|---|---|---|
| Backend | `cd backend; .\gradlew.bat test` | `cd backend && ./gradlew test` |
| Frontend | `cd frontend; npm install; npm test` | `cd frontend && npm install && npm test` |

Run each from the project's main folder. See [Testing](testing.md) for more. To change code and see it reload, follow the
[contributing guide](../CONTRIBUTING.md#set-up); on Windows, use `.\gradlew.bat` where it says `./gradlew`.

## Troubleshooting

| Problem | Fix |
|---|---|
| `Cannot connect to the Docker daemon` | Docker is not running. Open Docker Desktop, or on Linux run `sudo systemctl start docker` |
| `permission denied` for the Docker socket (Linux) | Do the `usermod` step above, then sign out and in again |
| `port is already allocated` | Another program uses 8080, 3306 or 6379, often a MySQL installed earlier. Stop it, then start again |
| Docker Desktop will not start on Windows | Run `wsl --update` and restart. If it mentions virtualization, turn that on in the BIOS settings |
| `./gradlew: not found` during the build (Windows) | The file has Windows line endings. Clone the project again; `.gitattributes` prevents this |
| `Access denied for user 'tomato'` | The password in `.env` changed after the first start. Change it back, or delete all data with `docker compose down -v` |
| The app stops with exit code 137 | Docker ran out of memory. Give it at least 4 GB |
