# PlayVerse Platform Architecture

## Executive Overview

**PlayVerse** is an extensible, multi-world multiplayer game platform designed from the ground up to evolve over time. Unlike traditional game suites with hardcoded game selections and rigid enums, PlayVerse allows adding, removing, updating, or relocating games across worlds simply by providing a JSON manifest and a GameProvider implementation—requiring **zero changes** to settings.gradle, parent POMs, or switch statements.

---

## High-Level Architecture Diagram

```
+--------------------------------------------------------------------------+
|                            PlayVerse Launcher                            |
|             (playverse-desktop Swing UI / playverse-server Web)          |
+------------------------------------+-------------------------------------+
                                     |
                                     v
                       +---------------------------+
                       |    PlayVerse Game API     |
                       |  - WorldRegistry (JSON)   |
                       |  - GameRegistry (JSON+SPI)|
                       |  - MiniGame Contract      |
                       +-------------+-------------+
                                     |
               +---------------------+---------------------+
               |                     |                     |
               v                     v                     v
      +-----------------+   +-----------------+   +-----------------+
      |  Pen Fight SPI  |   | Tic-Tac-Toe SPI |   |  Dots&Boxes SPI |
      | (playverse-game)|   | (playverse-game)|   | (playverse-game)|
      +-----------------+   +-----------------+   +-----------------+
```

---

## Core Modules

| Module | Purpose | Stability |
|---|---|---|
| `playverse-shared` | Common models, protocols, value objects (`GameId`, `WorldId`, `PlayerId`), network envelope, utilities | High |
| `playverse-game-api` | Contracts (`MiniGame`, `GameProvider`, `GameContext`, `GameConfig`, `GameResult`), registries (`WorldRegistry`, `GameRegistry`) | High |
| `playverse-games` | Independent game packages (`penfight`, `tictactoe`, `dotsboxes`, `bingo`), manifests (`games/*.json`), SPI services | High / Extensible |
| `playverse-server` | Spring Boot engine, WebSockets, TCP server, room orchestration, web client hosting | Stable |
| `playverse-desktop` | Cross-platform desktop Swing launcher and canvas renderer | Stable |

---

## Dynamic Registries

### 1. Dynamic World Registry (`WorldRegistry`)
Discovers worlds by scanning `worlds/**/world.json` manifests on the classpath:
```json
{
  "id": "rewind-row",
  "name": "Rewind Row",
  "subtitle": "The Nostalgia Playground",
  "description": "Relive classroom breaks and tabletop classics with paper, pens, and school desks.",
  "enabled": true,
  "order": 1,
  "entryScene": "rewind_row_hub",
  "assetPath": "assets/worlds/rewind-row",
  "gameIds": ["pen-fight", "tic-tac-toe", "dots-boxes", "bingo"]
}
```

### 2. Dynamic Game Registry (`GameRegistry`)
Discovers game metadata from `games/**/game.json` manifests and matches each to its implementation using Java's standard `ServiceLoader` SPI mechanism (`GameProvider`):
```json
{
  "id": "pen-fight",
  "name": "Pen Fight",
  "description": "Turn-based multiplayer tabletop battle flicking customized pens on various desks.",
  "worldId": "rewind-row",
  "enabled": true,
  "category": "NOSTALGIA",
  "gameType": "PHYSICS",
  "providerId": "pen-fight-provider",
  "assetPath": "assets/games/pen-fight",
  "difficultyLevels": ["EASY", "NORMAL", "HARD"],
  "supportedModes": ["SINGLE_PLAYER", "MULTIPLAYER"]
}
```

### 3. Graceful Resilience
- If a game manifest has `"enabled": false`, the game is gracefully hidden from the UI.
- If a manifest references a `providerId` that has not been installed yet, the platform logs a clear warning without throwing exceptions or crashing.
- To rename a game or move it to a different world, edit its `game.json` manifest. No Java source modification is required.

---

## How to Add a New Game in 3 Simple Steps

1. **Create Package**: Add a package in `playverse-games` (e.g. `com.playverse.games.spaceraid`).
2. **Implement Contracts**:
   - Create `SpaceRaidGame implements MiniGame`.
   - Create `SpaceRaidProvider implements GameProvider` returning `providerId = "space-raid-provider"`.
   - Add the provider class name to `playverse-games/src/main/resources/META-INF/services/com.playverse.api.GameProvider`.
3. **Add Manifest**:
   - Create `playverse-games/src/main/resources/games/space-raid/game.json`.
   - Reference `"worldId": "byteforge"` (or any world).

Done! The launcher, server, and lobby will automatically discover and load the game on the next start.
