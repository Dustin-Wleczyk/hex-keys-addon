package dev.munebase.hexkeys.mixin;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.common.items.storage.ItemFocus;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import dev.munebase.hexkeys.MindscapeIota;
import dev.munebase.hexkeys.casting.iotas.NoeticBookshelfIota;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
abstract class LegacyLibraryFocus {
    @Inject(method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V", at = @At("RETURN"))
    private void hexkeys$restoreFocusReference(Holder<Item> item, int count, DataComponentPatch components, CallbackInfo callback) {
        if (!(item.value() instanceof ItemFocus)) return;
        var stack = (ItemStack) (Object) this;
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null || stack.has(HexDataComponents.IOTA_HOLDER_IOTA.get())) return;
        var preserved = custom.copyTag();
        var envelope = preserved.getCompoundOrEmpty("data");
        var payload = envelope.getCompound("hexcasting:data").orElse(null);
        if (payload == null) return;

        Iota restored = switch (envelope.getStringOr("hexcasting:type", "")) {
            case "hexkeys:noetic_bookshelf" -> NoeticBookshelfIota.TYPE.codec().codec().parse(NbtOps.INSTANCE, payload).result().orElse(null);
            case "hexkeys:mindscape" -> MindscapeIota.TYPE.codec().codec().parse(NbtOps.INSTANCE, payload).result().orElse(null);
            default -> null;
        };
        if (restored == null) return;
        stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), restored);
        preserved.remove("data");
        preserved.getBoolean("sealed").ifPresent(sealed -> {
            if (sealed) stack.set(HexDataComponents.SEALED_IOTA_HOLDER.get(), Unit.INSTANCE);
            preserved.remove("sealed");
        });
        var variant = preserved.getInt("variant").orElse(-1);
        if (variant >= 0 && variant < ItemFocus.NUM_VARIANTS && !stack.has(HexDataComponents.ITEM_VARIANT.get())) {
            stack.set(HexDataComponents.ITEM_VARIANT.get(), variant);
            preserved.remove("variant");
        }
        if (preserved.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(preserved));
    }
}
