# Prototype validation notes

- Android entry point: `id.jirigen.game.MainActivity`
- Renderer: Android Canvas in `GameView`
- Projection: screenX = (worldX - worldY) × tileWidth / 2; screenY = (worldX + worldY) × tileHeight / 2
- Input: responsive touch joystick with a 0.055 dead zone, circular clamping and normalized diagonal movement
- Character asset: `characters/robi_walk_4dir.png` (transparent 400 × 640 PNG)
- Atlas grid: 5 columns × 4 rows; frame size is derived as 80 × 160 px
- Animation: idle column 0; columns 1–4 animate at 95 ms per frame; rows map down, left, right and up
- Sprite rendering: preserves source aspect ratio and uses a bottom-center foot pivot
- Movement speed: 3.35 world units per second; no input easing is added, so the joystick remains responsive
- Environment rendering: subtle directional tile lighting plus layered shadows for Robi, trees, pond, fence and house
- Missing or invalid character atlas: log an error and skip drawing; do not substitute a generated character
- The first scene is a local movement test; it requests no network permission.
