package id.jirigen.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Lightweight isometric renderer with a small village test map and a touch joystick. */
public final class GameView extends View {
    private static final int MAP_SIZE = 20;
    private static final float WORLD_SPEED = 3.35f;
    private static final float JOYSTICK_DEAD_ZONE = 0.055f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path diamond = new Path();
    private final Path tileLight = new Path();
    private final Path tileShade = new Path();
    private final Path roofPath = new Path();
    private final RectF rect = new RectF();
    private final CharacterAnimator character;
    private final float density;
    private final float tileWidth;
    private final float tileHeight;

    private float playerX = 10.0f;
    private float playerY = 11.0f;
    private float joystickX;
    private float joystickY;
    private float joystickCenterX;
    private float joystickCenterY;
    private float joystickRadius;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private long lastFrameNanos;
    private boolean running = true;

    public GameView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        tileWidth = dp(64f);
        tileHeight = dp(32f);
        character = new CharacterAnimator(context);
        setFocusable(true);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
    }

    private float dp(float value) { return value * density; }

    public void resume() {
        running = true;
        lastFrameNanos = 0L;
        postInvalidateOnAnimation();
    }

    public void pause() {
        running = false;
        joystickX = 0f;
        joystickY = 0f;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!running) return;

        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0f
                : Math.min(0.05f, (now - lastFrameNanos) / 1_000_000_000f);
        lastFrameNanos = now;

        updatePlayer(dt);
        canvas.drawColor(0xFF9BCB73);
        drawWorld(canvas);
        drawHud(canvas);
        postInvalidateOnAnimation();
    }

    private void updatePlayer(float dt) {
        if (dt <= 0f) return;

        // A small rescaled dead zone avoids delayed starts while filtering joystick drift.
        float magnitude = Math.min(1f, (float) Math.hypot(joystickX, joystickY));
        float ax = 0f;
        float ay = 0f;
        if (magnitude > JOYSTICK_DEAD_ZONE) {
            float response = (magnitude - JOYSTICK_DEAD_ZONE) / (1f - JOYSTICK_DEAD_ZONE);
            float factor = response / magnitude;
            ax = joystickX * factor;
            ay = joystickY * factor;
        }

        // Normalize diagonals so diagonal movement is not faster than straight movement.
        float inputLength = (float) Math.hypot(ax, ay);
        if (inputLength > 1f) {
            ax /= inputLength;
            ay /= inputLength;
        }

        // Inverse isometric projection: screen joystick axes become world-grid axes.
        float worldX = (ax + ay) * 0.70710678f;
        float worldY = (ay - ax) * 0.70710678f;
        playerX = clamp(playerX + worldX * WORLD_SPEED * dt, 1f, MAP_SIZE - 2f);
        playerY = clamp(playerY + worldY * WORLD_SPEED * dt, 1f, MAP_SIZE - 2f);
        character.update(dt, ax, ay);
    }

    private void drawWorld(Canvas canvas) {
        float playerIsoX = (playerX - playerY) * tileWidth * 0.5f;
        float playerIsoY = (playerX + playerY) * tileHeight * 0.5f;
        float cameraX = getWidth() * 0.5f - playerIsoX;
        float cameraY = getHeight() * 0.51f - playerIsoY;
        canvas.save();
        canvas.translate(cameraX, cameraY);

        // Ground tiles are drawn back-to-front in diagonal order.
        for (int diagonal = 0; diagonal <= (MAP_SIZE - 1) * 2; diagonal++) {
            int minX = Math.max(0, diagonal - (MAP_SIZE - 1));
            int maxX = Math.min(MAP_SIZE - 1, diagonal);
            for (int x = minX; x <= maxX; x++) drawTile(canvas, x, diagonal - x);
        }

        drawPond(canvas, 4.7f, 5.7f);
        drawHouse(canvas, 12.1f, 5.9f);
        drawTree(canvas, 3.2f, 5.1f, 1f);
        drawTree(canvas, 16.2f, 4.4f, 0.92f);
        drawTree(canvas, 3.8f, 15.7f, 1.08f);
        drawTree(canvas, 16.1f, 15.2f, 0.98f);
        drawFence(canvas, 13.6f, 12.1f);
        drawFlowers(canvas, 8f, 7.4f);
        drawFlowers(canvas, 6.5f, 13.2f);

        float px = (playerX - playerY) * tileWidth * 0.5f;
        float py = (playerX + playerY) * tileHeight * 0.5f;
        drawSoftGroundShadow(canvas, px, py + dp(1), dp(18), dp(6));
        character.draw(canvas, px, py + dp(1), 0.78f * density);
        canvas.restore();
    }

    private void drawTile(Canvas canvas, int x, int y) {
        float cx = (x - y) * tileWidth * 0.5f;
        float cy = (x + y) * tileHeight * 0.5f;
        diamond.reset();
        diamond.moveTo(cx, cy - tileHeight * 0.5f);
        diamond.lineTo(cx + tileWidth * 0.5f, cy);
        diamond.lineTo(cx, cy + tileHeight * 0.5f);
        diamond.lineTo(cx - tileWidth * 0.5f, cy);
        diamond.close();

        int color;
        if (isPath(x, y)) {
            color = ((x + y) & 1) == 0 ? 0xFFD9B879 : 0xFFD2AD6C;
        } else if (x >= 4 && x <= 6 && y >= 5 && y <= 7) {
            color = 0xFF64B9D0;
        } else {
            int variant = Math.floorMod(x * 37 + y * 19, 5);
            color = variant == 0 ? 0xFF83BD61
                    : (variant == 1 ? 0xFF8BC66A : 0xFF86C165);
        }
        paint.setColor(color);
        canvas.drawPath(diamond, paint);

        // Subtle two-sided ground shading gives each tile more depth without heavy shaders.
        tileLight.reset();
        tileLight.moveTo(cx, cy - tileHeight * 0.5f);
        tileLight.lineTo(cx - tileWidth * 0.5f, cy);
        tileLight.lineTo(cx, cy);
        tileLight.close();
        paint.setColor(0x12FFFFFF);
        canvas.drawPath(tileLight, paint);

        tileShade.reset();
        tileShade.moveTo(cx, cy);
        tileShade.lineTo(cx + tileWidth * 0.5f, cy);
        tileShade.lineTo(cx, cy + tileHeight * 0.5f);
        tileShade.close();
        paint.setColor(0x100D1B13);
        canvas.drawPath(tileShade, paint);

        paint.setColor(0x1E365B2A);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.7f));
        canvas.drawPath(diamond, paint);
        paint.setStyle(Paint.Style.FILL);
        if (!isPath(x, y) && ((x * 7 + y * 11) % 9 == 0)) {
            paint.setColor(0x2EFFFFFF);
            canvas.drawCircle(cx - dp(8), cy - dp(2), dp(1.5f), paint);
            canvas.drawCircle(cx + dp(7), cy + dp(3), dp(1f), paint);
        } else if (isPath(x, y) && ((x * 3 + y * 5) % 4 == 0)) {
            paint.setColor(0x228A6A3C);
            canvas.drawCircle(cx - dp(9), cy + dp(1), dp(1.1f), paint);
            canvas.drawCircle(cx + dp(11), cy - dp(2), dp(0.8f), paint);
        }
    }

    private boolean isPath(int x, int y) {
        return (y >= 10 && y <= 11)
                || (x >= 9 && x <= 10 && y >= 7 && y <= 14)
                || (x >= 10 && x <= 13 && y >= 5 && y <= 7);
    }

    private void drawPond(Canvas canvas, float gx, float gy) {
        float x = (gx - gy) * tileWidth * 0.5f;
        float y = (gx + gy) * tileHeight * 0.5f;
        paint.setColor(0x260D2632);
        canvas.drawOval(x - dp(57), y - dp(14), x + dp(59), y + dp(29), paint);
        paint.setColor(0xFF4D9DBB);
        canvas.drawOval(x - dp(55), y - dp(22), x + dp(55), y + dp(22), paint);
        paint.setColor(0xFF8DD9E3);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3));
        canvas.drawOval(x - dp(50), y - dp(18), x + dp(50), y + dp(18), paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x77FFFFFF);
        canvas.drawOval(x - dp(18), y - dp(9), x + dp(4), y - dp(4), paint);
        canvas.drawOval(x + dp(13), y + dp(3), x + dp(29), y + dp(7), paint);
        paint.setColor(0x38FFFFFF);
        paint.setStrokeWidth(dp(1.4f));
        canvas.drawLine(x - dp(31), y - dp(3), x - dp(10), y - dp(7), paint);
        canvas.drawLine(x + dp(8), y + dp(8), x + dp(27), y + dp(4), paint);
    }

    private void drawTree(Canvas canvas, float gx, float gy, float scale) {
        float x = (gx - gy) * tileWidth * 0.5f;
        float y = (gx + gy) * tileHeight * 0.5f;
        // Soft cast shadow on the grass, followed by a shaded trunk.
        paint.setColor(0x2A152316);
        canvas.drawOval(x - dp(23) * scale, y - dp(3), x + dp(27) * scale, y + dp(10), paint);
        paint.setColor(0xFF785235);
        rect.set(x - dp(7) * scale, y - dp(53) * scale, x + dp(7) * scale, y + dp(1));
        canvas.drawRoundRect(rect, dp(3), dp(3), paint);
        paint.setColor(0x668F6949);
        canvas.drawLine(x - dp(3) * scale, y - dp(49) * scale,
                x - dp(3) * scale, y - dp(5), paint);
        paint.setColor(0xFF367A3E);
        canvas.drawCircle(x, y - dp(63) * scale, dp(27) * scale, paint);
        paint.setColor(0xFF4D9848);
        canvas.drawCircle(x - dp(13) * scale, y - dp(72) * scale, dp(18) * scale, paint);
        canvas.drawCircle(x + dp(13) * scale, y - dp(71) * scale, dp(17) * scale, paint);
        paint.setColor(0xFF79B95A);
        canvas.drawCircle(x - dp(8) * scale, y - dp(78) * scale, dp(8) * scale, paint);
        paint.setColor(0x4AFFFFFF);
        canvas.drawCircle(x - dp(15) * scale, y - dp(73) * scale, dp(5) * scale, paint);
        canvas.drawCircle(x + dp(4) * scale, y - dp(84) * scale, dp(4) * scale, paint);
        paint.setColor(0x22301820);
        canvas.drawCircle(x + dp(16) * scale, y - dp(62) * scale, dp(10) * scale, paint);
    }

    private void drawHouse(Canvas canvas, float gx, float gy) {
        float x = (gx - gy) * tileWidth * 0.5f;
        float y = (gx + gy) * tileHeight * 0.5f;
        // Broad soft shadow grounds the building against the tile surface.
        paint.setColor(0x30131A24);
        canvas.drawOval(x - dp(91), y - dp(8), x + dp(94), y + dp(18), paint);
        paint.setColor(0xFF86745A);
        rect.set(x - dp(73), y - dp(73), x + dp(73), y + dp(3));
        canvas.drawRect(rect, paint);
        paint.setColor(0xFFE8C995);
        rect.set(x - dp(66), y - dp(112), x + dp(66), y - dp(4));
        canvas.drawRect(rect, paint);
        paint.setColor(0xFF9C6A42);
        paint.setStrokeWidth(dp(4));
        canvas.drawLine(x - dp(60), y - dp(106), x - dp(60), y - dp(4), paint);
        canvas.drawLine(x + dp(60), y - dp(106), x + dp(60), y - dp(4), paint);
        canvas.drawLine(x, y - dp(110), x, y - dp(4), paint);
        Path roof = roofPath;
        roof.reset();
        roof.moveTo(x - dp(88), y - dp(108));
        roof.lineTo(x, y - dp(172));
        roof.lineTo(x + dp(88), y - dp(108));
        roof.lineTo(x + dp(70), y - dp(93));
        roof.lineTo(x, y - dp(145));
        roof.lineTo(x - dp(70), y - dp(93));
        roof.close();
        canvas.save();
        canvas.translate(dp(4), dp(6));
        paint.setColor(0x35101A28);
        canvas.drawPath(roof, paint);
        canvas.restore();
        paint.setColor(0xFF315E91);
        canvas.drawPath(roof, paint);
        paint.setColor(0xFF4D83BA);
        paint.setStrokeWidth(dp(3));
        canvas.drawLine(x - dp(69), y - dp(113), x, y - dp(160), paint);
        canvas.drawLine(x, y - dp(160), x + dp(69), y - dp(113), paint);
        paint.setColor(0x558CB8E3);
        paint.setStrokeWidth(dp(1.5f));
        canvas.drawLine(x - dp(57), y - dp(116), x - dp(2), y - dp(155), paint);
        paint.setColor(0xFF68442D);
        rect.set(x - dp(14), y - dp(67), x + dp(14), y - dp(4));
        canvas.drawRoundRect(rect, dp(3), dp(3), paint);
        paint.setColor(0xFFFFD77C);
        canvas.drawCircle(x + dp(8), y - dp(34), dp(2), paint);
        paint.setColor(0xFF6FB3D0);
        rect.set(x - dp(51), y - dp(83), x - dp(25), y - dp(57));
        canvas.drawRect(rect, paint);
        rect.set(x + dp(25), y - dp(83), x + dp(51), y - dp(57));
        canvas.drawRect(rect, paint);
        paint.setColor(0xFF6E533A);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3));
        rect.set(x - dp(51), y - dp(83), x - dp(25), y - dp(57));
        canvas.drawRect(rect, paint);
        rect.set(x + dp(25), y - dp(83), x + dp(51), y - dp(57));
        canvas.drawRect(rect, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66FFFFFF);
        canvas.drawLine(x - dp(49), y - dp(80), x - dp(27), y - dp(80), paint);
        canvas.drawLine(x + dp(27), y - dp(80), x + dp(49), y - dp(80), paint);
    }

    private void drawFence(Canvas canvas, float gx, float gy) {
        float x = (gx - gy) * tileWidth * 0.5f;
        float y = (gx + gy) * tileHeight * 0.5f;
        paint.setColor(0x24151A20);
        canvas.drawOval(x - dp(5), y + dp(4), x + dp(132), y + dp(21), paint);
        paint.setColor(0xFF98643C);
        paint.setStrokeWidth(dp(5));
        canvas.drawLine(x, y, x + dp(122), y - dp(54), paint);
        paint.setStrokeWidth(dp(3));
        canvas.drawLine(x + dp(2), y + dp(10), x + dp(122), y - dp(44), paint);
        for (int i = 0; i <= 4; i++) {
            float px = x + dp(i * 30.4f);
            float py = y - dp(i * 13.6f);
            paint.setStrokeWidth(dp(5));
            canvas.drawLine(px, py - dp(9), px, py + dp(11), paint);
        }
    }

    private void drawFlowers(Canvas canvas, float gx, float gy) {
        float x = (gx - gy) * tileWidth * 0.5f;
        float y = (gx + gy) * tileHeight * 0.5f;
        int[] colors = {0xFFFFE6A6, 0xFFFFA7C3, 0xFFFFFFFF};
        paint.setColor(0x20151B20);
        canvas.drawOval(x - dp(26), y + dp(5), x + dp(27), y + dp(15), paint);
        for (int i = 0; i < 5; i++) {
            float px = x + dp((i - 2) * 10);
            float py = y + dp((i % 2) * 7);
            paint.setColor(colors[i % colors.length]);
            canvas.drawCircle(px, py, dp(3.2f), paint);
            paint.setColor(0xFFFFD45C);
            canvas.drawCircle(px, py, dp(1.2f), paint);
        }
    }

    private void drawSoftGroundShadow(Canvas canvas, float centerX, float footY,
                                      float halfWidth, float halfHeight) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x10000000);
        canvas.drawOval(centerX - halfWidth * 1.45f, footY - halfHeight * 0.35f,
                centerX + halfWidth * 1.45f, footY + halfHeight * 1.25f, paint);
        paint.setColor(0x22000000);
        canvas.drawOval(centerX - halfWidth, footY - halfHeight * 0.15f,
                centerX + halfWidth, footY + halfHeight, paint);
        paint.setColor(0x30000000);
        canvas.drawOval(centerX - halfWidth * 0.62f, footY - halfHeight * 0.05f,
                centerX + halfWidth * 0.62f, footY + halfHeight * 0.68f, paint);
    }

    private void drawHud(Canvas canvas) {
        float w = getWidth(), h = getHeight(), pad = dp(14);
        paint.setColor(0xCC142437);
        rect.set(pad, pad, pad + dp(205), pad + dp(54));
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        paint.setColor(0xFF76B7F2);
        paint.setTextSize(dp(15));
        paint.setFakeBoldText(true);
        canvas.drawText("JIRIGEN  •  PROTOTYPE", pad + dp(13), pad + dp(23), paint);
        paint.setFakeBoldText(false);
        paint.setColor(0xFFE0E9F3);
        paint.setTextSize(dp(11));
        canvas.drawText("Robi  |  3/4 village test map", pad + dp(13), pad + dp(41), paint);
        paint.setColor(0xAA142437);
        rect.set(w - dp(188), pad, w - pad, pad + dp(40));
        canvas.drawRoundRect(rect, dp(10), dp(10), paint);
        paint.setColor(0xFFE9F1F8);
        paint.setTextSize(dp(11));
        canvas.drawText("TEST AREA  •  MOVE WITH JOYSTICK", w - dp(176), pad + dp(25), paint);

        joystickCenterX = dp(92);
        joystickCenterY = h - dp(92);
        joystickRadius = dp(61);
        paint.setColor(0x67202F43);
        canvas.drawCircle(joystickCenterX, joystickCenterY, joystickRadius, paint);
        paint.setColor(0xB8E1EAF4);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2));
        canvas.drawCircle(joystickCenterX, joystickCenterY, joystickRadius, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x557A9BB9);
        canvas.drawCircle(joystickCenterX, joystickCenterY, dp(26), paint);
        paint.setColor(0xFFE4EDF6);
        canvas.drawCircle(joystickCenterX + joystickX * dp(35),
                joystickCenterY + joystickY * dp(35), dp(21), paint);
        paint.setColor(0xFF7895B5);
        canvas.drawCircle(joystickCenterX + joystickX * dp(35),
                joystickCenterY + joystickY * dp(35), dp(15), paint);
        paint.setColor(0xCC142437);
        rect.set(w - dp(192), h - dp(51), w - dp(14), h - dp(14));
        canvas.drawRoundRect(rect, dp(10), dp(10), paint);
        paint.setColor(0xFFDCE7F0);
        paint.setTextSize(dp(10));
        canvas.drawText("Prototype: 4-direction walk cycle", w - dp(178), h - dp(28), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int index = event.getActionIndex();
                float x = event.getX(index), y = event.getY(index);
                if (activePointerId == MotionEvent.INVALID_POINTER_ID
                        && x < getWidth() * 0.48f && y > getHeight() * 0.34f) {
                    activePointerId = event.getPointerId(index);
                    updateJoystick(x, y);
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE:
                if (activePointerId != MotionEvent.INVALID_POINTER_ID) {
                    int index = event.findPointerIndex(activePointerId);
                    if (index >= 0) updateJoystick(event.getX(index), event.getY(index));
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == activePointerId) resetJoystick();
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                resetJoystick();
                return true;
            default:
                return true;
        }
    }

    private void updateJoystick(float x, float y) {
        float dx = x - joystickCenterX, dy = y - joystickCenterY;
        float distance = (float) Math.hypot(dx, dy);
        float limit = Math.max(joystickRadius, dp(45));
        if (distance > limit) { dx = dx / distance * limit; dy = dy / distance * limit; }
        joystickX = clamp(dx / limit, -1f, 1f);
        joystickY = clamp(dy / limit, -1f, 1f);
        invalidate();
    }

    private void resetJoystick() {
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        joystickX = 0f;
        joystickY = 0f;
        invalidate();
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        pause();
        character.release();
        super.onDetachedFromWindow();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
