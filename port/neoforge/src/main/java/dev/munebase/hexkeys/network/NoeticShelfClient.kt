package dev.munebase.hexkeys.network

import dev.munebase.dynamickeybinds.action.DynamicKeybindActionRegistry
import dev.munebase.hexkeys.HexKeys
import dev.munebase.hexkeys.blocks.BlockNoeticBookshelf
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor

@EventBusSubscriber(modid = HexKeys.ID, value = [Dist.CLIENT])
object NoeticShelfClient {
    @JvmStatic @SubscribeEvent
    fun setup(event: FMLClientSetupEvent) {
        if (NoeticShelfBindings.available()) event.enqueueWork { Consumer.register() }
    }

    private object Consumer {
        fun register() {
            DynamicKeybindActionRegistry.register(BlockNoeticBookshelf.NOETIC_KEYBIND_ACTION_ID) action@{ _, data ->
                val listener = Minecraft.getInstance().connection ?: return@action
                if (!listener.hasChannel(NoeticShelfKeybindNetworking.TYPE)) return@action
                val id = data.getStringOr("KeyID", "")
                val dim = Identifier.tryParse(data.getStringOr("Dimension", "")) ?: return@action
                val x = data.getInt("X").orElse(null) ?: return@action
                val y = data.getInt("Y").orElse(null) ?: return@action
                val z = data.getInt("Z").orElse(null) ?: return@action
                if (id.isNotBlank()) ClientPacketDistributor.sendToServer(
                    NoeticShelfKeybindNetworking(id, dim, BlockPos(x, y, z)))
            }
        }
    }
}
