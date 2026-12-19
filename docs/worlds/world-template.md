# World Design Document Template

## 1. World Identification
- **World ID**: `<lowercase-kebab-case>` (e.g., `rewind-row`)
- **Display Name**: `<World Name>`
- **Subtitle**: `<Tagline>`
- **Theme & Atmosphere**: `<Visual style, palette, lighting, ambient sound>`

## 2. World Concept & Lore
`<Describe the world setting, narrative hooks, and environmental vibe.>`

## 3. Associated Mini-Games
List games mapped to this world:
1. `<game-id-1>`: `<Brief summary>`
2. `<game-id-2>`: `<Brief summary>`

## 4. Visual & Environmental Guidelines
- **Background Scenes**: `<Describe background layers, blur requirements, depth-of-field>`
- **Table / Arena Types**: `<Desk materials, floorboards, textures>`
- **Lighting & Palette**: `<Muted, natural lighting; avoid eye-strain>`

## 5. Manifest Specification (`world.json`)
```json
{
  "id": "<id>",
  "name": "<name>",
  "subtitle": "<subtitle>",
  "description": "<description>",
  "enabled": true,
  "order": 1,
  "entryScene": "<scene-id>",
  "assetPath": "assets/worlds/<id>",
  "gameIds": ["<game-id-1>", "<game-id-2>"]
}
```
