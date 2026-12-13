package id.jirigen.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;

/**
 * Four-direction idle and walk animation using the uploaded Robi sprite atlas.
 *
 * Atlas layout:
 * - 5 columns x 4 rows
 * - column 0: idle
 * - columns 1-4: walk cycle
 * - rows: down, left, right, up
 */
final class CharacterAnimator {
    enum Direction { DOWN, LEFT, RIGHT, UP }

    private static final String TAG = "CharacterAnimator";
    private static final String ATLAS_ASSET = "characters/robi_walk_4dir.png";

    private static final int ATLAS_COLUMNS = 5;
    private static final int ATLAS_ROWS = 4;
    private static final int IDLE_COLUMN = 0;
    private static final int FIRST_WALK_COLUMN = 1;
    private static final int WALK_FRAME_COUNT = 4;
    private static final int FRAME_TIME_MS = 95;

    private final Bitmap atlas;
    private final int frameWidth;
    private final int frameHeight;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final RectF destination = new RectF();

    private Direction direction = Direction.DOWN;
    private long animationClockMs;
    private boolean moving;

    CharacterAnimator(Context context) {
        Bitmap loaded = null;

        try (InputStream stream = context.getAssets().open(ATLAS_ASSET)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            loaded = BitmapFactory.decodeStream(stream, null, options);
        } catch (IOException | RuntimeException error) {
            Log.e(TAG, "Unable to load character atlas: " + ATLAS_ASSET, error);
        }

        if (loaded != null) {
            int width = loaded.getWidth();
            int height = loaded.getHeight();
            boolean validGrid = width > 0 && height > 0
                    && width % ATLAS_COLUMNS == 0
                    && height % ATLAS_ROWS == 0;

            if (!validGrid || !loaded.hasAlpha()) {
                Log.e(TAG, "Invalid character atlas. Expected a transparent "
                        + ATLAS_COLUMNS + "x" + ATLAS_ROWS + " grid, got "
                        + width + "x" + height + ", alpha=" + loaded.hasAlpha());
                loaded.recycle();
                loaded = null;
            } else {
                Log.i(TAG, "Loaded Robi atlas " + width + "x" + height
                        + " with " + (width / ATLAS_COLUMNS) + "x"
                        + (height / ATLAS_ROWS) + " frames.");
            }
        } else {
            Log.e(TAG, "Robi atlas is unavailable; placeholder drawing is disabled.");
        }

        atlas = loaded;
        frameWidth = loaded == null ? 0 : loaded.getWidth() / ATLAS_COLUMNS;
        frameHeight = loaded == null ? 0 : loaded.getHeight() / ATLAS_ROWS;
        paint.setFilterBitmap(true);
        paint.setDither(true);
    }

    void update(float deltaSeconds, float screenDx, float screenDy) {
        float horizontal = Math.abs(screenDx);
        float vertical = Math.abs(screenDy);
        moving = horizontal + vertical > 0.025f;

        if (!moving) {
            animationClockMs = 0L;
            return;
        }

        // Keep the previous facing direction near a diagonal to prevent visual flicker.
        if (horizontal > vertical * 1.12f) {
            direction = screenDx >= 0f ? Direction.RIGHT : Direction.LEFT;
        } else if (vertical > horizontal * 1.12f) {
            direction = screenDy >= 0f ? Direction.DOWN : Direction.UP;
        }

        if (deltaSeconds > 0f) {
            animationClockMs += Math.round(deltaSeconds * 1000f);
        }
    }

    void draw(Canvas canvas, float centerX, float footY, float scale) {
        // Never replace the uploaded art with a generic/circular placeholder.
        if (atlas == null || atlas.isRecycled() || frameWidth <= 0 || frameHeight <= 0) {
            return;
        }

        int row = direction.ordinal();
        int column = moving
                ? FIRST_WALK_COLUMN
                    + (int) ((animationClockMs / FRAME_TIME_MS) % WALK_FRAME_COUNT)
                : IDLE_COLUMN;

        source.set(
                column * frameWidth,
                row * frameHeight,
                (column + 1) * frameWidth,
                (row + 1) * frameHeight
        );

        // Preserve the original frame aspect ratio and keep a shared bottom-center foot pivot.
        float height = 112f * scale;
        float width = height * ((float) frameWidth / (float) frameHeight);
        destination.set(
                centerX - width * 0.5f,
                footY - height,
                centerX + width * 0.5f,
                footY
        );

        canvas.drawBitmap(atlas, source, destination, paint);
    }

    void release() {
        if (atlas != null && !atlas.isRecycled()) {
            atlas.recycle();
        }
    }
}
