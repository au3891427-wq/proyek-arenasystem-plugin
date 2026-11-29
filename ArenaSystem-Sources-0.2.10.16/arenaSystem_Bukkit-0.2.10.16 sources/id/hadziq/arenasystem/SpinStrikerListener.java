package id.hadziq.arenasystem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.NamespacedKey;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class SpinStrikerListener implements Listener {
    private static final double MAX_TRAVEL = 18.0;
    private static final int MAX_RICOCHETS = 2;
    private static final double NORMAL_DAMAGE = 4.0;
    private static final double DUAL_DAMAGE = 2.4;
    private static final long THROW_DELAY_MILLIS = 1150L;
    private static final long OFFHAND_DEPLOY_DURATION_MILLIS = 8000L;
    private static final long DUAL_COOLDOWN_MILLIS = 25000L;
    private static final long VACUUM_COOLDOWN_MILLIS = 29000L;
    private static final long MOMENTUM_WINDOW_MILLIS = 4000L;
    private static final int MOMENTUM_MAX_STACKS = 2;
    private static final double MOMENTUM_SPEED_PER_STACK = 0.15;
    private static final double VACUUM_RADIUS = 3.5;
    private static final long VACUUM_TELEGRAPH_MILLIS = 500L;
    private static final long VACUUM_DURATION_MILLIS = 3000L;
    private static final long VACUUM_JUMP_LOCK_MILLIS = 750L;

    private final ArenaSystemPlugin plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey deployedUntilKey;
    private final Map<UUID, Long> throwReadyAt = new HashMap<>();
    private final Map<UUID, Long> dualReadyAt = new HashMap<>();
    private final Map<UUID, Long> vacuumReadyAt = new HashMap<>();
    private final Map<UUID, Long> deployedOffhandExpiresAt = new HashMap<>();
    private final Map<UUID, Momentum> momentum = new HashMap<>();
    private final Map<UUID, Long> jumpLockUntil = new HashMap<>();
    private final List<DiskProjectile> projectiles = new ArrayList<>();
    private final List<VacuumField> fields = new ArrayList<>();
    private final BukkitTask tickTask;

    SpinStrikerListener(ArenaSystemPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "spinstriker_item");
        this.deployedUntilKey = new NamespacedKey(plugin, "spinstriker_deployed_until");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        this.tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    static ItemStack createItem(
        ArenaSystemPlugin plugin,
        String id,
        Material material,
        String displayName,
        String... lore
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            List<String> lines = new ArrayList<>();
            lines.add(ChatColor.YELLOW + "Gunakan tombol Use ArenaSystem Skill (atur di Controls)");
            for (String line : lore) {
                lines.add(ChatColor.GRAY + line);
            }
            meta.setLore(lines);
            meta.setUnbreakable(true);
            meta.getPersistentDataContainer().set(
                new NamespacedKey(plugin, "spinstriker_item"),
                PersistentDataType.STRING,
                id
            );
            item.setItemMeta(meta);
        }
        if ("disk_thrower".equals(id)) applyThrowingDiskModel(item);
        return item;
    }

    static void applyThrowingDiskModel(ItemStack item) {
        if (item != null && !item.getType().isAir()) item.setData(DataComponentTypes.ITEM_MODEL, new NamespacedKey("arenasystem", "throwing_disk"));
    }

    private static ItemStack createThrowingDiskVisual() {
        ItemStack item = new ItemStack(Material.MUSIC_DISC_5);
        applyThrowingDiskModel(item);
        return item;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onSpinStrikerVanillaUse(PlayerInteractEvent event) {
        if (!event.getAction().name().startsWith("RIGHT_CLICK")) {
            return;
        }

        // SpinStriker abilities are activated only by the Fabric client input packet.
        // Cancel vanilla use so a right-click cannot also insert/use the disc item.
        if (this.readItemId(event.getItem()) != null) {
            event.setCancelled(true);
        }
    }

    void handleClientInput(Player player, EquipmentSlot selectedHand) {
        if (player == null || !player.isOnline() || player.isDead() || selectedHand == null) return;
        ItemStack heldItem = selectedHand == EquipmentSlot.OFF_HAND ? player.getInventory().getItemInOffHand() : player.getInventory().getItemInMainHand();
        String itemId = this.readItemId(heldItem);
        if (itemId == null) {
            return;
        }

        MatchState state = this.activeSpinStrikerMatch(player);
        if (state == null) {
            player.sendActionBar(ChatColor.RED + "Disk hanya dapat digunakan oleh SpinStriker saat TDM.");
            return;
        }

        switch (itemId) {
            case "disk_thrower" -> this.throwDisk(player, state, NORMAL_DAMAGE, false, true, selectedHand);
            case "dual_beheaded" -> this.useDualBeheaded(player, state);
            case "vacuum_disk" -> this.useVacuumDisk(player, state);
            default -> player.sendActionBar(ChatColor.RED + "Item SpinStriker tidak dikenal.");
        }
    }

    void deployOffhandDisk(Player player) {
        if (player == null || !player.isOnline() || player.isDead()
            || this.activeSpinStrikerMatch(player) == null) {
            return;
        }

        UUID playerId = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long expiresAt = this.deployedOffhandExpiresAt.get(playerId);
        if (expiresAt != null && expiresAt > now) {
            long remainingSeconds = Math.max(1L, (expiresAt - now + 999L) / 1000L);
            player.sendActionBar(ChatColor.YELLOW + "THROWING DISK aktif: " + remainingSeconds + "s");
            return;
        }
        if (expiresAt != null) {
            this.removeDeployedDiskFromInventory(player, expiresAt);
            this.deployedOffhandExpiresAt.remove(playerId, expiresAt);
        }

        ItemStack offhand = player.getInventory().getItemInOffHand();
        if (offhand != null && !offhand.getType().isAir()) {
            player.sendActionBar(ChatColor.RED + "Kosongkan off-hand terlebih dahulu untuk memasang Throwing Disk.");
            return;
        }

        ItemStack[] storage = player.getInventory().getStorageContents();
        int sourceSlot = -1;
        ItemStack source = null;
        for (int slot = 0; slot < storage.length; slot++) {
            ItemStack candidate = storage[slot];
            if ("disk_thrower".equals(this.readItemId(candidate))
                && this.readDeployedUntil(candidate) == null) {
                sourceSlot = slot;
                source = candidate;
                break;
            }
        }
        if (source == null) {
            player.sendActionBar(ChatColor.RED + "Disk Thrower tidak ditemukan di inventory.");
            return;
        }

        long deploymentExpiry = now + OFFHAND_DEPLOY_DURATION_MILLIS;
        ItemStack deployedDisk = source.clone();
        ItemMeta deployedMeta = deployedDisk.getItemMeta();
        if (deployedMeta == null) {
            player.sendActionBar(ChatColor.RED + "Throwing Disk gagal disiapkan.");
            return;
        }
        deployedMeta.getPersistentDataContainer().set(
            this.deployedUntilKey,
            PersistentDataType.LONG,
            deploymentExpiry
        );
        deployedDisk.setItemMeta(deployedMeta);

        player.getInventory().setItem(sourceSlot, null);
        player.getInventory().setItemInOffHand(deployedDisk);
        this.deployedOffhandExpiresAt.put(playerId, deploymentExpiry);
        this.sendCooldown(player, SpinStrikerInputChannel.COOLDOWN_OFFHAND_DEPLOY, OFFHAND_DEPLOY_DURATION_MILLIS);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.8F, 1.6F);
        player.sendActionBar(ChatColor.GREEN + "THROWING DISK siap di off-hand — tersedia selama 8 detik!");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onSpinStrikerDrop(PlayerDropItemEvent event) {
        if (this.readItemId(event.getItemDrop().getItemStack()) != null) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(ChatColor.YELLOW + "Peralatan SpinStriker tidak dapat dijatuhkan.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVacuumJumpVelocity(PlayerVelocityEvent event) {
        Long until = this.jumpLockUntil.get(event.getPlayer().getUniqueId());
        if (until != null) {
            if (until <= System.currentTimeMillis()) {
                this.jumpLockUntil.remove(event.getPlayer().getUniqueId(), until);
            } else if (event.getVelocity().getY() > 0.0) {
                Vector velocity = event.getVelocity().clone();
                velocity.setY(0.0);
                event.setVelocity(velocity);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVacuumJumpMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getPlayer().isInsideVehicle()) {
            return;
        }
        Long until = this.jumpLockUntil.get(event.getPlayer().getUniqueId());
        if (until != null) {
            if (until <= System.currentTimeMillis()) {
                this.jumpLockUntil.remove(event.getPlayer().getUniqueId(), until);
            } else if (event.getPlayer().isOnGround()
                && event.getTo().getY() > event.getFrom().getY() + 0.05) {
                Location from = event.getFrom();
                Location to = event.getTo();
                event.setTo(new Location(from.getWorld(), to.getX(), from.getY(), to.getZ(), to.getYaw(), to.getPitch()));
            }
        }
    }

    @EventHandler
    public void onSpinStrikerDeath(PlayerDeathEvent event) {
        this.removeOwnedObjects(event.getEntity().getUniqueId());
        this.throwReadyAt.remove(event.getEntity().getUniqueId());
        this.dualReadyAt.remove(event.getEntity().getUniqueId());
        this.vacuumReadyAt.remove(event.getEntity().getUniqueId());
        this.clearDeployedOffhandDisk(event.getEntity());
        this.momentum.remove(event.getEntity().getUniqueId());
        this.jumpLockUntil.remove(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onSpinStrikerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        this.removeOwnedObjects(playerId);
        this.throwReadyAt.remove(playerId);
        this.dualReadyAt.remove(playerId);
        this.vacuumReadyAt.remove(playerId);
        this.clearDeployedOffhandDisk(event.getPlayer());
        this.momentum.remove(playerId);
        this.jumpLockUntil.remove(playerId);
    }

    private String readItemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        return meta == null
            ? null
            : meta.getPersistentDataContainer().get(this.itemKey, PersistentDataType.STRING);
    }

    private Long readDeployedUntil(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        return meta == null
            ? null
            : meta.getPersistentDataContainer().get(this.deployedUntilKey, PersistentDataType.LONG);
    }

    private void removeDeployedDiskFromInventory(Player player, long deploymentExpiry) {
        PlayerInventory inventory = player.getInventory();
        ItemStack offhand = inventory.getItemInOffHand();
        Long offhandExpiry = this.readDeployedUntil(offhand);
        if (offhandExpiry != null && offhandExpiry == deploymentExpiry) {
            inventory.setItemInOffHand(null);
        }

        ItemStack[] contents = inventory.getStorageContents();
        boolean changed = false;
        for (int slot = 0; slot < contents.length; slot++) {
            Long itemExpiry = this.readDeployedUntil(contents[slot]);
            if (itemExpiry != null && itemExpiry == deploymentExpiry) {
                contents[slot] = null;
                changed = true;
            }
        }
        if (changed) {
            inventory.setStorageContents(contents);
        }
    }

    private void expireDeployedOffhandDisks(long now) {
        Iterator<Map.Entry<UUID, Long>> iterator = this.deployedOffhandExpiresAt.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            if (entry.getValue() > now) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                this.removeDeployedDiskFromInventory(player, entry.getValue());
                player.sendActionBar(ChatColor.GRAY + "THROWING DISK menghilang.");
            }
            iterator.remove();
        }
    }

    private void clearDeployedOffhandDisk(Player player) {
        Long expiresAt = this.deployedOffhandExpiresAt.remove(player.getUniqueId());
        if (expiresAt != null) {
            this.removeDeployedDiskFromInventory(player, expiresAt);
        }
    }

    private void sendCooldown(Player player, int abilityId, long durationMillis) {
        int durationTicks = (int) Math.max(1L, Math.min(1200L, (durationMillis + 49L) / 50L));
        byte[] payload = java.nio.ByteBuffer.allocate(1 + Integer.BYTES)
            .put((byte) abilityId)
            .putInt(durationTicks)
            .array();
        player.sendPluginMessage(this.plugin, SpinStrikerInputChannel.COOLDOWN_CHANNEL, payload);
    }

    private MatchState activeSpinStrikerMatch(Player player) {
        for (MatchState state : this.plugin.matches.values()) {
            if (state.running
                && "tdm".equals(state.mode)
                && state.teams.containsKey(player.getUniqueId())
                && "spinstriker".equalsIgnoreCase(state.selectedClasses.getOrDefault(player.getUniqueId(), "knight"))) {
                return state;
            }
        }
        return null;
    }

    private boolean isEnemy(Player owner, Player target, MatchState state) {
        if (owner.equals(target) || target.isDead() || target.getGameMode() != org.bukkit.GameMode.SURVIVAL) {
            return false;
        }
        String ownerTeam = state.teams.get(owner.getUniqueId());
        String targetTeam = state.teams.get(target.getUniqueId());
        return ownerTeam != null && targetTeam != null && !ownerTeam.equalsIgnoreCase(targetTeam);
    }

    private void throwDisk(Player player, MatchState state, double damage, boolean vacuum, boolean momentumEligible, EquipmentSlot sourceHand) {
        long now = System.currentTimeMillis();
        long readyAt = this.throwReadyAt.getOrDefault(player.getUniqueId(), 0L);
        if (readyAt > now) {
            player.sendActionBar(ChatColor.YELLOW + "DISK THROWER: " + ((readyAt - now + 99L) / 100L) / 10.0 + "s");
            return;
        }

        double speedMultiplier = 1.0;
        if (momentumEligible) {
            Momentum current = this.momentum.remove(player.getUniqueId());
            if (current != null && current.expiresAtMillis() > now) {
                speedMultiplier += current.stacks() * MOMENTUM_SPEED_PER_STACK;
                player.sendActionBar(ChatColor.GREEN + "MOMENTUM: +" + (current.stacks() * 15) + "% kecepatan disk");
            }
        }

        ItemStack heldDisk = null;
        int returnSlot = -1;
        if (momentumEligible && !vacuum) {
            ItemStack held = sourceHand == EquipmentSlot.OFF_HAND ? player.getInventory().getItemInOffHand() : player.getInventory().getItemInMainHand();
            if (!"disk_thrower".equals(this.readItemId(held))) { player.sendActionBar(ChatColor.RED + "Throwing Disk tidak ditemukan di tangan yang dipilih."); return; }
            heldDisk = held.clone();
            if (sourceHand == EquipmentSlot.OFF_HAND) { returnSlot = -2; player.getInventory().setItemInOffHand(null); }
            else { returnSlot = player.getInventory().getHeldItemSlot(); player.getInventory().setItem(returnSlot, null); }
        }

        this.throwReadyAt.put(player.getUniqueId(), now + THROW_DELAY_MILLIS);
        this.sendCooldown(player, SpinStrikerInputChannel.COOLDOWN_DISK_THROW, THROW_DELAY_MILLIS);
        Vector direction = player.getEyeLocation().getDirection().normalize();
        Vector velocity = direction.multiply(0.78 * speedMultiplier);
        this.spawnProjectile(
            player,
            state,
            player.getEyeLocation().add(direction.clone().multiply(0.45)),
            velocity,
            damage,
            vacuum,
            momentumEligible,
            heldDisk,
            returnSlot
        );
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.85F, 1.35F);
    }

    private void useDualBeheaded(Player player, MatchState state) {
        long now = System.currentTimeMillis();
        long readyAt = this.dualReadyAt.getOrDefault(player.getUniqueId(), 0L);
        if (readyAt > now) {
            player.sendActionBar(ChatColor.YELLOW + "DUAL BEHEADED: " + ((readyAt - now + 999L) / 1000L) + "s");
            return;
        }

        this.dualReadyAt.put(player.getUniqueId(), now + DUAL_COOLDOWN_MILLIS);
        this.sendCooldown(player, SpinStrikerInputChannel.COOLDOWN_DUAL_BEHEADED, DUAL_COOLDOWN_MILLIS);
        Vector forward = player.getEyeLocation().getDirection().normalize();
        Vector side = new Vector(-forward.getZ(), 0.0, forward.getX());
        if (side.lengthSquared() < 1.0E-4) {
            side = new Vector(1.0, 0.0, 0.0);
        } else {
            side.normalize();
        }

        Location origin = player.getEyeLocation().add(forward.clone().multiply(0.45));
        Vector left = forward.clone().add(side.clone().multiply(-0.13)).normalize().multiply(0.78);
        Vector right = forward.clone().add(side.clone().multiply(0.13)).normalize().multiply(0.78);
        this.spawnProjectile(player, state, origin.clone(), left, DUAL_DAMAGE, false, false);
        this.spawnProjectile(player, state, origin.clone(), right, DUAL_DAMAGE, false, false);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 0.9F, 1.2F);
        player.sendActionBar(ChatColor.AQUA + "DUAL BEHEADED — dua disk dilepaskan!");
    }

    private void useVacuumDisk(Player player, MatchState state) {
        long now = System.currentTimeMillis();
        long readyAt = this.vacuumReadyAt.getOrDefault(player.getUniqueId(), 0L);
        if (readyAt > now) {
            player.sendActionBar(ChatColor.YELLOW + "VACUUM DISK: " + ((readyAt - now + 999L) / 1000L) + "s");
            return;
        }
        if (this.fields.stream().anyMatch(field -> field.ownerId().equals(player.getUniqueId()))) {
            player.sendActionBar(ChatColor.YELLOW + "Masih ada Vacuum Disk aktif.");
            return;
        }

        this.vacuumReadyAt.put(player.getUniqueId(), now + VACUUM_COOLDOWN_MILLIS);
        this.sendCooldown(player, SpinStrikerInputChannel.COOLDOWN_VACUUM_DISK, VACUUM_COOLDOWN_MILLIS);
        Vector direction = player.getEyeLocation().getDirection().normalize();
        this.spawnProjectile(
            player,
            state,
            player.getEyeLocation().add(direction.clone().multiply(0.45)),
            direction.multiply(0.68),
            0.0,
            true,
            false
        );
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.8F, 0.9F);
    }

    private void spawnProjectile(
        Player owner,
        MatchState state,
        Location origin,
        Vector velocity,
        double damage,
        boolean vacuum,
        boolean momentumEligible
    ) {
        this.spawnProjectile(owner, state, origin, velocity, damage, vacuum, momentumEligible, null, -1);
    }

    private void spawnProjectile(
        Player owner,
        MatchState state,
        Location origin,
        Vector velocity,
        double damage,
        boolean vacuum,
        boolean momentumEligible,
        ItemStack returnItem,
        int returnSlot
    ) {
        ItemDisplay display = origin.getWorld().spawn(origin, ItemDisplay.class, entity -> {
            entity.setItemStack(createThrowingDiskVisual());
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            entity.setBillboard(Display.Billboard.FIXED);
            entity.setInvulnerable(true);
            entity.setGlowing(false);
        });
        this.orient(display, velocity);
        this.projectiles.add(
            new DiskProjectile(
                owner.getUniqueId(),
                state.arenaName,
                display,
                velocity.clone(),
                damage,
                vacuum,
                momentumEligible,
                new HashSet<>(),
                0,
                0.0,
                returnItem,
                returnSlot
            )
        );
    }

    private void orient(ItemDisplay display, Vector direction) {
        if (display == null || !display.isValid() || direction.lengthSquared() < 1.0E-6) {
            return;
        }
        Location location = display.getLocation();
        location.setDirection(direction);
        display.teleport(location);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        this.expireDeployedOffhandDisks(now);
        Iterator<DiskProjectile> projectileIterator = this.projectiles.iterator();
        while (projectileIterator.hasNext()) {
            DiskProjectile projectile = projectileIterator.next();
            Player owner = Bukkit.getPlayer(projectile.ownerId());
            MatchState state = owner == null ? null : this.activeSpinStrikerMatch(owner);
            if (owner == null
                || state == null
                || !state.arenaName.equalsIgnoreCase(projectile.arenaName())
                || !projectile.display().isValid()) {
                if (owner != null) {
                    this.restoreReturnedDisk(projectile, owner);
                }
                projectile.display().remove();
                projectileIterator.remove();
                continue;
            }
            if (projectile.returning()) {
                if (this.tickReturningProjectile(projectile, owner, state)) {
                    projectileIterator.remove();
                }
                continue;
            }
            if (projectile.travelled() >= MAX_TRAVEL) {
                projectile.beginReturn();
                continue;
            }
            if (projectile.vacuum() && now - projectile.createdAtMillis() > 12000L) {
                this.landVacuum(projectile, projectile.display().getLocation(), now);
                projectileIterator.remove();
                continue;
            }

            Location current = projectile.display().getLocation();
            Vector velocity = projectile.velocity().clone();
            double remaining = MAX_TRAVEL - projectile.travelled();
            double stepLength = Math.min(velocity.length(), remaining);
            Vector direction = velocity.clone().normalize();
            World world = current.getWorld();
            RayTraceResult blockHit = world.rayTraceBlocks(
                current,
                direction,
                stepLength,
                FluidCollisionMode.NEVER,
                true
            );
            RayTraceResult entityHit = world.rayTraceEntities(
                current,
                direction,
                stepLength,
                0.38,
                entity -> entity instanceof Player target
                    && this.isEnemy(owner, target, state)
                    && !projectile.hitTargets().contains(target.getUniqueId())
            );

            double blockDistance = blockHit == null
                ? Double.POSITIVE_INFINITY
                : current.toVector().distance(blockHit.getHitPosition());
            double entityDistance = entityHit == null
                ? Double.POSITIVE_INFINITY
                : current.toVector().distance(entityHit.getHitPosition());

            if (entityHit != null && entityDistance <= blockDistance) {
                Player target = (Player) entityHit.getHitEntity();
                Location hitLocation = entityHit.getHitPosition().toLocation(world);
                projectile.hitTargets().add(target.getUniqueId());
                if (projectile.vacuum()) {
                    this.landVacuum(projectile, hitLocation, now);
                    projectileIterator.remove();
                    continue;
                }

                target.damage(projectile.damage(), owner);
                if (projectile.momentumEligible()) {
                    this.addMomentum(owner);
                }
                target.getWorld().spawnParticle(Particle.CRIT, hitLocation, 8, 0.12, 0.12, 0.12, 0.02);
                target.getWorld().playSound(hitLocation, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.65F, 1.45F);

                Location next = hitLocation.clone().add(direction.clone().multiply(0.12));
                projectile.display().teleport(next);
                this.orient(projectile.display(), direction);
                projectile.addTravelled(Math.max(0.12, entityDistance + 0.12));
                projectile.addPathPoint(next);
                continue;
            }

            if (blockHit != null) {
                Location hitLocation = blockHit.getHitPosition().toLocation(world);
                projectile.addTravelled(blockDistance);
                if (projectile.vacuum()) {
                    this.landVacuum(projectile, hitLocation, now);
                    projectileIterator.remove();
                    continue;
                }
                projectile.addPathPoint(hitLocation);
                if (projectile.ricochets() >= MAX_RICOCHETS || blockHit.getHitBlockFace() == null) {
                    projectile.display().teleport(hitLocation);
                    projectile.beginReturn();
                    continue;
                }

                Vector normal = blockHit.getHitBlockFace().getDirection();
                Vector reflected = this.reflect(velocity, normal);
                Location next = hitLocation.clone().add(normal.clone().multiply(0.06));
                projectile.display().teleport(next);
                this.orient(projectile.display(), reflected);
                projectile.setMotion(reflected);
                projectile.incrementRicochets();
                projectile.addPathPoint(next);
                continue;
            }

            Location next = current.clone().add(direction.clone().multiply(stepLength));
            projectile.display().teleport(next);
            this.orient(projectile.display(), velocity);
            projectile.addTravelled(stepLength);
            projectile.addPathPoint(next);
        }

        this.tickVacuumFields(now);
        this.jumpLockUntil.entrySet().removeIf(entry -> entry.getValue() <= now);
        this.momentum.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis() <= now);
    }

    private boolean tickReturningProjectile(DiskProjectile projectile, Player owner, MatchState state) {
        Location current = projectile.display().getLocation();
        if (projectile.returnPathIndex() < 0) {
            this.restoreReturnedDisk(projectile, owner);
            projectile.display().remove();
            owner.getWorld().playSound(owner.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.7F, 1.25F);
            return true;
        }

        Location waypoint = projectile.path().get(projectile.returnPathIndex());
        Vector offset = waypoint.toVector().subtract(current.toVector());
        double distance = offset.length();
        if (distance < 0.08) {
            projectile.advanceReturnPath();
            return projectile.returnPathIndex() < 0
                && this.finishReturningProjectile(projectile, owner);
        }

        Vector direction = offset.normalize();
        double stepLength = Math.min(projectile.velocity().length(), distance);
        RayTraceResult entityHit = current.getWorld().rayTraceEntities(
            current,
            direction,
            stepLength,
            0.38,
            entity -> entity instanceof Player target
                && this.isEnemy(owner, target, state)
                && !projectile.hitTargets().contains(target.getUniqueId())
        );
        if (entityHit != null) {
            Player target = (Player) entityHit.getHitEntity();
            projectile.hitTargets().add(target.getUniqueId());
            target.damage(projectile.damage(), owner);
            if (projectile.momentumEligible()) {
                this.addMomentum(owner);
            }
            Location hitLocation = entityHit.getHitPosition().toLocation(current.getWorld());
            target.getWorld().spawnParticle(Particle.CRIT, hitLocation, 8, 0.12, 0.12, 0.12, 0.02);
            target.getWorld().playSound(hitLocation, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.65F, 1.45F);
        }

        Location next = current.clone().add(direction.multiply(stepLength));
        projectile.display().teleport(next);
        this.orient(projectile.display(), waypoint.toVector().subtract(current.toVector()));
        if (next.distanceSquared(waypoint) <= 0.0064) {
            projectile.advanceReturnPath();
        }

        if (projectile.returnPathIndex() < 0) {
            return this.finishReturningProjectile(projectile, owner);
        }
        return false;
    }

    private boolean finishReturningProjectile(DiskProjectile projectile, Player owner) {
        this.restoreReturnedDisk(projectile, owner);
        projectile.display().remove();
        owner.getWorld().playSound(owner.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.7F, 1.25F);
        return true;
    }

    private void restoreReturnedDisk(DiskProjectile projectile, Player owner) {
        ItemStack disk = projectile.takeReturnItem();
        if (disk == null) {
            return;
        }

        Long deploymentExpiry = this.readDeployedUntil(disk);
        if (deploymentExpiry != null) {
            Long activeExpiry = this.deployedOffhandExpiresAt.get(owner.getUniqueId());
            if (deploymentExpiry <= System.currentTimeMillis()
                || activeExpiry == null
                || !activeExpiry.equals(deploymentExpiry)) {
                return;
            }
        }

        int slot = projectile.returnSlot();
        if (slot == -2) {
            ItemStack offhand = owner.getInventory().getItemInOffHand();
            if (offhand == null || offhand.getType().isAir()) {
                owner.getInventory().setItemInOffHand(disk);
                return;
            }
        }
        if (slot >= 0 && slot < owner.getInventory().getSize()) {
            ItemStack existing = owner.getInventory().getItem(slot);
            if (existing == null || existing.getType().isAir()) {
                owner.getInventory().setItem(slot, disk);
                return;
            }
        }
        Map<Integer, ItemStack> leftovers = owner.getInventory().addItem(disk);
        for (ItemStack leftover : leftovers.values()) {
            owner.getWorld().dropItemNaturally(owner.getLocation(), leftover);
        }
    }

    private Vector reflect(Vector velocity, Vector normal) {
        Vector unitNormal = normal.clone().normalize();
        return velocity.clone().subtract(unitNormal.multiply(2.0 * velocity.dot(unitNormal)));
    }

    private void addMomentum(Player player) {
        long now = System.currentTimeMillis();
        Momentum previous = this.momentum.get(player.getUniqueId());
        int stacks = previous == null || previous.expiresAtMillis() <= now
            ? 1
            : Math.min(MOMENTUM_MAX_STACKS, previous.stacks() + 1);
        this.momentum.put(player.getUniqueId(), new Momentum(stacks, now + MOMENTUM_WINDOW_MILLIS));
        player.sendActionBar(ChatColor.GREEN + "MOMENTUM " + stacks + "/2 — hit berikutnya mempercepat disk");
    }

    private void landVacuum(DiskProjectile projectile, Location hitLocation, long now) {
        Location floorStart = hitLocation.clone().add(0.0, 0.6, 0.0);
        RayTraceResult floor = hitLocation.getWorld().rayTraceBlocks(
            floorStart,
            new Vector(0.0, -1.0, 0.0),
            3.0,
            FluidCollisionMode.NEVER,
            true
        );
        if (floor == null) {
            projectile.display().remove();
            return;
        }

        Location center = floor.getHitPosition().toLocation(hitLocation.getWorld()).add(0.0, 0.12, 0.0);
        ItemDisplay marker = center.getWorld().spawn(center, ItemDisplay.class, entity -> {
            entity.setItemStack(createThrowingDiskVisual());
            entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            entity.setBillboard(Display.Billboard.FIXED);
            entity.setGlowing(true);
            entity.setInvulnerable(true);
        });
        projectile.display().remove();
        this.fields.add(
            new VacuumField(
                projectile.ownerId(),
                projectile.arenaName(),
                center,
                marker,
                now + VACUUM_TELEGRAPH_MILLIS,
                now + VACUUM_TELEGRAPH_MILLIS + VACUUM_DURATION_MILLIS,
                false,
                0L
            )
        );
        center.getWorld().playSound(center, Sound.BLOCK_BEACON_POWER_SELECT, 0.7F, 0.75F);
    }

    private void tickVacuumFields(long now) {
        Iterator<VacuumField> iterator = this.fields.iterator();
        while (iterator.hasNext()) {
            VacuumField field = iterator.next();
            Player owner = Bukkit.getPlayer(field.ownerId());
            MatchState state = owner == null ? null : this.activeSpinStrikerMatch(owner);
            if (owner == null
                || state == null
                || !state.arenaName.equalsIgnoreCase(field.arenaName())
                || !field.marker().isValid()
                || now >= field.expiresAtMillis()) {
                field.marker().remove();
                iterator.remove();
                continue;
            }

            if (now - field.lastVisualAtMillis() >= 200L) {
                this.drawVacuumRing(field.center(), field.pulsed() ? Particle.END_ROD : Particle.SOUL_FIRE_FLAME);
                field.setLastVisualAtMillis(now);
            }

            if (!field.pulsed() && now >= field.pulseAtMillis()) {
                field.setPulsed(true);
                field.center().getWorld().playSound(field.center(), Sound.ENTITY_EVOKER_CAST_SPELL, 0.7F, 1.4F);
                field.center().getWorld().spawnParticle(Particle.SONIC_BOOM, field.center(), 1, 0.0, 0.0, 0.0, 0.0);
            }

            if (field.pulsed()) {
                for (Player target : field.center().getWorld().getPlayers()) {
                    if (!this.isEnemy(owner, target, state)
                        || target.getLocation().distanceSquared(field.center()) > VACUUM_RADIUS * VACUUM_RADIUS
                        || !this.hasFieldLineOfSight(field.center(), target)) {
                        continue;
                    }

                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 25, 0, false, true, true), true);
                    if (field.firstPulseTargets().add(target.getUniqueId())) {
                        Vector pull = field.center().toVector().subtract(target.getLocation().toVector());
                        pull.setY(0.0);
                        if (pull.lengthSquared() > 1.0E-4) {
                            target.setVelocity(target.getVelocity().add(pull.normalize().multiply(0.5)));
                        }
                        this.jumpLockUntil.put(target.getUniqueId(), now + VACUUM_JUMP_LOCK_MILLIS);
                        target.sendActionBar(ChatColor.AQUA + "VACUUM DISK — tertarik ke pusat!");
                    }
                }
            }
        }
    }

    private boolean hasFieldLineOfSight(Location center, Player target) {
        Location start = center.clone().add(0.0, 0.25, 0.0);
        Location end = target.getLocation().add(0.0, 0.9, 0.0);
        Vector direction = end.toVector().subtract(start.toVector());
        double distance = direction.length();
        if (distance < 0.1) {
            return true;
        }
        RayTraceResult hit = center.getWorld().rayTraceBlocks(
            start,
            direction.normalize(),
            distance,
            FluidCollisionMode.NEVER,
            true
        );
        return hit == null;
    }

    private void drawVacuumRing(Location center, Particle particle) {
        World world = center.getWorld();
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2.0 * i / 24.0;
            double x = Math.cos(angle) * VACUUM_RADIUS;
            double z = Math.sin(angle) * VACUUM_RADIUS;
            world.spawnParticle(particle, center.clone().add(x, 0.12, z), 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private void removeOwnedObjects(UUID ownerId) {
        Player owner = Bukkit.getPlayer(ownerId);
        this.projectiles.removeIf(projectile -> {
            if (projectile.ownerId().equals(ownerId)) {
                if (owner != null) {
                    this.restoreReturnedDisk(projectile, owner);
                }
                projectile.display().remove();
                return true;
            }
            return false;
        });
        this.fields.removeIf(field -> {
            if (field.ownerId().equals(ownerId)) {
                field.marker().remove();
                return true;
            }
            return false;
        });
    }

    void cleanup() {
        if (this.tickTask != null) {
            this.tickTask.cancel();
        }
        for (DiskProjectile projectile : this.projectiles) {
            Player owner = Bukkit.getPlayer(projectile.ownerId());
            if (owner != null) {
                this.restoreReturnedDisk(projectile, owner);
            }
            projectile.display().remove();
        }
        for (VacuumField field : this.fields) {
            field.marker().remove();
        }
        this.projectiles.clear();
        this.fields.clear();
        this.throwReadyAt.clear();
        this.dualReadyAt.clear();
        this.vacuumReadyAt.clear();
        for (Map.Entry<UUID, Long> entry : this.deployedOffhandExpiresAt.entrySet()) {
            Player owner = Bukkit.getPlayer(entry.getKey());
            if (owner != null) {
                this.removeDeployedDiskFromInventory(owner, entry.getValue());
            }
        }
        this.deployedOffhandExpiresAt.clear();
        this.momentum.clear();
        this.jumpLockUntil.clear();
    }

    private record Momentum(int stacks, long expiresAtMillis) {
    }

    private static final class DiskProjectile {
        private final UUID ownerId;
        private final String arenaName;
        private final ItemDisplay display;
        private Vector velocity;
        private final double damage;
        private final boolean vacuum;
        private final boolean momentumEligible;
        private final Set<UUID> hitTargets;
        private int ricochets;
        private double travelled;
        private final long createdAtMillis;
        private ItemStack returnItem;
        private final int returnSlot;
        private final List<Location> path = new ArrayList<>();
        private boolean returning;
        private int returnPathIndex = -1;

        private DiskProjectile(
            UUID ownerId,
            String arenaName,
            ItemDisplay display,
            Vector velocity,
            double damage,
            boolean vacuum,
            boolean momentumEligible,
            Set<UUID> hitTargets,
            int ricochets,
            double travelled,
            ItemStack returnItem,
            int returnSlot
        ) {
            this.ownerId = ownerId;
            this.arenaName = arenaName;
            this.display = display;
            this.velocity = velocity;
            this.damage = damage;
            this.vacuum = vacuum;
            this.momentumEligible = momentumEligible;
            this.hitTargets = hitTargets;
            this.ricochets = ricochets;
            this.travelled = travelled;
            this.createdAtMillis = System.currentTimeMillis();
            this.returnItem = returnItem == null ? null : returnItem.clone();
            this.returnSlot = returnSlot;
            this.path.add(display.getLocation().clone());
        }

        UUID ownerId() { return this.ownerId; }
        String arenaName() { return this.arenaName; }
        ItemDisplay display() { return this.display; }
        Vector velocity() { return this.velocity; }
        double damage() { return this.damage; }
        boolean vacuum() { return this.vacuum; }
        boolean momentumEligible() { return this.momentumEligible; }
        Set<UUID> hitTargets() { return this.hitTargets; }
        int ricochets() { return this.ricochets; }
        double travelled() { return this.travelled; }
        long createdAtMillis() { return this.createdAtMillis; }
        void addTravelled(double distance) { this.travelled += Math.max(0.0, distance); }
        boolean returning() { return this.returning; }
        List<Location> path() { return this.path; }
        int returnPathIndex() { return this.returnPathIndex; }
        int returnSlot() { return this.returnSlot; }
        void addPathPoint(Location location) { this.path.add(location.clone()); }
        void beginReturn() {
            if (!this.returning) {
                this.returning = true;
                this.returnPathIndex = this.path.size() - 2;
            }
        }
        void advanceReturnPath() { this.returnPathIndex--; }
        ItemStack takeReturnItem() {
            ItemStack item = this.returnItem;
            this.returnItem = null;
            return item;
        }

        void setMotion(Vector newVelocity) { this.velocity = newVelocity.clone(); }
        void incrementRicochets() { this.ricochets++; }
    }

    private static final class VacuumField {
        private final UUID ownerId;
        private final String arenaName;
        private final Location center;
        private final ItemDisplay marker;
        private final long pulseAtMillis;
        private final long expiresAtMillis;
        private boolean pulsed;
        private long lastVisualAtMillis;
        private final Set<UUID> firstPulseTargets = new HashSet<>();

        private VacuumField(
            UUID ownerId,
            String arenaName,
            Location center,
            ItemDisplay marker,
            long pulseAtMillis,
            long expiresAtMillis,
            boolean pulsed,
            long lastVisualAtMillis
        ) {
            this.ownerId = ownerId;
            this.arenaName = arenaName;
            this.center = center;
            this.marker = marker;
            this.pulseAtMillis = pulseAtMillis;
            this.expiresAtMillis = expiresAtMillis;
            this.pulsed = pulsed;
            this.lastVisualAtMillis = lastVisualAtMillis;
        }

        UUID ownerId() { return this.ownerId; }
        String arenaName() { return this.arenaName; }
        Location center() { return this.center; }
        ItemDisplay marker() { return this.marker; }
        long pulseAtMillis() { return this.pulseAtMillis; }
        long expiresAtMillis() { return this.expiresAtMillis; }
        boolean pulsed() { return this.pulsed; }
        void setPulsed(boolean value) { this.pulsed = value; }
        long lastVisualAtMillis() { return this.lastVisualAtMillis; }
        void setLastVisualAtMillis(long value) { this.lastVisualAtMillis = value; }
        Set<UUID> firstPulseTargets() { return this.firstPulseTargets; }
    }
}
