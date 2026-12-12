# Jirigen — 2D Three-Quarter Prototype

A first playable Android prototype for a 2D life-simulation game, built with Java and Android Canvas. The camera uses a three-quarter (isometric-style) projection.

## Included
- Robi character with silver mohawk, blue eyes, black jacket with blue accents, black trousers and blue-white shoes.
- Transparent 4-direction walk atlas: down, left, right and up, with four frames per direction.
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
`robi_walk_4dir.png` is a transparent 128 × 224 PNG. Each frame is 32 × 56 pixels. Four columns represent walk frames 0–3; rows are down, left, right and up. Every pose uses a shared bottom-center foot pivot. The atlas is scaled smoothly by the renderer.

## Scope
This is a movement-and-camera test scene, not the complete life simulator. Farming, NPC schedules, inventory, saving, dialogue, enterable buildings and multiplayer are not implemented yet. The test environment is drawn procedurally with Canvas to keep the prototype small and easy to run on Android.
