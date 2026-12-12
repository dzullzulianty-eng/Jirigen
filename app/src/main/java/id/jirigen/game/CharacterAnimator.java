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

/** Four-way school-student idle and walk animation from a transparent 5x4 atlas. */
final class CharacterAnimator {
    enum Direction { DOWN, LEFT, RIGHT, UP }

    private static final int FRAME_WIDTH = 32;
    private static final int FRAME_HEIGHT = 64;
    private static final int FRAME_COUNT = 4;
    private static final int IDLE_COLUMN = 0;
    private static final int FIRST_WALK_COLUMN = 1;
    private static final int FRAME_TIME_MS = 145;

    // Atlas rows: front/down, left, right, rear/up.
    // Column 0 is the matching idle pose; columns 1-4 are the walk cycle.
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
        int column = moving
                ? FIRST_WALK_COLUMN + (int) ((animationClockMs / FRAME_TIME_MS) % FRAME_COUNT)
                : IDLE_COLUMN;
        source.set(column * FRAME_WIDTH, row * FRAME_HEIGHT,
                (column + 1) * FRAME_WIDTH, (row + 1) * FRAME_HEIGHT);
        canvas.drawBitmap(atlas, source, destination, paint);
    }

    private void drawFallback(Canvas canvas, float cx, float footY, float scale) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Navy school trousers and black school shoes.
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
        // Face and bright red hair.
        p.setColor(0xFFFFD2B5);
        canvas.drawCircle(cx, footY - 64 * scale, 13 * scale, p);
        p.setColor(0xFFD92337);
        canvas.drawCircle(cx, footY - 73 * scale, 14 * scale, p);
        canvas.drawCircle(cx - 8 * scale, footY - 68 * scale, 7 * scale, p);
        canvas.drawCircle(cx + 8 * scale, footY - 68 * scale, 7 * scale, p);
    }

    void release() {
        if (atlas != null && !atlas.isRecycled()) atlas.recycle();
    }
}
