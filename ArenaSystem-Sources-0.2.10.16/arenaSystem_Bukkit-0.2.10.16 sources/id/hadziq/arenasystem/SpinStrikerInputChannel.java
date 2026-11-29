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
import org.bukkit.inventory.EquipmentSlot;

/**
 * Receives the semantic skill-input packet sent by the ArenaSystem Fabric client.
 * The client chooses when to request an action; the server still validates the
 * held ArenaSystem item, match, class, cooldown, aim, and all combat outcomes.
 */
final class SpinStrikerInputChannel implements PluginMessageListener, Listener {
    static final String CHANNEL = "arenasystem:spinstriker_input";
    static final String COOLDOWN_CHANNEL = "arenasystem:spinstriker_offhand_cooldown";
    static final int COOLDOWN_OFFHAND_DEPLOY = 1;
    static final int COOLDOWN_DISK_THROW = 2;
    static final int COOLDOWN_DUAL_BEHEADED = 3;
    static final int COOLDOWN_VACUUM_DISK = 4;
    private static final int INPUT_USE_HELD_SKILL = 1;
    private static final int INPUT_MAIN_HAND = 0;
    private static final int INPUT_OFF_HAND = 1;
    private static final long MIN_INPUT_INTERVAL_NANOS = 80_000_000L;

    private final ArenaSystemPlugin plugin;
    private final Map<UUID, Map<EquipmentSlot, Long>> lastInputAtNanos = new HashMap<>();

    SpinStrikerInputChannel(ArenaSystemPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, COOLDOWN_CHANNEL);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel)
            || player == null
            || message == null
            || message.length != 2 || Byte.toUnsignedInt(message[0]) != INPUT_USE_HELD_SKILL
            || (Byte.toUnsignedInt(message[1]) != INPUT_MAIN_HAND && Byte.toUnsignedInt(message[1]) != INPUT_OFF_HAND)) {
            return;
        }

        EquipmentSlot selectedHand = Byte.toUnsignedInt(message[1]) == INPUT_OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
        Runnable dispatch = () -> this.dispatchInput(player, selectedHand);
        if (Bukkit.isPrimaryThread()) {
            dispatch.run();
        } else {
            Bukkit.getScheduler().runTask(this.plugin, dispatch);
        }
    }

    private void dispatchInput(Player player, EquipmentSlot selectedHand) {
        if (!player.isOnline() || player.isDead()) {
            return;
        }

        long now = System.nanoTime();
        Map<EquipmentSlot, Long> playerInputs = this.lastInputAtNanos.computeIfAbsent(
            player.getUniqueId(),
            ignored -> new HashMap<>()
        );
        Long previous = playerInputs.get(selectedHand);
        if (previous != null && now - previous < MIN_INPUT_INTERVAL_NANOS) {
            return;
        }
        playerInputs.put(selectedHand, now);

        SpinStrikerListener listener = this.plugin.spinStrikerListener;
        if (listener != null) {
            listener.handleClientInput(player, selectedHand);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        this.lastInputAtNanos.remove(event.getPlayer().getUniqueId());
    }

    void unregister() {
        this.plugin.getServer().getMessenger().unregisterIncomingPluginChannel(this.plugin, CHANNEL);
        this.plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(this.plugin, COOLDOWN_CHANNEL);
        HandlerList.unregisterAll(this);
        this.lastInputAtNanos.clear();
    }
}
