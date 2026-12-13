package id.jirigen.game;

import android.graphics.Bitmap;

/**
 * Builds a runtime-lit copy of the user's original sprite atlas.
 *
 * The source image is never edited: this pass only changes RGB lighting values.
 * Alpha, frame layout, pose pixels, silhouette, and animation timing are preserved.
 */
final class SpriteLighting {
    private static final float LIGHT_X = -0.48f;
    private static final float LIGHT_Y = -0.88f;

    private SpriteLighting() { }

    static Bitmap createLitAtlas(Bitmap source, int frameWidth, int frameHeight) {
        if (source == null || source.isRecycled()
                || frameWidth <= 0 || frameHeight <= 0
                || source.getWidth() % frameWidth != 0
                || source.getHeight() % frameHeight != 0) {
            return null;
        }

        final int width = source.getWidth();
        final int height = source.getHeight();
        final int[] input = new int[width * height];
        final int[] output = new int[width * height];
        final float[] luminance = new float[width * height];
        source.getPixels(input, 0, width, 0, 0, width, height);

        for (int i = 0; i < input.length; i++) {
            int pixel = input[i];
            if ((pixel >>> 24) == 0) continue;
            float red = ((pixel >>> 16) & 0xFF) / 255f;
            float green = ((pixel >>> 8) & 0xFF) / 255f;
            float blue = (pixel & 0xFF) / 255f;
            luminance[i] = red * 0.2126f + green * 0.7152f + blue * 0.0722f;
        }

        final int columns = width / frameWidth;
        final int rows = height / frameHeight;

        // Process each sprite cell independently so lighting never samples a
        // neighboring animation frame at a sheet boundary.
        for (int frameY = 0; frameY < rows; frameY++) {
            int top = frameY * frameHeight;
            int bottom = top + frameHeight - 1;
            for (int frameX = 0; frameX < columns; frameX++) {
                int left = frameX * frameWidth;
                int right = left + frameWidth - 1;

                for (int y = top; y <= bottom; y++) {
                    float v = (y - top + 0.5f) / frameHeight;
                    for (int x = left; x <= right; x++) {
                        int index = y * width + x;
                        int pixel = input[index];
                        int alpha = pixel >>> 24;
                        if (alpha == 0) {
                            output[index] = pixel;
                            continue;
                        }

                        float u = (x - left + 0.5f) / frameWidth;
                        float alphaLeft = alphaAt(input, width, x - 1, y, left, right, top, bottom);
                        float alphaRight = alphaAt(input, width, x + 1, y, left, right, top, bottom);
                        float alphaUp = alphaAt(input, width, x, y - 1, left, right, top, bottom);
                        float alphaDown = alphaAt(input, width, x, y + 1, left, right, top, bottom);

                        // The alpha gradient estimates the outside-facing contour normal.
                        float normalX = alphaLeft - alphaRight;
                        float normalY = alphaUp - alphaDown;
                        float normalLength = (float) Math.sqrt(
                                normalX * normalX + normalY * normalY);
                        float edgeStrength = clamp(normalLength / 255f, 0f, 1f);
                        float edgeLight = 0f;
                        float edgeShade = 0f;
                        if (normalLength > 0.01f) {
                            float facing = (normalX * LIGHT_X + normalY * LIGHT_Y) / normalLength;
                            edgeLight = edgeStrength * Math.max(0f, facing);
                            edgeShade = edgeStrength * Math.max(0f, -facing);
                        }

                        // Small luminance gradients add form to existing hair, skin and fabric
                        // details without painting new lines or changing the sprite silhouette.
                        float lumLeft = luminanceAt(luminance, width, x - 1, y, left, right, top, bottom);
                        float lumRight = luminanceAt(luminance, width, x + 1, y, left, right, top, bottom);
                        float lumUp = luminanceAt(luminance, width, x, y - 1, left, right, top, bottom);
                        float lumDown = luminanceAt(luminance, width, x, y + 1, left, right, top, bottom);
                        float detailLight = ((lumLeft - lumRight) * LIGHT_X
                                + (lumUp - lumDown) * LIGHT_Y) * 0.055f;

                        // Broad studio light from above-left, with a restrained cool shadow side.
                        float topLeftLight = (0.5f - v) * 0.095f + (0.5f - u) * 0.032f;
                        float ambientOcclusion = edgeStrength * 0.025f;
                        float intensity = clamp(1f + topLeftLight + detailLight
                                + edgeLight * 0.105f - edgeShade * 0.105f
                                - ambientOcclusion, 0.80f, 1.20f);
                        float warmth = topLeftLight * 0.24f + edgeLight * 0.035f
                                - edgeShade * 0.018f;

                        int red = (pixel >>> 16) & 0xFF;
                        int green = (pixel >>> 8) & 0xFF;
                        int blue = pixel & 0xFF;

                        int litRed = channel(red * (intensity + warmth) + edgeLight * 2.5f);
                        int litGreen = channel(green * (intensity + warmth * 0.08f)
                                + edgeLight * 1.2f);
                        int litBlue = channel(blue * (intensity - warmth * 0.42f
                                + edgeShade * 0.018f) + edgeShade * 1.4f);

                        // Keep original alpha exactly; only RGB receives the lighting grade.
                        output[index] = (alpha << 24) | (litRed << 16) | (litGreen << 8) | litBlue;
                    }
                }
            }
        }

        Bitmap lit = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        lit.setPixels(output, 0, width, 0, 0, width, height);
        lit.setDensity(source.getDensity());
        return lit;
    }

    private static float alphaAt(int[] pixels, int stride, int x, int y,
                                 int left, int right, int top, int bottom) {
        if (x < left || x > right || y < top || y > bottom) return 0f;
        return (pixels[y * stride + x] >>> 24) / 255f;
    }

    private static float luminanceAt(float[] values, int stride, int x, int y,
                                     int left, int right, int top, int bottom) {
        if (x < left || x > right || y < top || y > bottom) return 0f;
        return values[y * stride + x];
    }

    private static int channel(float value) {
        return Math.round(clamp(value, 0f, 255f));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
