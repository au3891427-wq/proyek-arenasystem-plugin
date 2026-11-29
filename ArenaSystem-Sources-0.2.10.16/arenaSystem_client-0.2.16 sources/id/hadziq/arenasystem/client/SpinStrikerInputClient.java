package id.hadziq.arenasystem.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Sends semantic SpinStriker input from the Fabric client to the Paper plugin.
 * The server remains authoritative for item validation, cooldowns and combat.
 */
final class SpinStrikerInputClient {
    private static final int INPUT_USE_HELD_SKILL = 1;
    private static final CustomPacketPayload.Type<SpinStrikerInputPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("arenasystem", "spinstriker_input"));
    private static boolean initialized;

    private SpinStrikerInputClient() {
    }

    static void initialize() {
        if (initialized) {
            return;
        }

        initialized = true;
        PayloadTypeRegistry.serverboundPlay().register(TYPE, SpinStrikerInputPayload.CODEC);
    }

    static boolean sendUseHeldSkill(boolean offhand) {
        if (!ClientPlayNetworking.canSend(TYPE)) {
            return false;
        }

        try {
            ClientPlayNetworking.send(new SpinStrikerInputPayload(offhand));
            return true;
        } catch (RuntimeException exception) {
            System.err.println("[ArenaSystem] Could not send SpinStriker input: " + exception.getMessage());
            return false;
        }
    }

    private record SpinStrikerInputPayload(boolean offhand) implements CustomPacketPayload {
        private static final StreamCodec<RegistryFriendlyByteBuf, SpinStrikerInputPayload> CODEC =
            StreamCodec.of(
                (buffer, payload) -> { buffer.writeByte(INPUT_USE_HELD_SKILL); buffer.writeByte(payload.offhand() ? 1 : 0); },
                buffer -> {
                    int action = buffer.readUnsignedByte(); int hand = buffer.readUnsignedByte();
                    if (action != INPUT_USE_HELD_SKILL || hand > 1) throw new IllegalArgumentException("Unsupported SpinStriker input payload.");
                    return new SpinStrikerInputPayload(hand == 1);
                }
            );

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
