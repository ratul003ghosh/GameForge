# PlayVerse Git & Branching Workflow

This guide establishes the team branching, merging, and release protocols for the PlayVerse repository.

---

## 1. Branch Strategy

```
  main (production releases)
    ^
    |  (Release tags: v1.0.0, v1.1.0)
  development (active integration branch)
    ^         ^          ^
    |         |          |
feature/*   world/*    game/*    fix/*
```

### Key Branches:
- **`main`**: Always clean, deployable, and tagged for milestones. Direct commits are strictly prohibited.
- **`development`**: Integration branch. All features, new worlds, and game modules merge here via Pull Request after passing builds and tests.
- **`world/<world-name>`**: Working branches dedicated to creating or updating world environments and manifests (e.g., `world/wonderwild`).
- **`game/<game-name>`**: Working branches dedicated to authoring a specific minigame (e.g., `game/pen-fight`).
- **`feature/<name>`**: Platform features, registry enhancements, UI overhauls.
- **`fix/<bug-description>`**: Bug fixes addressing physics, collisions, or network message synchronization.

---

## 2. Commit Message Convention

Format: `<type>(<scope>): <short description>`

### Types:
- `feat`: A new feature, game, or world
- `fix`: A bug fix (e.g. physics drift, bot timeout)
- `docs`: Documentation updates
- `refactor`: Code change that neither fixes a bug nor adds a feature
- `test`: Adding or correcting tests
- `chore`: Updating build files, dependencies, or toolchains

### Examples:
- `feat(game-api): add WorldRegistry dynamic manifest loader`
- `feat(pen-fight): add donut and circular desk physics boundary`
- `fix(server): prevent freeze on match conclusion toast`
- `docs(worlds): add design doc for Rewind Row`

---

## 3. Pull Request & Merge Checklist

Before opening or merging a PR into `development`:
1. Run local build and tests:
   ```bash
   mvn clean test
   ```
2. Verify all tests pass with 0 failures and 0 errors.
3. Ensure no hardcoded game or world enums were introduced.
4. If a new game is introduced, verify its `game.json` manifest and `META-INF/services` registration are present.
