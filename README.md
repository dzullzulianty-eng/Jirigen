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
The PNG is 240 × 384 px. Each frame is 48 × 96 px. Column 0 is the idle pose; columns 1–4 form the walk cycle. The four rows are down/front, left, right and up/rear. The renderer preserves a shared foot pivot and scales the artwork smoothly.

## Scope
This is a movement-and-camera test scene, not the complete life simulator. Farming, NPC schedules, inventory, saving, dialogue, enterable buildings and multiplayer are not implemented yet. The test environment is drawn procedurally with Canvas to keep the prototype small and easy to run on Android.
