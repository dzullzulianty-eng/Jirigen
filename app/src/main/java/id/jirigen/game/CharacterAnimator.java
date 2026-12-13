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
import android.os.Build;
import java.io.IOException;
import java.io.InputStream;

/** Four-way idle and walk animation from the user's original transparent 5x4 atlas. */
final class CharacterAnimator {
    enum Direction { DOWN, LEFT, RIGHT, UP }

    private static final int FRAME_COLUMNS = 5;
    private static final int FRAME_ROWS = 4;
    private static final int FRAME_COUNT = 4;
    private static final int IDLE_COLUMN = 0;
    private static final int FIRST_WALK_COLUMN = 1;

    private static final float MIN_WALK_FPS = 7.0f;
    private static final float EXTRA_WALK_FPS = 3.0f;

    // The original atlas is kept unchanged in the repository. This in-memory copy
    // receives only RGB lighting; source alpha, silhouette and frame positions stay intact.
    private final Bitmap atlas;
    private final int frameWidth;
    private final int frameHeight;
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

        if (loaded != null && loaded.getWidth() % FRAME_COLUMNS == 0
                && loaded.getHeight() % FRAME_ROWS == 0) {
            frameWidth = loaded.getWidth() / FRAME_COLUMNS;
            frameHeight = loaded.getHeight() / FRAME_ROWS;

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
        }

        paint.setFilterBitmap(true);
        paint.setDither(true);
        initializeCharacterShader();
    }

    /**
     * Adds restrained studio color grading on Android 13+. The pseudo-3D volume is
     * produced by SpriteLighting from the source pixels; this shader only refines RGB.
     */
    private void initializeCharacterShader() {
        if (Build.VERSION.SDK_INT >= 33) {
            String source =
                    "uniform shader inputShader;\n" +
                    "half4 main(float2 coord) {\n" +
                    "  half4 sampleColor = inputShader.eval(coord);\n" +
                    "  if (sampleColor.a <= 0.0) return sampleColor;\n" +
                    "  float3 rgb = float3(sampleColor.rgb);\n" +
                    "  float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));\n" +
                    "  float3 vivid = mix(float3(luma), rgb, 1.045);\n" +
                    "  float highlight = smoothstep(0.62, 0.96, luma);\n" +
                    "  float shadow = 1.0 - smoothstep(0.025, 0.34, luma);\n" +
                    "  float3 studio = vivid * float3(1.012, 1.006, 0.998);\n" +
                    "  studio += float3(highlight * 0.012, highlight * 0.008, -highlight * 0.003);\n" +
                    "  studio *= float3(1.0, 1.0 + shadow * 0.006, 1.0 + shadow * 0.012);\n" +
                    "  float3 graded = clamp((studio - 0.5) * 1.025 + 0.5, 0.0, 1.0);\n" +
                    "  return half4(graded, sampleColor.a);\n" +
                    "}\n";
            try {
                Api33CharacterShader.apply(paint, source);
                return;
            } catch (RuntimeException ignored) {
                // Shader compilation is optional; the pre-lit bitmap remains usable.
            }
        }

        // Lightweight compatibility grade for Android versions below API 33.
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(1.045f);
        paint.setColorFilter(new ColorMatrixColorFilter(matrix));
    }

    private static final class Api33CharacterShader {
        private static void apply(Paint target, String source) {
            android.graphics.RuntimeShader shader =
                    new android.graphics.RuntimeShader(source);
            target.setRenderEffect(
                    android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "inputShader"));
        }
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
