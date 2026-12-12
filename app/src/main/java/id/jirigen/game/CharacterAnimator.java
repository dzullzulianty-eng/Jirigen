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

/** Reads the 4x4 transparent Robi atlas and selects a frame for the current facing. */
final class CharacterAnimator {
    enum Direction { DOWN, LEFT, RIGHT, UP }

    private static final int FRAME_WIDTH = 32;
    private static final int FRAME_HEIGHT = 56;
    private static final int FRAME_COUNT = 4;
    private static final int FRAME_TIME_MS = 135;

    // Atlas row order: DOWN, LEFT, RIGHT, UP.
    private final Bitmap atlas;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final RectF destination = new RectF();
    private Direction direction = Direction.DOWN;
    private long animationClockMs;
    private boolean moving;

    CharacterAnimator(Context context) {
        Bitmap loaded = null;
        try (InputStream stream = context.getAssets().open("characters/robi_walk_4dir.png")) {
            loaded = BitmapFactory.decodeStream(stream);
        } catch (IOException | RuntimeException ignored) {
            // GameView draws a built-in fallback if the atlas is unavailable.
        }
        atlas = loaded;
        paint.setFilterBitmap(true);
    }

    void update(float deltaSeconds, float screenDx, float screenDy) {
        moving = Math.abs(screenDx) + Math.abs(screenDy) > 0.10f;
        if (moving) {
            if (Math.abs(screenDx) > Math.abs(screenDy)) {
                direction = screenDx >= 0 ? Direction.RIGHT : Direction.LEFT;
            } else {
                direction = screenDy >= 0 ? Direction.DOWN : Direction.UP;
            }
            animationClockMs += Math.max(0L, Math.round(deltaSeconds * 1000f));
        } else {
            animationClockMs = 0L;
        }
    }

    void draw(Canvas canvas, float centerX, float footY, float scale) {
        float width = 64f * scale;
        float height = 112f * scale;
        destination.set(centerX - width * 0.5f, footY - height,
                centerX + width * 0.5f, footY);

        if (atlas == null || atlas.isRecycled()) {
            drawFallback(canvas, centerX, footY, scale);
            return;
        }

        int row = direction.ordinal();
        int frame = moving ? (int) ((animationClockMs / FRAME_TIME_MS) % FRAME_COUNT) : 1;
        source.set(frame * FRAME_WIDTH, row * FRAME_HEIGHT,
                (frame + 1) * FRAME_WIDTH, (row + 1) * FRAME_HEIGHT);
        canvas.drawBitmap(atlas, source, destination, paint);
    }

    private void drawFallback(Canvas canvas, float cx, float footY, float scale) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF202A38);
        canvas.drawRoundRect(cx - 13 * scale, footY - 48 * scale,
                cx + 13 * scale, footY - 8 * scale, 8 * scale, 8 * scale, p);
        p.setColor(0xFFE7E9F2);
        canvas.drawCircle(cx, footY - 58 * scale, 13 * scale, p);
        p.setColor(0xFF58A6FF);
        canvas.drawRect(cx - 12 * scale, footY - 44 * scale,
                cx + 12 * scale, footY - 37 * scale, p);
        p.setColor(0xFF101720);
        canvas.drawRect(cx - 11 * scale, footY - 9 * scale, cx - 2 * scale, footY, p);
        canvas.drawRect(cx + 2 * scale, footY - 9 * scale, cx + 11 * scale, footY, p);
    }

    void release() {
        if (atlas != null && !atlas.isRecycled()) atlas.recycle();
    }
}
