# Game Design: Pen Fight

## Overview
- **Game ID**: `pen-fight`
- **World**: `rewind-row`
- **Genre**: Turn-based Tabletop Physics Battler
- **Provider ID**: `pen-fight-provider`

## Mechanics & Gameplay
Players flick their customized pens across desks with realistic 2D rigid-body capsule physics, mass, linear/angular damping, and restitution.
- **Flick Controls**: Drag back against the pen axis or tip to pull back a slingshot projectile trajectory. Trajectory line previews velocity, bounce predictions, and power percentage.
- **Victory Condition**: Knock opponent pens off the desk boundary. The last pen standing wins the round.

## Desk Shapes & Boundaries
- **School Bench**: Classic rectangular wooden desk.
- **Office Desk**: Sleek wooden conference surface.
- **Round Table**: Circular playing arena where boundary check uses radius from center.
- **Donut Table**: Annular playing arena with both an inner hole and an outer circular edge.

## Modes & AI
- **Modes**: Classic (FFA), Teams (Red vs Blue), Bounty Hunt (+1 knockout, +2 survival), Ice Desk (ultra low friction), Shrinking Desk, Messy Desk, Power-Up Chaos.
- **AI Difficulty**: Easy (higher random error, conservative flicks), Normal (moderate aim, balanced flick power), Hard (predictive shot simulation, corner knockouts, tactical nudges).
