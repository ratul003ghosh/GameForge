# PLAYVERSE

> **Extensible, Multi-World Multiplayer Gaming Platform**

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen.svg)]()
[![Java](https://img.shields.io/badge/Java-21%2B-orange.svg)]()
[![Maven](https://img.shields.io/badge/Maven-3.9%2B-blue.svg)]()
[![Gradle](https://img.shields.io/badge/Gradle-8%2B-blue.svg)]()
[![GitHub](https://img.shields.io/badge/Repo-ratul003ghosh%2FPLAYVERSE-purple.svg)](https://github.com/ratul003ghosh/PLAYVERSE)

---

## 🌟 Vision & Architecture

**PlayVerse** is an evolving multiplayer game platform. Its number of worlds and games is **never fixed**.

The repository is architected following clean separation of concerns, dynamic manifest discovery, and Java SPI (`ServiceLoader`):
- **No hardcoded game or world enums**: Worlds and games use validated string identifiers (`WorldId`, `GameId`).
- **Dynamic Manifests**: Every world provides a `world.json`, and every game provides a `game.json`.
- **SPI Provider Model**: Game implementations register via `META-INF/services/com.playverse.api.GameProvider`.
- **Zero source changes to configure**: Changing a game's display name, moving it between worlds, or temporarily disabling it only requires editing its manifest JSON.

---

## 📂 Repository Structure

```
PLAYVERSE/
├── settings.gradle            # Gradle multi-module root
├── build.gradle               # Gradle build configuration
├── pom.xml                    # Maven parent POM managing all modules
├── docs/                      # Architectural & game design documentation
│   ├── ARCHITECTURE.md        # Deep architectural specifications
│   ├── GIT_WORKFLOW.md        # Branching, PR, and commit conventions
│   ├── worlds/                # World specs and world-template.md
│   └── game-design/           # Game design documents and game-template.md
├── playverse-shared/          # Common value objects, models, and protocols
├── playverse-game-api/        # Contracts (MiniGame, GameProvider, GameRegistry, WorldRegistry)
├── playverse-games/           # Game implementations (pen-fight, tic-tac-toe, etc.)
│   └── src/main/resources/
│       ├── META-INF/services/ # Java SPI registrations
│       ├── worlds/            # world.json manifests
│       └── games/             # game.json manifests
├── playverse-server/          # Spring Boot WebSocket + TCP game server & web client
└── playverse-desktop/         # Desktop Swing client and launcher
```

---

## 🚀 Building & Running

### Prerequisites
- **JDK 21** or later
- **Maven 3.9+** or **Gradle 8+**

### 1. Build and Run Tests
```bash
# Using Maven:
mvn clean test

# Using Gradle:
gradle test
```

### 2. Start the Server
```bash
# Using Maven:
mvn spring-boot:run -pl playverse-server

# Or run the packaged jar:
java -jar playverse-server/target/playverse-server-1.0.0.jar
```
The game server starts with:
- **Web UI & Static Client**: `http://localhost:8080`
- **Real-time WebSockets**: `ws://localhost:8080/ws`
- **Native TCP Socket**: `localhost:5050`

### 3. Launch Desktop Client
```bash
# Using Maven:
mvn compile exec:java -pl playverse-desktop -Dexec.mainClass="com.playverse.desktop.DesktopClientApp"
```

---

## ➕ Adding a New Game Without Touching Build Files

1. Add your package under `playverse-games/src/main/java/com/playverse/games/<game-name>`
2. Implement `MiniGame` and `GameProvider`.
3. Register the provider in `playverse-games/src/main/resources/META-INF/services/com.playverse.api.GameProvider`.
4. Add your manifest at `playverse-games/src/main/resources/games/<game-name>/game.json`.

Done! PlayVerse automatically registers, validates, and renders the game in the launcher and lobby.
