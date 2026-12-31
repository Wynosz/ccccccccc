package pl.wynos.customizer;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.function.IntConsumer;

public class EditorScreen extends Screen {
    private static final String[] TABS = {"Crosshair", "Indicator", "Profiles", "Import/Export"};
    private static final int[] SWATCHES = {0xFFFFFF, 0x000000, 0xFF3030, 0x30FF30, 0x3080FF, 0xFFFF30, 0x30FFFF, 0xFF30FF, 0xFF9020, 0x9040FF};
    private static final int CX = 202, CY = 24;

    private int tab, brush = 1, profileScroll;
    private boolean rebuild;
    // mouse state (polled, so the same code works on every 1.21.x version)
    private boolean leftWas = true, rightWas = true, click, rightClick, left, right, middle;
    private double mx, my, lastPx, lastPy, holdStart, lastRepeat;
    // canvas view: zoom = real pixels per cell
    private double zoom, panX, panY;
    private int viewSize, lastCellX = -1, lastCellY = -1;
    private TextFieldWidget colorField, targetField, nameField, codeField;
    private Config.Setup pending;
    private String codeText = "", message = "";

    public EditorScreen() { super(Text.literal("Customizer (Cross & Attack)")); }

    private Config.Setup setup() { return Config.INSTANCE.current; }
    private Design design() { return tab == 1 ? setup().indicator : setup().crosshair; }

    @Override
    protected void init() {
        colorField = targetField = nameField = codeField = null;
        if (tab < 2) {
            Design d = design();
            colorField = hexField(48, CY + 140, d.color, v -> d.color = v);
            targetField = hexField(48, CY + 154, d.targetColor, v -> d.targetColor = v);
        } else if (tab == 2) {
            nameField = addDrawableChild(new TextFieldWidget(textRenderer, 6, CY, 180, 14, Text.literal("Name")));
            nameField.setMaxLength(24);
        } else {
            codeField = addDrawableChild(new TextFieldWidget(textRenderer, 6, CY + 36, width - 80, 14, Text.literal("Code")));
            codeField.setMaxLength(2_000_000);
            codeField.setText(codeText);
            codeField.setChangedListener(this::readCode);
        }
    }

    private TextFieldWidget hexField(int x, int y, int value, IntConsumer set) {
        TextFieldWidget f = addDrawableChild(new TextFieldWidget(textRenderer, x, y, 58, 13, Text.literal("Hex")));
        f.setMaxLength(7);
        f.setText(String.format("#%06X", value));
        f.setChangedListener(s -> {
            String h = s.startsWith("#") ? s.substring(1) : s;
            if (h.matches("[0-9a-fA-F]{6}")) set.accept(Integer.parseInt(h, 16));
        });
        return f;
    }

    private void readCode(String s) {
        codeText = s;
        pending = s.isEmpty() ? null : Config.importCode(s);
        message = s.isEmpty() || pending != null ? "" : "Invalid code";
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xE0101418);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        poll();
        for (int i = 0; i < TABS.length; i++) {
            if (button(ctx, TABS[i], 6 + i * 82, 4, 80, tab == i) && tab != i) {
                tab = i; zoom = 0; message = ""; rebuild = true;
            }
        }
        if (!rebuild) {
            if (tab < 2) editor(ctx);
            else if (tab == 2) profiles(ctx);
            else importExport(ctx);
        }
        if (rebuild) { rebuild = false; clearAndInit(); }
    }

    private void poll() {
        var w = client.getWindow();
        long h = w.getHandle();
        boolean l = GLFW.glfwGetMouseButton(h, 0) == 1, r = GLFW.glfwGetMouseButton(h, 1) == 1;
        middle = GLFW.glfwGetMouseButton(h, 2) == 1;
        click = l && !leftWas;
        rightClick = r && !rightWas;
        left = leftWas = l;
        right = rightWas = r;
        if (click) { holdStart = GLFW.glfwGetTime(); lastRepeat = 0; }
        mx = client.mouse.getX() * w.getScaledWidth() / w.getWidth();
        my = client.mouse.getY() * w.getScaledHeight() / w.getHeight();
    }

    private boolean over(int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private boolean button(DrawContext ctx, String label, int x, int y, int w, boolean active) {
        boolean hover = over(x, y, w, 13);
        ctx.fill(x, y, x + w, y + 13, active ? 0xFF2E7D5B : hover ? 0xFF4A5560 : 0xFF2B333B);
        text(ctx, label, x + (w - textRenderer.getWidth(label)) / 2, y + 3);
        return hover && click;
    }

    private void text(DrawContext ctx, String s, int x, int y) { ctx.drawTextWithShadow(textRenderer, s, x, y, 0xFFFFFFFF); }

    /** "-  value  +" row; holding the button repeats. */
    private int stepper(DrawContext ctx, String name, int y, int value, int step, int min, int max) {
        text(ctx, name, 6, y + 3);
        text(ctx, String.valueOf(value), 110, y + 3);
        int v = value;
        if (held(ctx, "-", 80, y)) v -= step;
        if (held(ctx, "+", 150, y)) v += step;
        return Design.clamp(v, min, max);
    }

    private boolean held(DrawContext ctx, String label, int x, int y) {
        if (button(ctx, label, x, y, 20, false)) return true;
        double now = GLFW.glfwGetTime();
        if (left && over(x, y, 20, 13) && now - holdStart > 0.4 && now - lastRepeat > 0.05) { lastRepeat = now; return true; }
        return false;
    }

    private void editor(DrawContext ctx) {
        Design d = design();
        for (int i = 0; i < Design.SHAPES.length; i++) {
            String s = Design.SHAPES[i];
            if (button(ctx, s.replace("Circle+Dot", "Circ+Dot"), 6 + (i % 4) * 48, CY + (i / 4) * 14, 47, d.shape.equals(s))) {
                d.shape = s;
                d.radial = s.startsWith("Circle");
                d.generate();
                d.version++;
            }
        }
        int y = CY + 42;
        text(ctx, "Size", 6, y + 3);
        for (int i = 0; i < Design.SIZES.length; i++) {
            int n = Design.SIZES[i];
            if (button(ctx, String.valueOf(n), 32 + i * 27, y, 26, d.size == n)) { d.resize(n); zoom = 0; }
        }
        int t = stepper(ctx, "Thickness", y += 14, d.thickness, 1, 1, d.size / 2);
        int l = stepper(ctx, "Length", y += 14, d.length, 1, 1, d.size / 2);
        int g = stepper(ctx, "Gap", y += 14, d.gap, 1, 0, d.size / 2);
        if (t != d.thickness || l != d.length || g != d.gap) { d.thickness = t; d.length = l; d.gap = g; d.generate(); }
        d.scale = stepper(ctx, "Scale %", y += 14, d.scale, 25, 25, 800);
        d.offsetX = stepper(ctx, "Position X", y += 14, d.offsetX, 1, -2000, 2000);
        d.offsetY = stepper(ctx, "Position Y", y += 14, d.offsetY, 1, -2000, 2000);
        text(ctx, "Color", 6, CY + 143);
        text(ctx, "Target", 6, CY + 157);
        ctx.fill(109, CY + 140, 122, CY + 153, 0xFF000000 | d.color);
        ctx.fill(109, CY + 154, 122, CY + 167, 0xFF000000 | d.targetColor);
        if (button(ctx, d.targetEnabled ? "On target: ON" : "On target: OFF", 125, CY + 154, 73, d.targetEnabled)) d.targetEnabled = !d.targetEnabled;
        if (button(ctx, d.adaptive ? "Adaptive: ON" : "Adaptive: OFF", 6, CY + 169, 94, d.adaptive)) d.adaptive = !d.adaptive;
        if (tab == 0) {
            if (button(ctx, Config.INSTANCE.enabled ? "Mod: ON" : "Mod: OFF", 104, CY + 169, 94, Config.INSTANCE.enabled))
                Config.INSTANCE.enabled = !Config.INSTANCE.enabled;
        } else {
            boolean on = setup().indicatorEnabled;
            if (button(ctx, on ? "Indicator: ON" : "Indicator: OFF", 104, CY + 169, 94, on)) setup().indicatorEnabled = !on;
            if (button(ctx, "Load from: " + Design.DIRS[d.direction], 6, CY + 183, 94, false)) { d.direction = (d.direction + 1) % 4; d.version++; }
            if (button(ctx, d.radial ? "Fill: Radial" : "Fill: Linear", 104, CY + 183, 94, false)) { d.radial = !d.radial; d.version++; }
        }
        canvas(ctx, d);
    }

    private void canvas(DrawContext ctx, Design d) {
        int side = Math.max(64, Math.min(width - CX - 76, height - CY - 36));
        var w = client.getWindow();
        double gs = w.getScaleFactor();
        int px0 = (int) Math.round(CX * gs), py0 = (int) Math.round(CY * gs), sidePx = (int) (side * gs);
        double fit = (double) sidePx / d.size;
        if (zoom == 0 || viewSize != d.size) { zoom = fit; panX = panY = 0; viewSize = d.size; }

        double px = mx * gs, py = my * gs;
        boolean inside = over(CX, CY, side, side);
        if (middle && inside) { panX -= (px - lastPx) / zoom; panY -= (py - lastPy) / zoom; }
        lastPx = px; lastPy = py;
        int cellX = (int) Math.floor((px - px0) / zoom + panX), cellY = (int) Math.floor((py - py0) / zoom + panY);
        if (inside && (left || right)) {
            if (lastCellX < 0) { lastCellX = cellX; lastCellY = cellY; }
            int steps = Math.max(1, Math.max(Math.abs(cellX - lastCellX), Math.abs(cellY - lastCellY)));
            for (int i = 0; i <= steps; i++) {
                int x = lastCellX + (cellX - lastCellX) * i / steps - brush / 2;
                int y = lastCellY + (cellY - lastCellY) * i / steps - brush / 2;
                for (int bx = 0; bx < brush; bx++)
                    for (int by = 0; by < brush; by++) d.set(x + bx, y + by, left);
            }
            d.shape = "Custom";
            lastCellX = cellX; lastCellY = cellY;
        } else lastCellX = -1;

        ctx.fill(CX - 1, CY - 1, CX + side + 1, CY + side + 1, 0xFF6B7682);
        ctx.fill(CX, CY, CX + side, CY + side, 0xFF1D2227);
        ctx.enableScissor(CX, CY, CX + side, CY + side);
        Draw.push(ctx, (float) (1 / gs));
        int ex = px0 + (int) ((d.size - panX) * zoom), ey = py0 + (int) ((d.size - panY) * zoom);
        int sx = px0 - (int) (panX * zoom), sy = py0 - (int) (panY * zoom);
        ctx.fill(sx, sy, ex, ey, 0xFF262D34);
        for (int[] r : d.rects(1f)) {
            ctx.fill(px0 + (int) ((r[0] - panX) * zoom), py0 + (int) ((r[1] - panY) * zoom),
                    px0 + (int) ((r[2] - panX) * zoom), py0 + (int) ((r[3] - panY) * zoom), 0xFF000000 | (d.color == 0 ? 0x808080 : d.color));
        }
        if (zoom >= 6) {
            for (int i = 0; i <= d.size; i++) {
                int gx = px0 + (int) ((i - panX) * zoom), gy = py0 + (int) ((i - panY) * zoom);
                ctx.fill(gx, sy, gx + 1, ey, 0x40FFFFFF);
                ctx.fill(sx, gy, ex, gy + 1, 0x40FFFFFF);
            }
        }
        Draw.pop(ctx);
        ctx.disableScissor();

        int by = CY + side + 3;
        if (button(ctx, "Brush " + brush, CX, by, 52, false)) brush = brush >= 32 ? 1 : brush * 2;
        if (button(ctx, "Clear", CX + 55, by, 36, false)) d.clear();
        if (button(ctx, "Fit", CX + 94, by, 24, false)) zoom = 0;
        for (int i = 0; i < SWATCHES.length; i++) {
            int x = CX + i * 13, y = by + 16;
            ctx.fill(x, y, x + 12, y + 12, 0xFF000000 | SWATCHES[i]);
            if (over(x, y, 12, 12) && (click || rightClick)) {
                if (click) d.color = SWATCHES[i]; else d.targetColor = SWATCHES[i];
                rebuild = true;
            }
        }
        // live preview on a dark and a light background (left: normal, bottom: on target)
        int bx = CX + side + 6, bw = width - bx - 4;
        float p = tab == 1 ? (float) (GLFW.glfwGetTime() % 1.25) : 1f;
        preview(ctx, d, bx, CY, bw, Math.min(p, 1f), false);
        preview(ctx, d, bx, CY + bw + 4, bw, 1f, true);
    }

    private void preview(DrawContext ctx, Design d, int x, int y, int s, float progress, boolean target) {
        ctx.fill(x, y, x + s / 2, y + s, 0xFF202020);
        ctx.fill(x + s / 2, y, x + s, y + s, 0xFFF0F0F0);
        text(ctx, target ? "Target" : "Preview", x + 2, y + 2);
        double gs = client.getWindow().getScaleFactor();
        ctx.enableScissor(x, y, x + s, y + s);
        Draw.push(ctx, (float) (1 / gs));
        Hud.draw(ctx, d, (int) ((x + s / 2.0) * gs) - d.offsetX, (int) ((y + s / 2.0) * gs) - d.offsetY, progress, target);
        Draw.pop(ctx);
        ctx.disableScissor();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (tab == 2) {
            profileScroll = Math.max(0, profileScroll - (int) Math.signum(vertical));
        } else if (tab < 2 && x >= CX && zoom > 0) {
            double gs = client.getWindow().getScaleFactor();
            double gx = (x - CX) * gs / zoom + panX, gy = (y - CY) * gs / zoom + panY;
            zoom = Math.max(0.25, Math.min(64, zoom * (vertical > 0 ? 1.25 : 0.8)));
            panX = gx - (x - CX) * gs / zoom;
            panY = gy - (y - CY) * gs / zoom;
        }
        return true;
    }

    private void profiles(DrawContext ctx) {
        var list = Config.INSTANCE.profiles;
        if (button(ctx, "Save current", 190, CY, 80, false)) {
            if (list.size() >= Config.MAX_PROFILES) message = "Limit of 30 profiles reached";
            else {
                Config.Setup s = Config.copy(setup());
                s.name = nameField.getText().isBlank() ? "Profile " + (list.size() + 1) : nameField.getText();
                list.add(s);
                nameField.setText("");
                message = "Saved";
                Config.save();
            }
        }
        text(ctx, list.size() + "/30  " + message, 276, CY + 3);
        int rows = Math.max(1, (height - CY - 24) / 15);
        profileScroll = Math.min(profileScroll, Math.max(0, list.size() - rows));
        for (int i = profileScroll; i < Math.min(list.size(), profileScroll + rows); i++) {
            int y = CY + 20 + (i - profileScroll) * 15;
            text(ctx, (i + 1) + ". " + list.get(i).name, 6, y + 3);
            if (button(ctx, "Use", 190, y, 40, false)) {
                Config.INSTANCE.current = Config.copy(list.get(i));
                message = "Loaded " + list.get(i).name;
                Config.save();
            }
            if (button(ctx, "Delete", 234, y, 46, false)) { list.remove(i); Config.save(); break; }
        }
    }

    private void importExport(DrawContext ctx) {
        text(ctx, "Export", 6, CY + 3);
        if (button(ctx, "Copy code to clipboard", 50, CY, 140, false)) {
            client.keyboard.setClipboard(Config.exportCode(setup()));
            message = "Copied!";
        }
        text(ctx, "Import: paste a code below", 6, CY + 24);
        if (button(ctx, "Paste", width - 68, CY + 36, 62, false)) codeField.setText(client.keyboard.getClipboard().trim());
        text(ctx, message, 6, CY + 56);
        if (pending == null) return;
        int y = CY + 68, s = Math.max(48, Math.min(110, height - y - 24));
        ctx.fill(6, y, 6 + s, y + s, 0xFF505860);
        double gs = client.getWindow().getScaleFactor();
        ctx.enableScissor(6, y, 6 + s, y + s);
        Draw.push(ctx, (float) (1 / gs));
        int cx = (int) ((6 + s / 2.0) * gs), cy = (int) ((y + s / 2.0) * gs);
        Hud.draw(ctx, pending.crosshair, cx, cy, 1f, false);
        if (pending.indicatorEnabled) Hud.draw(ctx, pending.indicator, cx, cy, 1f, false);
        Draw.pop(ctx);
        ctx.disableScissor();
        if (button(ctx, "Cancel", 6, y + s + 4, 54, false)) { codeField.setText(""); }
        else if (button(ctx, "Apply", 64, y + s + 4, 54, false)) {
            Config.INSTANCE.current = pending;
            Config.save();
            codeField.setText("");
            message = "Applied!";
        }
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() { return false; }
}
