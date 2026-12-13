# Robi character atlas

This is the original transparent PNG uploaded for the Robi character. The image data is kept unchanged; only the repository filename is normalized for the game runtime.

- Runtime file: `robi_walk_4dir.png`
- Format: transparent PNG (RGBA)
- Atlas size: 400 × 640 px
- Frame size: 80 × 160 px
- Layout: 5 columns × 4 rows
- Column 0: idle pose
- Columns 1–4: four-frame walk cycle
- Rows: down/front, left, right, up/rear
- The renderer calculates each frame's source rectangle from the atlas dimensions.
- The frame is drawn with its bottom-center as the foot pivot, preserving the atlas aspect ratio.

The game uses the uploaded artwork directly. It does not draw a substitute character when the atlas cannot be loaded.
