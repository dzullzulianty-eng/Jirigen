package id.jirigen.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import java.io.IOException;
import java.io.InputStream;

/** Four-way idle and walk animation from the transparent 5x4 character atlas. */
final class CharacterAnimator {
    enum Direction { DOWN, LEFT, RIGHT, UP }

    private static final int FRAME_COLUMNS = 5;
    private static final int FRAME_ROWS = 4;
    private static final int FRAME_COUNT = 4;
    private static final int IDLE_COLUMN = 0;
    private static final int FIRST_WALK_COLUMN = 1;

    // The atlas contains four distinct walking poses for each facing direction.
    // The cycle rate is adjusted to movement strength to reduce foot sliding.
    private static final float MIN_WALK_FPS = 7.0f;
    private static final float EXTRA_WALK_FPS = 3.0f;

    private final Bitmap atlas;
    private final int frameWidth;
    private final int frameHeight;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final RectF destination = new RectF();
    private Direction direction = Direction.DOWN;
    private float animationFrame;
    private boolean moving;

    CharacterAnimator(Context context) {
        Bitmap loaded = null;
        try (InputStream stream = context.getAssets().open("characters/robi_walk_4dir.webp")) {
            loaded = BitmapFactory.decodeStream(stream);
        } catch (IOException | RuntimeException ignored) {
            // GameView draws a built-in fallback if the atlas is unavailable.
        }
        // Derive cell dimensions from the actual 5x4 sheet. This accepts the previous
        // 160x256 atlas and the new 880x1408 atlas without hard-coded assumptions.
        if (loaded != null && loaded.getWidth() % FRAME_COLUMNS == 0
                && loaded.getHeight() % FRAME_ROWS == 0) {
            atlas = loaded;
            frameWidth = loaded.getWidth() / FRAME_COLUMNS;
            frameHeight = loaded.getHeight() / FRAME_ROWS;
        } else {
            if (loaded != null) loaded.recycle();
            atlas = null;
            frameWidth = 0;
            frameHeight = 0;
        }
        paint.setFilterBitmap(true);
        paint.setDither(true);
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
                ? FIRST_WALK_COLUMN + ((int) animationFrame % FRAME_COUNT)
                : IDLE_COLUMN;
        source.set(column * frameWidth, row * frameHeight,
                (column + 1) * frameWidth, (row + 1) * frameHeight);
        canvas.drawBitmap(atlas, source, destination, paint);
    }

    private void drawFallback(Canvas canvas, float cx, float footY, float scale) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Navy school trousers and dark shoes.
        p.setColor(0xFF17243B);
        canvas.drawRect(cx - 11 * scale, footY - 17 * scale, cx - 2 * scale, footY - 3 * scale, p);
        canvas.drawRect(cx + 2 * scale, footY - 17 * scale, cx + 11 * scale, footY - 3 * scale, p);
        p.setColor(0xFF202631);
        canvas.drawRoundRect(cx - 12 * scale, footY - 5 * scale,
                cx - 1 * scale, footY, 2 * scale, 2 * scale, p);
        canvas.drawRoundRect(cx + 1 * scale, footY - 5 * scale,
                cx + 12 * scale, footY, 2 * scale, 2 * scale, p);
        // White school shirt and red tie.
        p.setColor(0xFFF1F2F4);
        canvas.drawRoundRect(cx - 14 * scale, footY - 51 * scale,
                cx + 14 * scale, footY - 14 * scale, 5 * scale, 5 * scale, p);
        p.setColor(0xFFCB2538);
        canvas.drawRect(cx - 2 * scale, footY - 49 * scale,
                cx + 2 * scale, footY - 28 * scale, p);
        // Face and red hair.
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
