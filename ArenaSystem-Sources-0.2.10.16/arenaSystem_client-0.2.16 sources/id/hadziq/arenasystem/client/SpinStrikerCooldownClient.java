package id.hadziq.arenasystem.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Receives server-authoritative SpinStriker ability cooldowns.
 *
 * <p>The five-byte format is ability id (unsigned byte) followed by duration
 * in ticks (int). Four-byte packets from the previous client/server pair are
 * still interpreted as the ordinary Throwing Disk cooldown.</p>
 */
final class SpinStrikerCooldownClient {
    private static final int COOLDOWN_OFFHAND_DEPLOY = 1;
    private static final int COOLDOWN_DISK_THROW = 2;
    private static final int COOLDOWN_DUAL_BEHEADED = 3;
    private static final int COOLDOWN_VACUUM_DISK = 4;

    private static final CustomPacketPayload.Type<CooldownPayload> TYPE =
        new CustomPacketPayload.Type<>(
            Identifier.fromNamespaceAndPath("arenasystem", "spinstriker_offhand_cooldown")
        );
    private static boolean initialized;

    private SpinStrikerCooldownClient() {
    }

    static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        PayloadTypeRegistry.clientboundPlay().register(TYPE, CooldownPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(
            TYPE,
            (payload, context) -> AssassinOffhandCooldownHud.startCooldown(
                cooldownKey(payload.abilityId()),
                payload.durationTicks()
            )
        );
    }

    private static String cooldownKey(int abilityId) {
        return switch (abilityId) {
            case COOLDOWN_OFFHAND_DEPLOY -> "spin_deploy";
            case COOLDOWN_DUAL_BEHEADED -> "spin_dual";
            case COOLDOWN_VACUUM_DISK -> "spin_vacuum";
            case COOLDOWN_DISK_THROW -> "spin_throw";
            default -> "spin_throw";
        };
    }

    private record CooldownPayload(int abilityId, int durationTicks) implements CustomPacketPayload {
        private static final StreamCodec<RegistryFriendlyByteBuf, CooldownPayload> CODEC =
            StreamCodec.of(
                (buffer, payload) -> {
                    buffer.writeByte(payload.abilityId());
                    buffer.writeInt(payload.durationTicks());
                },
                buffer -> {
                    int abilityId = buffer.readableBytes() == Integer.BYTES
                        ? COOLDOWN_DISK_THROW
                        : buffer.readUnsignedByte();
                    return new CooldownPayload(abilityId, buffer.readInt());
                }
            );

        private CooldownPayload {
            if (abilityId < COOLDOWN_OFFHAND_DEPLOY || abilityId > COOLDOWN_VACUUM_DISK) {
                abilityId = COOLDOWN_DISK_THROW;
            }
            durationTicks = Math.max(1, Math.min(1200, durationTicks));
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
