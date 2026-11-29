package id.hadziq.arenasystem.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Receives the server-authoritative off-hand Throwing Disk cooldown duration.
 * The existing compact crosshair cooldown indicator is reused for consistency.
 */
final class SpinStrikerCooldownClient {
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
            (payload, context) -> AssassinOffhandCooldownHud.startCooldown(payload.durationTicks())
        );
    }

    private record CooldownPayload(int durationTicks) implements CustomPacketPayload {
        private static final StreamCodec<RegistryFriendlyByteBuf, CooldownPayload> CODEC =
            StreamCodec.of(
                (buffer, payload) -> buffer.writeInt(payload.durationTicks()),
                buffer -> new CooldownPayload(buffer.readInt())
            );

        private CooldownPayload {
            durationTicks = Math.max(1, Math.min(1200, durationTicks));
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
