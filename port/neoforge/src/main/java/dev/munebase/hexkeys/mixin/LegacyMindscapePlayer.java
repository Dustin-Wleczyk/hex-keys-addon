package dev.munebase.hexkeys.mixin;

import dev.munebase.hexkeys.Mindscape;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class LegacyMindscapePlayer {
    @Unique
    private CompoundTag hexkeys$originalPlayerData;

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void hexkeys$readOriginalVisit(ValueInput input, CallbackInfo callback) {
        hexkeys$originalPlayerData = input.read("hexkeys.data", CompoundTag.CODEC).orElse(null);
        if (hexkeys$originalPlayerData != null) {
            Mindscape.restoreOriginalVisit((ServerPlayer) (Object) this, input.getStringOr("Dimension", ""),
                hexkeys$originalPlayerData);
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void hexkeys$preserveOriginalVisit(ValueOutput output, CallbackInfo callback) {
        if (hexkeys$originalPlayerData != null) output.store("hexkeys.data", CompoundTag.CODEC, hexkeys$originalPlayerData);
    }
}
