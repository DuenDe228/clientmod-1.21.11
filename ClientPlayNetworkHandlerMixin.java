package dev.clientmod.mixin;

import dev.clientmod.friendinv.EquipmentEvents;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onEquipmentUpdate", at = @At("HEAD"))
    private void clientmod$onEquipmentUpdate(EntityEquipmentUpdateS2CPacket packet, CallbackInfo ci) {
        EquipmentEvents.handle(packet);
    }
}
