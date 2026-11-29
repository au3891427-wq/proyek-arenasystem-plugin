package id.hadziq.arenasystem.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Draws one compact cooldown bar directly above the crosshair.
 * The most recently activated cooldown is shown; all cooldown timers remain
 * tracked independently so another active timer can take over when it expires.
 */
final class AssassinOffhandCooldownHud {
    private static final int INDICATOR_WIDTH = 30;
    private static final int INDICATOR_HEIGHT = 3;
    private static final int INDICATOR_BORDER = 1;
    private static final int INDICATOR_GAP_ABOVE_CROSSHAIR = 2;
    private static final int INDICATOR_OUTLINE = -1508353;
    private static final int INDICATOR_BACKGROUND = -16046541;
    private static final int INDICATOR_PROGRESS = 0xFFE6E6E6;
    private static final Map<String, CooldownState> ACTIVE_COOLDOWNS = new ConcurrentHashMap<>();

    private AssassinOffhandCooldownHud() {
    }

    static void initialize() {
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.CROSSHAIR,
            Identifier.fromNamespaceAndPath("arstm_client0qb201", "assassin_offhand_cooldown"),
            AssassinOffhandCooldownHud::render
        );
    }

    static void startCooldown(int durationTicks) {
        startCooldown("assassin_offhand", durationTicks);
    }

    static void startCooldown(String cooldownId, int durationTicks) {
        if (cooldownId == null || cooldownId.isBlank()) {
            return;
        }

        int safeTicks = Math.max(1, Math.min(1200, durationTicks));
        ACTIVE_COOLDOWNS.put(
            cooldownId,
            new CooldownState(System.nanoTime(), safeTicks * 50_000_000L)
        );
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.player.isSpectator()) {
            return;
        }

        long now = System.nanoTime();
        CooldownState visibleCooldown = null;

        for (Map.Entry<String, CooldownState> entry : ACTIVE_COOLDOWNS.entrySet()) {
            CooldownState state = entry.getValue();
            if (now - state.startedAtNanos() >= state.durationNanos()) {
                ACTIVE_COOLDOWNS.remove(entry.getKey(), state);
                continue;
            }
            if (visibleCooldown == null || state.startedAtNanos() > visibleCooldown.startedAtNanos()) {
                visibleCooldown = state;
            }
        }

        if (visibleCooldown == null) {
            return;
        }

        float progress = Math.max(0.0F, Math.min(
            1.0F,
            (float) (now - visibleCooldown.startedAtNanos())
                / (float) visibleCooldown.durationNanos()
        ));
        int progressWidth = Math.min(INDICATOR_WIDTH, (int) (progress * INDICATOR_WIDTH));

        int totalWidth = INDICATOR_WIDTH + INDICATOR_BORDER * 2;
        int totalHeight = INDICATOR_HEIGHT + INDICATOR_BORDER * 2;
        int centerX = client.getWindow().getGuiScaledWidth() / 2;
        int centerY = client.getWindow().getGuiScaledHeight() / 2;
        int left = centerX - totalWidth / 2;
        int top = centerY - 7 - INDICATOR_GAP_ABOVE_CROSSHAIR - totalHeight;
        int innerLeft = left + INDICATOR_BORDER;
        int innerTop = top + INDICATOR_BORDER;

        graphics.fill(left, top, left + totalWidth, top + totalHeight, INDICATOR_OUTLINE);
        graphics.fill(
            innerLeft,
            innerTop,
            innerLeft + INDICATOR_WIDTH,
            innerTop + INDICATOR_HEIGHT,
            INDICATOR_BACKGROUND
        );
        if (progressWidth > 0) {
            graphics.fill(
                innerLeft,
                innerTop,
                innerLeft + progressWidth,
                innerTop + INDICATOR_HEIGHT,
                INDICATOR_PROGRESS
            );
        }
    }

    private record CooldownState(long startedAtNanos, long durationNanos) {
    }
}
