package pl.wynos.customizer;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** One editable picture (crosshair or attack indicator): pixels + look. */
public class Design {
    public static final int[] SIZES = {16, 32, 64, 128, 256, 512};
    public static final String[] SHAPES = {"Cross", "Cross+Dot", "Dot", "Circle", "Circle+Dot", "Arrow", "Chevron", "Square", "Bar", "Custom"};
    public static final String[] DIRS = {"Left", "Top", "Right", "Bottom"};

    public String shape = "Cross";
    public int size = 32, thickness = 2, length = 9, gap = 3;
    public int scale = 200, offsetX = 0, offsetY = 0;
    public int color = 0xFFFFFF, targetColor = 0xFF3030;
    public boolean adaptive = false, targetEnabled = true, radial = false;
    public int direction = 0;
    public String pixels = "";

    private transient BitSet bits;
    public transient int version;
    private transient List<int[]> cache;
    private transient int cacheStep = -1, cacheVersion = -1;
    private transient List<int[]> full;
    private transient int fullVersion = -1;

    public BitSet bits() {
        if (bits == null) bits = decode(pixels, size);
        return bits;
    }

    public boolean get(int x, int y) { return bits().get(y * size + x); }

    public void set(int x, int y, boolean on) {
        if (x < 0 || y < 0 || x >= size || y >= size) return;
        bits().set(y * size + x, on);
        version++;
    }

    public void clear() { bits().clear(); shape = "Custom"; version++; }

    /** Writes the bitmap back into the savable string. */
    public Design pack() {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (GZIPOutputStream z = new GZIPOutputStream(out)) { z.write(bits().toByteArray()); }
            pixels = Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return this;
    }

    private static BitSet decode(String s, int size) {
        if (s == null || s.isEmpty()) return new BitSet(size * size);
        try (InputStream z = new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(s)))) {
            return BitSet.valueOf(z.readNBytes(size * size / 8 + 8));
        } catch (Exception e) { return new BitSet(size * size); }
    }

    /** Fixes values that come from an imported code or a hand-edited file. */
    public Design sanitize() {
        if (Arrays.stream(SIZES).noneMatch(v -> v == size)) size = 32;
        if (!Arrays.asList(SHAPES).contains(shape)) shape = "Custom";
        thickness = clamp(thickness, 1, size / 2);
        length = clamp(length, 1, size / 2);
        gap = clamp(gap, 0, size / 2);
        scale = clamp(scale, 25, 800);
        offsetX = clamp(offsetX, -2000, 2000);
        offsetY = clamp(offsetY, -2000, 2000);
        direction = clamp(direction, 0, 3);
        color &= 0xFFFFFF;
        targetColor &= 0xFFFFFF;
        bits = null;
        version++;
        return this;
    }

    static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    public void resize(int n) {
        int old = size;
        if (n == old) return;
        BitSet before = bits(), after = new BitSet(n * n);
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++)
                if (before.get((y * old / n) * old + x * old / n)) after.set(y * n + x);
        size = n;
        bits = after;
        thickness = clamp(thickness * n / old, 1, n / 2);
        length = clamp(length * n / old, 1, n / 2);
        gap = clamp(gap * n / old, 0, n / 2);
        scale = clamp(scale * old / n, 25, 800);
        if (shape.equals("Custom")) version++; else generate();
    }

    /** Draws the chosen preset using thickness, length and gap. */
    public void generate() {
        if (shape.equals("Custom")) return;
        BitSet b = bits();
        b.clear();
        double c = size / 2.0, t = thickness, l = length, g = gap;
        double off = (thickness % 2 == 1) ? 0.5 : 0;
        boolean dot = shape.endsWith("+Dot") || shape.equals("Dot");
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double dx = x + 0.5 - c - off, dy = y + 0.5 - c - off;
                double ax = Math.abs(dx), ay = Math.abs(dy), d = Math.hypot(dx, dy), h = t / 2;
                boolean on = switch (shape) {
                    case "Cross", "Cross+Dot" -> (ax <= h && ay >= g && ay < g + l) || (ay <= h && ax >= g && ax < g + l);
                    case "Circle", "Circle+Dot" -> d >= g + l - t && d < g + l;
                    case "Square" -> Math.max(ax, ay) >= g + l - t && Math.max(ax, ay) < g + l;
                    case "Arrow" -> (ax <= h && dy >= -l && dy <= l) || (dy <= -l + l * 0.8 && dy >= -l && Math.abs(ax - (dy + l)) <= h);
                    case "Chevron" -> dy >= g && dy <= g + l && Math.abs(ax - (dy - g)) <= h;
                    case "Bar" -> ax <= l && Math.abs(dy - g) <= h;
                    default -> false;
                };
                if (dot && d <= Math.max(1, h)) on = true;
                if (on) b.set(y * size + x);
            }
        }
        version++;
    }

    /** Rectangles {x1,y1,x2,y2} of the pixels visible at the given load progress (0..1). */
    public List<int[]> rects(float progress) {
        int step = Math.round(clamp((int) (progress * 200), 0, 200));
        if (step == 200 && full != null && fullVersion == version) return full;
        if (cache != null && step == cacheStep && version == cacheVersion) return cache;
        BitSet b = bits();
        int minX = size, minY = size, maxX = 0, maxY = 0;
        for (int i = b.nextSetBit(0); i >= 0 && i < size * size; i = b.nextSetBit(i + 1)) {
            minX = Math.min(minX, i % size); maxX = Math.max(maxX, i % size + 1);
            minY = Math.min(minY, i / size); maxY = Math.max(maxY, i / size + 1);
        }
        double p = step / 200.0;
        List<int[]> out = new ArrayList<>();
        Map<Long, int[]> open = new HashMap<>();
        for (int y = minY; y < maxY; y++) {
            int start = -1;
            for (int x = minX; x <= maxX; x++) {
                boolean on = x < maxX && b.get(y * size + x) && (step >= 200 || loaded(x, y, p, minX, minY, maxX, maxY));
                if (on && start < 0) start = x;
                if (!on && start >= 0) {
                    long key = ((long) start << 32) | x;
                    int[] r = open.get(key);
                    if (r != null && r[3] == y) r[3] = y + 1;
                    else { r = new int[]{start, y, x, y + 1}; open.put(key, r); out.add(r); }
                    start = -1;
                }
            }
        }
        if (step == 200) { full = out; fullVersion = version; }
        else { cache = out; cacheStep = step; cacheVersion = version; }
        return out;
    }

    private boolean loaded(int x, int y, double p, int minX, int minY, int maxX, int maxY) {
        if (radial) {
            // clockwise on screen, starting at the chosen side
            double a = Math.atan2(y + 0.5 - size / 2.0, x + 0.5 - size / 2.0) / (Math.PI * 2);
            double start = new double[]{0.5, 0.75, 0.0, 0.25}[direction];
            return ((a - start + 2) % 1.0) < p;
        }
        double w = maxX - minX, h = maxY - minY;
        return switch (direction) {
            case 0 -> (x - minX + 0.5) / w <= p;
            case 1 -> (y - minY + 0.5) / h <= p;
            case 2 -> (maxX - x - 0.5) / w <= p;
            default -> (maxY - y - 0.5) / h <= p;
        };
    }

    public static Design defaultCrosshair() {
        Design d = new Design();
        d.generate();
        return d.pack();
    }

    public static Design defaultIndicator() {
        Design d = new Design();
        d.shape = "Circle"; d.radial = true; d.thickness = 2; d.length = 4; d.gap = 10; d.direction = 2;
        d.generate();
        return d.pack();
    }
}
