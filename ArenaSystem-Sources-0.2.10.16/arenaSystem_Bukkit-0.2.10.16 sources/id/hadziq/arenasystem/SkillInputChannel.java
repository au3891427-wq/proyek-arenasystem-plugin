package id.hadziq.arenasystem;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * Receives client-owned class keybind input from the ArenaSystem Fabric mod.
 * This is the sole server ingress for primary, secondary, Assassin off-hand, and Sniper aim-lock inputs.
 * Wire format must match SkillInputProtocol on the client:
 * magic (4-byte big-endian), version (1 byte), action (1 byte).
 */
final class SkillInputChannel implements PluginMessageListener, Listener {
    static final String CHANNEL = "arenasystem:skill_input";
    private static final int MAGIC = 1095914313;
    private static final int VERSION = 1;
    private static final int MESSAGE_BYTES = 6;
    private static final int ACTION_PRIMARY = 1;
    private static final int ACTION_SECONDARY = 2;
    private static final int ACTION_ASSASSIN_OFFHAND = 3;
    private static final int ACTION_SNIPER_AIM_LOCK = 4;
    private static final long MIN_INPUT_INTERVAL_NANOS = 80_000_000L;

    private final ArenaSystemPlugin plugin;
    private final Map<UUID, Long> lastInputAtNanos = new HashMap<>();

    SkillInputChannel(ArenaSystemPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || player == null || message == null || message.length != MESSAGE_BYTES) {
            return;
        }

        ByteBuffer payload = ByteBuffer.wrap(message).order(ByteOrder.BIG_ENDIAN);
        int magic = payload.getInt();
        int version = Byte.toUnsignedInt(payload.get());
        int action = Byte.toUnsignedInt(payload.get());
        if (magic != MAGIC
            || version != VERSION
            || (action != ACTION_PRIMARY
                && action != ACTION_SECONDARY
                && action != ACTION_ASSASSIN_OFFHAND
                && action != ACTION_SNIPER_AIM_LOCK)) {
            return;
        }

        Runnable dispatch = () -> this.dispatchInput(player, action);
        if (Bukkit.isPrimaryThread()) {
            dispatch.run();
        } else {
            Bukkit.getScheduler().runTask(this.plugin, dispatch);
        }
    }

    private void dispatchInput(Player player, int action) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }

        long now = System.nanoTime();
        Long previous = this.lastInputAtNanos.get(player.getUniqueId());
        if (previous != null && now - previous < MIN_INPUT_INTERVAL_NANOS) {
            return;
        }
        this.lastInputAtNanos.put(player.getUniqueId(), now);

        ClassAbilityListener listener = this.plugin.classAbilityListener;
        if (listener != null) {
            listener.handleClientInput(player, action);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.lastInputAtNanos.remove(event.getPlayer().getUniqueId());
    }

    void unregister() {
        this.plugin.getServer().getMessenger().unregisterIncomingPluginChannel(this.plugin, CHANNEL);
        HandlerList.unregisterAll(this);
        this.lastInputAtNanos.clear();
    }
}
