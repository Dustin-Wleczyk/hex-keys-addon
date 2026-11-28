package dev.munebase.hexkeys.network

import dev.munebase.dynamickeybinds.action.DynamicKeybindAction
import dev.munebase.dynamickeybinds.model.DisplayArg
import dev.munebase.dynamickeybinds.model.DisplaySpec
import dev.munebase.dynamickeybinds.server.DynamicKeyServerApi
import dev.munebase.dynamickeybinds.server.ServerKeybindPersistence
import dev.munebase.hexkeys.blocks.BlockNoeticBookshelf
import dev.munebase.hexkeys.casting.iotas.NoeticBookshelfIota.Ref
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.storage.LevelResource
import net.neoforged.fml.ModList
import java.util.UUID

object NoeticShelfBindings {
    fun available() = ModList.get().isLoaded("dynamickeybinds")

    fun register(player: ServerPlayer, ref: Ref) {
        if (available()) Provider.register(player, ref)
    }

    fun unregister(world: ServerLevel, owner: UUID, id: String) {
        if (available()) Provider.unregister(world, owner, id)
    }

    fun owns(player: ServerPlayer, request: NoeticShelfKeybindNetworking): Boolean =
        available() && Provider.owns(player, request)

    private object Provider {
        fun register(player: ServerPlayer, ref: Ref) {
            val id = ref.keybindId ?: return
            val data = CompoundTag().apply {
                putString("KeyID", id)
                putString("Dimension", ref.dimension.toString())
                putInt("X", ref.pos.x)
                putInt("Y", ref.pos.y)
                putInt("Z", ref.pos.z)
            }
            val action = DynamicKeybindAction(BlockNoeticBookshelf.NOETIC_KEYBIND_ACTION_ID, data)
            val display = DisplaySpec.ofTranslationKeyWithFallbackAndArgs(
                "key.hexkeys.noetic_bookshelf", "Noetic Bookshelf %s", listOf(DisplayArg.StringArg(ref.displayCode)))
            DynamicKeyServerApi.registerForPlayer(player, id, -1, "hexkeys.noetic_bookshelf", action, display)
        }

        fun unregister(world: ServerLevel, owner: UUID, id: String) {
            val player = world.server.playerList.getPlayer(owner)
            if (player != null) {
                DynamicKeyServerApi.unregisterForPlayer(player, id)
                return
            }
            val path = world.server.getWorldPath(LevelResource.ROOT).resolve("data")
            val original = ServerKeybindPersistence.loadKeybinds(path, owner.toString())
            val retained = original.filterNot { it.id() == id }
            if (retained.size != original.size) ServerKeybindPersistence.saveKeybinds(path, owner.toString(), retained)
        }

        fun owns(player: ServerPlayer, request: NoeticShelfKeybindNetworking): Boolean {
            val path = player.level().server.getWorldPath(LevelResource.ROOT).resolve("data")
            return ServerKeybindPersistence.loadKeybinds(path, player.uuid.toString()).any { binding ->
                if (binding.id() != request.keybindId) return@any false
                val action = binding.action().orElse(null) ?: return@any false
                val data = action.data()
                action.actionID() == BlockNoeticBookshelf.NOETIC_KEYBIND_ACTION_ID &&
                    data.getStringOr("KeyID", "") == request.keybindId &&
                    data.getStringOr("Dimension", "") == request.dimension.toString() &&
                    data.getInt("X").orElse(null) == request.pos.x &&
                    data.getInt("Y").orElse(null) == request.pos.y &&
                    data.getInt("Z").orElse(null) == request.pos.z
            }
        }
    }
}
