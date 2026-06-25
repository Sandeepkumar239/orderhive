# 04 — Prerequisites (what to install before running OrderHive)

You only need **three** things. Everything else (Postgres, Kafka, MailHog, etc.) is downloaded automatically as Docker images the first time you run the project.

| # | Tool | Why | Minimum version |
|---|------|-----|-----------------|
| 1 | **Java** | To build the Java code | 17 (LTS) |
| 2 | **Docker Desktop** (or Docker Engine + Compose on Linux) | To run Postgres, Kafka, and all 5 services in containers | 24+ with Compose v2 |
| 3 | **Git** | To clone the repo | any recent |

Maven is **not** required — the project ships with `mvnw` (Maven Wrapper) which downloads the right Maven version for you.

Total disk needed: **≈ 5 GB** (mostly Docker images).
Total RAM needed: **≈ 4 GB free** while the full stack runs.

---

## Windows

### 1. Java 17

Easiest: install **Eclipse Temurin 17** (an open-source build of Java).

1. Go to <https://adoptium.net/temurin/releases/?version=17>
2. Pick **Windows → x64 → JDK 17 → .msi installer**.
3. Run the installer. ✅ Tick the "Set JAVA_HOME" box.
4. Open a **new** PowerShell window and check it works:

```powershell
java -version
```

You should see something like `openjdk version "17.0.x"`.

### 2. Docker Desktop

1. Download from <https://www.docker.com/products/docker-desktop/>.
2. Run the installer (it will reboot once and may need WSL2 to be enabled — the installer guides you).
3. Start Docker Desktop. Wait for the whale icon in the system tray to stop animating.
4. Verify:

```powershell
docker --version
docker compose version
```

### 3. Git

1. Download from <https://git-scm.com/download/win>.
2. Run installer with defaults.
3. Verify:

```powershell
git --version
```

---

## macOS

The fastest way is with [Homebrew](https://brew.sh):

```bash
# Install Homebrew (skip if you already have it)
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"

# Java 17 + Docker + Git
brew install temurin@17 git
brew install --cask docker
```

After installing Docker Desktop you must **launch it once** from `/Applications` so it starts the daemon.

Verify:

```bash
java -version
docker --version
docker compose version
git --version
```

---

## Linux (Ubuntu / Debian)

```bash
# Java 17
sudo apt update
sudo apt install -y openjdk-17-jdk

# Docker Engine + Compose plugin
sudo apt install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] \
  https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

# Add yourself to the docker group so you don't need sudo
sudo usermod -aG docker $USER
newgrp docker

# Git
sudo apt install -y git
```

Verify:

```bash
java -version
docker --version
docker compose version
git --version
```

---

## How to check you're set

Run all four:

```
java -version
docker --version
docker compose version
git --version
```

If all four print a version, you are ready.

---

## Optional but handy

| Tool | Why you might want it |
|---|---|
| **Postman** ([postman.com/downloads](https://www.postman.com/downloads/)) or **Insomnia** | A nicer way to fire HTTP requests than typing curl. We ship a ready-made Postman collection — see [`11-POSTMAN-GUIDE.md`](11-POSTMAN-GUIDE.md). |
| **psql** (Postgres client) | If you want to peek into the database manually. On Windows it comes with the Postgres installer; on Mac `brew install libpq`; on Ubuntu `sudo apt install postgresql-client`. |
| **kcat** (formerly `kafkacat`) | Tail Kafka topics from the command line. `brew install kcat` on Mac, `sudo apt install kafkacat` on Ubuntu. |
| **An IDE** like IntelliJ IDEA Community (free) or VS Code with the Java extension pack | If you want to read or modify the code. |

---

## Where to go next

Now that everything is installed → [`05-RUNNING-THE-PROJECT.md`](05-RUNNING-THE-PROJECT.md)
