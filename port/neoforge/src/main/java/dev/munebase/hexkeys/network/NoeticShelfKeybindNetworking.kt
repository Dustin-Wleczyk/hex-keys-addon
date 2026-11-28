package dev.munebase.hexkeys.network

import at.petrak.hexcasting.api.HexAPI
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import dev.munebase.hexkeys.HexKeys
import dev.munebase.hexkeys.blocks.BlockEntityNoeticBookshelf
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

data class NoeticShelfKeybindNetworking(val keybindId: String, val dimension: Identifier, val pos: BlockPos) : CustomPacketPayload {
    override fun type() = TYPE

    fun use(player: ServerPlayer): Boolean {
        if (!player.isAlive || player.isSpectator || !NoeticShelfBindings.owns(player, this)) return false
        val target = player.level().server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)) ?: return false
        if (!target.isInWorldBounds(pos) || !target.worldBorder.isWithinBounds(pos)) return false
        val shelf = target.getBlockEntity(pos) as? BlockEntityNoeticBookshelf ?: return false
        if (!shelf.acceptsVerifiedBinding(player) || shelf.keybindId != keybindId) return false
        val program = shelf.storedIota ?: return false
        if (MishapOthersName.getTrueNameMishapFromDatum(target, program, player) != null) return false
        val api = HexAPI.instance()
        val vm = api.getStaffcastVM(player, InteractionHand.MAIN_HAND) ?: return false
        shelf.recordVerifiedBinding(player)
        vm.queueExecuteAndWrapIotas(program.list.toList(), player.level())
        api.setStaffcastImage(player, vm.image)
        return true
    }

    companion object {
        @JvmField val TYPE = CustomPacketPayload.Type<NoeticShelfKeybindNetworking>(HexKeys.id("use_noetic_shelf"))
        @JvmField val CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(256), NoeticShelfKeybindNetworking::keybindId,
            Identifier.STREAM_CODEC, NoeticShelfKeybindNetworking::dimension,
            BlockPos.STREAM_CODEC, NoeticShelfKeybindNetworking::pos, ::NoeticShelfKeybindNetworking
        )

        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").optional().playToServer(TYPE, CODEC) { request, context ->
                (context.player() as? ServerPlayer)?.let(request::use)
            }
        }
    }
}
