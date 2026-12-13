# Jirigen — 2D Three-Quarter Prototype

A first playable Android prototype for a 2D life-simulation game, built with Java and Android Canvas. The camera uses a three-quarter (isometric-style) projection.

## Included
- Red-haired high-school student character wearing a white school shirt, red tie, navy trousers and dark shoes.
- Transparent character atlas with a separate idle pose and four-frame walk cycle for down, left, right and up.
- A small village test map with grass, dirt path, pond, house, trees, flowers and fence.
- Analog touch joystick and a camera that follows the player.
- Android landscape layout and GitHub Actions debug APK build.

## Controls
Drag the joystick in the lower-left corner. Release it to stop. The character faces and animates in the direction of movement.

## Build
Requirements: JDK 17, Gradle 8.7, Android SDK Platform 35 and Build Tools 35.0.0.

```bash
gradle --no-daemon :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds and uploads the `Jirigen-Android-Debug` artifact after a push to `main` or a manual workflow run.

## Project structure
```
app/src/main/java/id/jirigen/game/
  MainActivity.java
  GameView.java
  CharacterAnimator.java
app/src/main/assets/characters/
  robi_walk_4dir.png
```

## Character atlas
The replacement atlas prepared from the supplied character sheet is 400 × 640 px (5 columns × 4 rows, 80 × 160 px per frame). Column 0 is idle; columns 1–4 are the four walk poses. Rows are front/down, left-facing side, right-facing side and rear/up. The checkerboard matte is removed to alpha transparency; the character artwork itself is not redrawn. The renderer also retains compatibility with the previous 4-column atlas until the replacement asset is installed.

## Scope
This is a movement-and-camera test scene, not the complete life simulator. Farming, NPC schedules, inventory, saving, dialogue, enterable buildings and multiplayer are not implemented yet. The test environment is drawn procedurally with Canvas to keep the prototype small and easy to run on Android.
