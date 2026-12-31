package pl.wynos.customizer;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public class Draw {
    private static final Identifier WHITE = Identifier.of("customizer", "textures/white.png");

    public static void push(DrawContext ctx, float s) { ctx.getMatrices().push(); ctx.getMatrices().scale(s, s, 1f); }

    public static void pop(DrawContext ctx) { ctx.getMatrices().pop(); }

    public static void invert(DrawContext ctx, int x, int y, int w, int h) {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SrcFactor.ONE_MINUS_DST_COLOR, GlStateManager.DstFactor.ONE_MINUS_SRC_COLOR,
                GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ZERO);
        ctx.drawTexture(WHITE, x, y, w, h, 0f, 0f, 1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
