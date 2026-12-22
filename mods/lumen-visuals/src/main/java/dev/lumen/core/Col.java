package dev.lumen.core;

public final class Col {
    private Col() {}

    public static int alpha(int argb, float mul) {
        int a = Math.round((argb >>> 24) * Math.max(0, Math.min(1, mul)));
        return argb & 0xFFFFFF | a << 24;
    }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            r |= Math.round(x + (y - x) * t) << s;
        }
        return r;
    }

    /** Свой HSB вместо java.awt: на Android-лаунчерах AWT может не загрузиться. */
    public static int hsb(float h, float s, float b) {
        h = (h - (float) Math.floor(h)) * 6;
        int rgb = 0;
        for (int n : new int[]{5, 3, 1}) {
            float k = (n + h) % 6, v = b - b * s * Math.max(0, Math.min(1, Math.min(k, 4 - k)));
            rgb = rgb << 8 | Math.round(v * 255);
        }
        return 0xFF000000 | rgb;
    }

    public static float[] toHsb(int c) {
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b)), h = 0;
        if (d > 0) h = max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d;
        h /= 6;
        return new float[]{h < 0 ? h + 1 : h, max == 0 ? 0 : d / max, max};
    }

    public static float approach(float cur, float target, float speed, float dt) {
        return cur + (target - cur) * (1 - (float) Math.exp(-speed * dt));
    }
}
