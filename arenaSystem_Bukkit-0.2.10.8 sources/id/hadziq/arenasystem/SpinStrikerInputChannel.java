package id.hadziq.arenasystem;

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
 * Receives the semantic skill-input packet sent by the ArenaSystem Fabric client.
 * The client chooses when to request an action; the server still validates the
 * held ArenaSystem item, match, class, cooldown, aim, and all combat outcomes.
 */
final class SpinStrikerInputChannel implements PluginMessageListener, Listener {
    static final String CHANNEL = "arenasystem:spinstriker_input";
    private static final int INPUT_USE_HELD_SKILL = 1;
    private static final long MIN_INPUT_INTERVAL_NANOS = 80_000_000L;

    private final ArenaSystemPlugin plugin;
    private final Map<UUID, Long> lastInputAtNanos = new HashMap<>();

    SpinStrikerInputChannel(ArenaSystemPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel)
            || player == null
            || message == null
            || message.length != 1
            || Byte.toUnsignedInt(message[0]) != INPUT_USE_HELD_SKILL) {
            return;
        }

        Runnable dispatch = () -> this.dispatchInput(player);
        if (Bukkit.isPrimaryThread()) {
            dispatch.run();
        } else {
            Bukkit.getScheduler().runTask(this.plugin, dispatch);
        }
    }

    private void dispatchInput(Player player) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }

        long now = System.nanoTime();
        Long previous = this.lastInputAtNanos.put(player.getUniqueId(), now);
        if (previous != null && now - previous < MIN_INPUT_INTERVAL_NANOS) {
            return;
        }

        SpinStrikerListener listener = this.plugin.spinStrikerListener;
        if (listener != null) {
            listener.handleClientInput(player);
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
