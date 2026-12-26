package de.epapst.nametag;

/** Reine Mathematik: Farbe und Bewegung eines Buchstabens zu einem Zeitpunkt. */
public final class Animation {
    private Animation() {}

    public static int color(NametagStyle s, int index, int length, double t) {
        int rgb = palette(s, length <= 1 ? 0 : (double) index / (length - 1), false);
        if (s.effects.contains(Effect.GRADIENT)) rgb = palette(s, frac(index / 10.0 - t * 0.6), true);
        if (s.effects.contains(Effect.METALLIC)) {
            double v = 0.5 + 0.5 * Math.sin(index * 0.9 - t * 2.5);
            rgb = mix(mix(rgb, 0x6E7488, 0.6), 0xF4F6FF, v * v);
        }
        if (s.effects.contains(Effect.FIRE)) {
            double v = 0.5 + 0.5 * Math.sin(t * 11 + index * 2.3) * Math.sin(t * 7 + index);
            rgb = mix(0xFF3300, 0xFFDD22, v);
        }
        if (s.effects.contains(Effect.RAINBOW)) rgb = hsv(frac(index / 12.0 - t * 0.5), 0.85, 1);
        if (s.effects.contains(Effect.SHIMMER)) {
            double pos = frac(t * 0.55) * (length + 8) - 4;
            double near = Math.max(0, 1 - Math.abs(index - pos) / 2.0);
            rgb = mix(rgb, 0xFFFFFF, near);
        }
        return rgb;
    }

    /** Deckkraft 0..1 fuer Fade und Blinking. */
    public static double alpha(NametagStyle s, double t) {
        double a = 1;
        if (s.effects.contains(Effect.FADE)) a *= 0.6 + 0.4 * Math.sin(t * 3);
        if (s.effects.contains(Effect.BLINKING) && frac(t * 1.4) > 0.6) a *= 0.15;
        return a;
    }

    public record Motion(float dx, float dy, float scaleX, float scaleY, float shear, float rotation) {}

    public static Motion motion(NametagStyle s, int index, int length, double t) {
        double dx = 0, dy = 0, sx = 1, sy = 1, shear = 0, rot = 0;
        if (s.effects.contains(Effect.SHAKING)) {
            long step = (long) (t * 24);
            dx += noise(step, index) * 0.7;
            dy += noise(step + 977, index) * 0.7;
        }
        if (s.effects.contains(Effect.WAVING)) dy += Math.sin(t * 6 - index * 0.7) * 1.4;
        if (s.effects.contains(Effect.ITERATING)) {
            double pos = (t * 9) % (length + 5);
            dy -= Math.max(0, 1 - Math.abs(index - pos) / 1.5) * 2.5;
        }
        if (s.effects.contains(Effect.FLIPPING)) {
            double p = frac(t * 0.6 - index * 0.06);
            if (p < 0.3) {
                double c = Math.cos(p / 0.3 * Math.PI * 2);
                sy *= Math.max(0.08, Math.abs(c));
                // Drehen statt negativ skalieren, sonst wird der Buchstabe weggeschnitten
                if (c < 0) rot += Math.PI;
            }
        }
        if (s.effects.contains(Effect.SKEWING)) shear = Math.sin(t * 3.5) * 0.45;
        if (s.effects.contains(Effect.GROWING)) {
            double g = 1 + 0.35 * Math.max(0, Math.sin(t * 5 - index * 0.6));
            sx *= g;
            sy *= g;
        }
        return new Motion((float) dx, (float) dy, (float) sx, (float) sy, (float) shear, (float) rot);
    }

    static int palette(NametagStyle s, double u, boolean loop) {
        int n = s.colors.size();
        if (n == 1) return s.colors.get(0);
        double pos = u * (loop ? n : n - 1);
        int i = (int) Math.floor(pos);
        if (!loop) i = Math.min(i, n - 2);
        return mix(s.colors.get(i % n), s.colors.get((i + 1) % n), pos - i);
    }

    public static int mix(int a, int b, double f) {
        int r = (int) Math.round((a >> 16 & 255) * (1 - f) + (b >> 16 & 255) * f);
        int g = (int) Math.round((a >> 8 & 255) * (1 - f) + (b >> 8 & 255) * f);
        int bl = (int) Math.round((a & 255) * (1 - f) + (b & 255) * f);
        return r << 16 | g << 8 | bl;
    }

    static int hsv(double h, double s, double v) {
        double[] out = new double[3];
        int[] offsets = {5, 3, 1};
        for (int i = 0; i < 3; i++) {
            double k = (offsets[i] + h * 6) % 6;
            out[i] = v - v * s * Math.max(0, Math.min(1, Math.min(k, 4 - k)));
        }
        return (int) (out[0] * 255) << 16 | (int) (out[1] * 255) << 8 | (int) (out[2] * 255);
    }

    static double frac(double v) {
        return v - Math.floor(v);
    }

    static double noise(long a, long b) {
        long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (h & 0xFFFF) / 32767.5 - 1;
    }
}
