package id.jirigen.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import java.io.IOException;
import java.io.InputStream;

/** Four-way idle and walk animation from the user's original transparent 5x4 atlas. */
final class CharacterAnimator {
    enum Direction { DOWN, LEFT, RIGHT, UP }

    private static final int FIVE_COLUMN_ATLAS = 5;
    private static final int FOUR_COLUMN_ATLAS = 4;
    private static final int FRAME_ROWS = 4;
    private static final int FRAME_COUNT = 4;

    private static final float MIN_WALK_FPS = 7.0f;
    private static final float EXTRA_WALK_FPS = 3.0f;

    // The original atlas is kept unchanged in the repository. This in-memory copy
    // receives only RGB lighting; source alpha, silhouette and frame positions stay intact.
    private final Bitmap atlas;
    private final int frameWidth;
    private final int frameHeight;
    private final int idleColumn;
    private final int firstWalkColumn;
    private final Paint paint = new Paint(
            Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Rect source = new Rect();
    private final RectF destination = new RectF();
    private Direction direction = Direction.DOWN;
    private float animationFrame;
    private boolean moving;

    CharacterAnimator(Context context) {
        Bitmap loaded = null;
        try (InputStream stream = context.getAssets().open("characters/robi_walk_4dir.png")) {
            loaded = BitmapFactory.decodeStream(stream);
        } catch (IOException | RuntimeException ignored) {
            // GameView draws a built-in fallback if the atlas is unavailable.
        }

        int detectedColumns = 0;
        if (loaded != null) {
            if (loaded.getWidth() % FIVE_COLUMN_ATLAS == 0) {
                detectedColumns = FIVE_COLUMN_ATLAS;
            } else if (loaded.getWidth() % FOUR_COLUMN_ATLAS == 0) {
                detectedColumns = FOUR_COLUMN_ATLAS;
            }
        }

        if (loaded != null && detectedColumns > 0
                && loaded.getHeight() % FRAME_ROWS == 0) {
            frameWidth = loaded.getWidth() / detectedColumns;
            frameHeight = loaded.getHeight() / FRAME_ROWS;
            idleColumn = 0;
            // Five-column sheets reserve column 0 for idle; four-column sheets
            // contain four walk poses, so pose 0 is also used as the idle hold.
            firstWalkColumn = detectedColumns == FIVE_COLUMN_ATLAS ? 1 : 0;

            Bitmap litAtlas = null;
            try {
                litAtlas = SpriteLighting.createLitAtlas(loaded, frameWidth, frameHeight);
            } catch (RuntimeException | OutOfMemoryError ignored) {
                // Keep the original image if the optional lighting pass cannot be allocated.
            }
            atlas = litAtlas != null ? litAtlas : loaded;
            if (atlas != loaded) loaded.recycle();
        } else {
            if (loaded != null) loaded.recycle();
            atlas = null;
            frameWidth = 0;
            frameHeight = 0;
            idleColumn = 0;
            firstWalkColumn = 0;
        }

        paint.setFilterBitmap(true);
        paint.setDither(true);
        initializeCharacterColorGrade();
    }

    /**
     * A restrained RGB color grade complements the per-pixel lighting pass.
     * ColorMatrixColorFilter is supported on every Android API used by this project.
     */
    private void initializeCharacterColorGrade() {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(1.045f);
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
    }

    /**
     * Update from the filtered joystick vector. movementAmount is 0..1 and deltaSeconds
     * is frame-time based, so animation speed does not depend on the device refresh rate.
     */
    void update(float deltaSeconds, float screenDx, float screenDy, float movementAmount) {
        float amount = clamp(movementAmount, 0f, 1f);
        float absX = Math.abs(screenDx);
        float absY = Math.abs(screenDy);

        // Hysteresis prevents idle/walk flicker when the eased input approaches zero.
        boolean shouldMove = moving ? amount > 0.075f : amount > 0.13f;
        if (!shouldMove) {
            moving = false;
            animationFrame = 0f;
            return;
        }

        moving = true;
        if (absX + absY > 0.001f) {
            if (absX > absY) {
                direction = screenDx >= 0f ? Direction.RIGHT : Direction.LEFT;
            } else {
                direction = screenDy >= 0f ? Direction.DOWN : Direction.UP;
            }
        }

        float safeDelta = Math.max(0f, Math.min(deltaSeconds, 0.05f));
        animationFrame += safeDelta * (MIN_WALK_FPS + EXTRA_WALK_FPS * amount);
        if (animationFrame >= FRAME_COUNT) {
            animationFrame %= FRAME_COUNT;
        }
    }

    void draw(Canvas canvas, float centerX, float footY, float scale) {
        float width = 56f * scale;
        float height = 112f * scale;
        destination.set(centerX - width * 0.5f, footY - height,
                centerX + width * 0.5f, footY);

        if (atlas == null || atlas.isRecycled()) {
            drawFallback(canvas, centerX, footY, scale);
            return;
        }

        int row = direction.ordinal();
        int column = moving
                ? firstWalkColumn + ((int) animationFrame % FRAME_COUNT)
                : idleColumn;
        source.set(column * frameWidth, row * frameHeight,
                (column + 1) * frameWidth, (row + 1) * frameHeight);
        canvas.drawBitmap(atlas, source, destination, paint);
    }

    private void drawFallback(Canvas canvas, float cx, float footY, float scale) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF17243B);
        canvas.drawRect(cx - 11 * scale, footY - 17 * scale, cx - 2 * scale, footY - 3 * scale, p);
        canvas.drawRect(cx + 2 * scale, footY - 17 * scale, cx + 11 * scale, footY - 3 * scale, p);
        p.setColor(0xFF202631);
        canvas.drawRoundRect(cx - 12 * scale, footY - 5 * scale,
                cx - 1 * scale, footY, 2 * scale, 2 * scale, p);
        canvas.drawRoundRect(cx + 1 * scale, footY - 5 * scale,
                cx + 12 * scale, footY, 2 * scale, 2 * scale, p);
        p.setColor(0xFFF1F2F4);
        canvas.drawRoundRect(cx - 14 * scale, footY - 51 * scale,
                cx + 14 * scale, footY - 14 * scale, 5 * scale, 5 * scale, p);
        p.setColor(0xFFCB2538);
        canvas.drawRect(cx - 2 * scale, footY - 49 * scale,
                cx + 2 * scale, footY - 28 * scale, p);
        p.setColor(0xFFFFD2B5);
        canvas.drawCircle(cx, footY - 64 * scale, 13 * scale, p);
        p.setColor(0xFFD92337);
        canvas.drawCircle(cx, footY - 73 * scale, 14 * scale, p);
        canvas.drawCircle(cx - 8 * scale, footY - 68 * scale, 7 * scale, p);
        canvas.drawCircle(cx + 8 * scale, footY - 68 * scale, 7 * scale, p);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
