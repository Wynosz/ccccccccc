package pl.wynos.customizer;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public class Draw {
    private static final Identifier WHITE = Identifier.of("customizer", "textures/white.png");

    public static void push(DrawContext ctx, float s) { ctx.getMatrices().pushMatrix(); ctx.getMatrices().scale(s, s); }

    public static void pop(DrawContext ctx) { ctx.getMatrices().popMatrix(); }

    public static void invert(DrawContext ctx, int x, int y, int w, int h) {
        ctx.drawTexture(RenderPipelines.CROSSHAIR, WHITE, x, y, 0f, 0f, w, h, w, h);
    }
}
