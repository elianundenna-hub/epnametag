package de.epapst.nametag;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Legt sich um einen Buchstaben und aendert Farbe (createGlyph) und Position (render).
 * Ueber Java-Proxys, damit kleine Signatur-Aenderungen von Mojang nichts kaputt machen.
 */
public final class GlyphEffects {
    private GlyphEffects() {}

    private static final int FULL_BRIGHT = 0xF000F0;

    public static BakedGlyph wrap(BakedGlyph glyph, Style style) {
        Integer marker = style.getShadowColor();
        if (marker == null || marker >>> 24 != 1) return glyph;
        UUID id = Styles.bySlot(marker >> 16 & 255);
        int index = marker >> 8 & 255;
        int length = marker & 255;
        return (BakedGlyph) Proxy.newProxyInstance(BakedGlyph.class.getClassLoader(), new Class<?>[] {BakedGlyph.class},
                (proxy, method, args) -> {
                    if (!method.getName().equals("createGlyph")) return call(glyph, proxy, method, args);
                    return create(glyph, method, args, id == null ? null : Styles.of(id), index, length);
                });
    }

    private record Ghost(Object renderable, float dx, float dy) {}

    private static Object create(BakedGlyph glyph, Method method, Object[] args, NametagStyle s, int index, int length)
            throws Throwable {
        List<Integer> ints = new ArrayList<>();
        List<Integer> floats = new ArrayList<>();
        Class<?>[] types = method.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            if (types[i] == int.class) ints.add(i);
            if (types[i] == float.class) floats.add(i);
        }
        if (ints.size() < 2 || floats.size() < 2) return invoke(glyph, method, args);
        int colorArg = ints.get(0);
        int shadowArg = ints.get(1);
        int original = (Integer) args[colorArg];
        Object[] main = args.clone();

        if (s == null) { // Style wurde abgeschaltet: normal mit normalem Schatten
            main[shadowArg] = shade(original);
            return invoke(glyph, method, main);
        }

        double t = now();
        int rgb = Animation.color(s, index, length, t);
        int alpha = (int) ((original >>> 24) * Animation.alpha(s, t));
        main[colorArg] = alpha << 24 | rgb;
        main[shadowArg] = s.effects.contains(Effect.GLOWING) || s.effects.contains(Effect.OUTLINE)
                ? 0 : shade(alpha << 24 | rgb);
        Object renderable = invoke(glyph, method, main);
        if (renderable == null) return null; // Leerzeichen

        List<Ghost> ghosts = new ArrayList<>();
        if (s.effects.contains(Effect.GLOWING)) {
            double pulse = 0.75 + 0.25 * Math.sin(t * 4);
            ring(ghosts, glyph, method, args, ints, (int) (alpha * 0.16 * pulse) << 24 | rgb, 1.8f);
            ring(ghosts, glyph, method, args, ints, (int) (alpha * 0.34 * pulse) << 24 | rgb, 0.9f);
        }
        if (s.effects.contains(Effect.OUTLINE)) {
            ring(ghosts, glyph, method, args, ints, alpha << 24 | Animation.mix(rgb, 0x000000, 0.85), 1f);
        }
        if (s.effects.contains(Effect.CHROMATIC)) {
            ghost(ghosts, glyph, method, args, ints, (alpha * 3 / 4) << 24 | 0xFF2244, -0.8f, 0);
            ghost(ghosts, glyph, method, args, ints, (alpha * 3 / 4) << 24 | 0x22EEFF, 0.8f, 0);
        }
        if (s.effects.contains(Effect.FIRE)) {
            float flicker = (float) Math.sin(t * 13 + index * 1.7);
            ghost(ghosts, glyph, method, args, ints, (alpha / 2) << 24 | 0xFF6600, flicker * 0.4f, -1.2f);
            ghost(ghosts, glyph, method, args, ints, (alpha / 4) << 24 | 0xCC1100, -flicker * 0.6f, -2.4f);
        }

        float centerX = (Float) args[floats.get(0)] + 3f;
        float centerY = (Float) args[floats.get(1)] + 4f;
        boolean bright = s.effects.contains(Effect.GLOWING);

        Set<Class<?>> interfaces = new LinkedHashSet<>();
        collect(renderable.getClass(), interfaces);
        InvocationHandler handler = (proxy, m, a) -> {
            int matrixArg = -1;
            Class<?>[] p = m.getParameterTypes();
            for (int i = 0; i < p.length; i++) {
                if (p[i] == Matrix4f.class || p[i] == Matrix4fc.class) matrixArg = i;
            }
            if (matrixArg < 0) return call(renderable, proxy, m, a);

            var motion = Animation.motion(s, index, length, now());
            Matrix4f base = new Matrix4f((Matrix4fc) a[matrixArg])
                    .translate(centerX + motion.dx(), centerY + motion.dy(), 0)
                    .rotateZ(motion.rotation())
                    .mul(new Matrix4f().m10(motion.shear()))
                    .scale(motion.scaleX(), motion.scaleY(), 1)
                    .translate(-centerX, -centerY, 0);
            Object[] copy = a.clone();
            if (bright) {
                for (int i = 0; i < p.length; i++) if (p[i] == int.class) copy[i] = FULL_BRIGHT;
            }
            for (Ghost g : ghosts) {
                copy[matrixArg] = new Matrix4f(base).translate(g.dx, g.dy, 0);
                invoke(g.renderable, m, copy);
            }
            copy[matrixArg] = base;
            return invoke(renderable, m, copy);
        };
        return Proxy.newProxyInstance(BakedGlyph.class.getClassLoader(), interfaces.toArray(Class<?>[]::new), handler);
    }

    private static void ring(List<Ghost> out, BakedGlyph glyph, Method method, Object[] args, List<Integer> ints,
            int argb, float radius) throws Throwable {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                if (x != 0 || y != 0) ghost(out, glyph, method, args, ints, argb, x * radius, y * radius);
            }
        }
    }

    private static void ghost(List<Ghost> out, BakedGlyph glyph, Method method, Object[] args, List<Integer> ints,
            int argb, float dx, float dy) throws Throwable {
        // Unter ca. 10% Deckkraft verwirft der Text-Shader die Pixel ohnehin
        if (argb >>> 24 < 26) return;
        Object[] copy = args.clone();
        copy[ints.get(0)] = argb;
        copy[ints.get(1)] = 0;
        Object renderable = invoke(glyph, method, copy);
        if (renderable != null) out.add(new Ghost(renderable, dx, dy));
    }

    private static int shade(int argb) {
        return argb & 0xFF000000 | (argb & 0xFCFCFC) >> 2;
    }

    private static double now() {
        return (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000.0;
    }

    private static void collect(Class<?> type, Set<Class<?>> out) {
        if (type == null) return;
        for (Class<?> i : type.getInterfaces()) {
            if (java.lang.reflect.Modifier.isPublic(i.getModifiers()) && !i.isSealed()) out.add(i);
            else collect(i, out);
        }
        collect(type.getSuperclass(), out);
    }

    private static Object call(Object target, Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) {
            return switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                default -> target.toString();
            };
        }
        return invoke(target, method, args);
    }

    private static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
