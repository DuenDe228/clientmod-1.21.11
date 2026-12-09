package dev.clientmod.friendinv;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.List;

public final class Payloads {
    private Payloads() {
    }

    public static final int OK = 0;
    public static final int OFFLINE = 1;
    public static final int DENIED = 2;

    public record ShareListC2S(List<String> names) implements CustomPayload {
        public static final CustomPayload.Id<ShareListC2S> ID =
                new CustomPayload.Id<>(Identifier.of("friendinv", "share"));
        public static final PacketCodec<RegistryByteBuf, ShareListC2S> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING.collect(PacketCodecs.toList()), ShareListC2S::names,
                ShareListC2S::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record RequestC2S(String target) implements CustomPayload {
        public static final CustomPayload.Id<RequestC2S> ID =
                new CustomPayload.Id<>(Identifier.of("friendinv", "request"));
        public static final PacketCodec<RegistryByteBuf, RequestC2S> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, RequestC2S::target,
                RequestC2S::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record InventoryS2C(String owner, int status, float health, List<ItemStack> stacks) implements CustomPayload {
        public static final CustomPayload.Id<InventoryS2C> ID =
                new CustomPayload.Id<>(Identifier.of("friendinv", "inventory"));
        public static final PacketCodec<RegistryByteBuf, InventoryS2C> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, InventoryS2C::owner,
                PacketCodecs.VAR_INT, InventoryS2C::status,
                PacketCodecs.FLOAT, InventoryS2C::health,
                ItemStack.OPTIONAL_LIST_PACKET_CODEC, InventoryS2C::stacks,
                InventoryS2C::new);

        @Override
        public CustomPayload.Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ShareListC2S.ID, ShareListC2S.CODEC);
        PayloadTypeRegistry.playC2S().register(RequestC2S.ID, RequestC2S.CODEC);
        PayloadTypeRegistry.playS2C().register(InventoryS2C.ID, InventoryS2C.CODEC);
    }
}
