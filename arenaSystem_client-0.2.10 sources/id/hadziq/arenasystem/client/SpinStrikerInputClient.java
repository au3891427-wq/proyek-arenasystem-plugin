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

    static boolean sendUseHeldSkill() {
        if (!ClientPlayNetworking.canSend(TYPE)) {
            return false;
        }

        try {
            ClientPlayNetworking.send(new SpinStrikerInputPayload());
            return true;
        } catch (RuntimeException exception) {
            System.err.println("[ArenaSystem] Could not send SpinStriker input: " + exception.getMessage());
            return false;
        }
    }

    private record SpinStrikerInputPayload() implements CustomPacketPayload {
        private static final StreamCodec<RegistryFriendlyByteBuf, SpinStrikerInputPayload> CODEC =
            StreamCodec.of(
                (buffer, payload) -> buffer.writeByte(INPUT_USE_HELD_SKILL),
                buffer -> {
                    int action = buffer.readUnsignedByte();
                    if (action != INPUT_USE_HELD_SKILL) {
                        throw new IllegalArgumentException("Unsupported SpinStriker input action: " + action);
                    }
                    return new SpinStrikerInputPayload();
                }
            );

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
