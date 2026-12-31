package pl.wynos.customizer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;

public class Hud {
    /** @return true when the vanilla crosshair should be hidden */
    public static boolean render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Config cfg = Config.INSTANCE;
        if (!cfg.enabled || mc.player == null || mc.player.isSpectator()
                || !mc.options.getPerspective().isFirstPerson()
                || mc.getDebugHud().shouldShowDebugHud()) return false;

        boolean target = mc.targetedEntity instanceof LivingEntity e && e.isAlive();
        int cx = mc.getWindow().getFramebufferWidth() / 2;
        int cy = mc.getWindow().getFramebufferHeight() / 2;
        float inv = (float) (1.0 / mc.getWindow().getScaleFactor());

        Draw.push(ctx, inv);
        draw(ctx, cfg.current.crosshair, cx, cy, 1f, target);
        if (cfg.current.indicatorEnabled) {
            float p = mc.player.getAttackCooldownProgress(0f);
            // loading: only the filled part; full: shown only while aiming at a living target
            if (p < 1f || target) draw(ctx, cfg.current.indicator, cx, cy, p, target);
        }
        Draw.pop(ctx);
        return true;
    }

    /** Draws a design centred on (cx, cy), in real screen pixels. */
    public static void draw(DrawContext ctx, Design d, int cx, int cy, float progress, boolean target) {
        float s = d.scale / 100f;
        int left = cx - Math.round(d.size * s / 2) + d.offsetX;
        int top = cy - Math.round(d.size * s / 2) + d.offsetY;
        boolean useTarget = target && d.targetEnabled;
        int color = useTarget ? d.targetColor : d.color;
        for (int[] r : d.rects(progress)) {
            int x1 = left + (int) (r[0] * s), y1 = top + (int) (r[1] * s);
            int x2 = Math.max(x1 + 1, left + (int) (r[2] * s)), y2 = Math.max(y1 + 1, top + (int) (r[3] * s));
            if (d.adaptive) {
                // same inverting blend as the vanilla crosshair
                Draw.invert(ctx, x1, y1, x2 - x1, y2 - y1);
                // on target: tint it, so it still gets darker/lighter with the background
                if (useTarget) ctx.fill(x1, y1, x2, y2, 0x99000000 | color);
            } else {
                ctx.fill(x1, y1, x2, y2, 0xFF000000 | color);
            }
        }
    }
}
