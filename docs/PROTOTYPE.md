# Prototype validation notes

- Android entry point: `id.jirigen.game.MainActivity`
- Renderer: Android Canvas in `GameView`
- Projection: screenX = (worldX - worldY) × tileWidth / 2; screenY = (worldX + worldY) × tileHeight / 2
- Input: touch joystick, normalized to a circular range
- Animation: 4 frames per direction, 135 ms per frame while moving
- The first scene is a local movement test; it requests no network permission.
