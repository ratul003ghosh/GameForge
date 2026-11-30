# Game Design Document Template

## 1. Game Metadata
- **Game ID**: `<lowercase-kebab-case>` (e.g., `pen-fight`)
- **Display Name**: `<Game Name>`
- **Assigned World ID**: `<world-id>` (e.g., `rewind-row`)
- **Category**: `NOSTALGIA` | `STRATEGY` | `CASUAL` | `PUZZLE` | `ACTION`
- **Game Type**: `PHYSICS` | `PAPER` | `LOGIC`
- **Provider ID**: `<game-id>-provider`

## 2. Core Mechanics & Objective
- **Objective**: `<How to win>`
- **Turn Flow**: `<Turn-based / real-time / simultaneous>`
- **Controls & Input**: `<Mouse drag-release flick / grid click / keybind>`

## 3. Game Modes & Variants
- **Mode 1**: `<e.g. Classic Free-For-All>`
- **Mode 2**: `<e.g. Teams Red vs Blue>`
- **Mode 3**: `<e.g. Bounty Hunt / Ice Desk / Shrinking Desk>`

## 4. Manifest Specification (`game.json`)
```json
{
  "id": "<id>",
  "name": "<name>",
  "description": "<description>",
  "worldId": "<world-id>",
  "enabled": true,
  "category": "NOSTALGIA",
  "gameType": "PHYSICS",
  "providerId": "<id>-provider",
  "assetPath": "assets/games/<id>",
  "difficultyLevels": ["EASY", "NORMAL", "HARD"],
  "supportedModes": ["SINGLE_PLAYER", "MULTIPLAYER"]
}
```

## 5. Technical SPI Registration
Provide class `MyGameProvider implements com.playverse.api.GameProvider` registered in:
`playverse-games/src/main/resources/META-INF/services/com.playverse.api.GameProvider`.
