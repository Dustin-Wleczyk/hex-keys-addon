package dev.munebase.hexkeys.casting.patterns.spells

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import dev.munebase.hexkeys.blocks.BlockEntityNoeticBookshelf
import dev.munebase.hexkeys.casting.iotas.NoeticBookshelfIota
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3

object NoeticBookshelfTargetResolver {
    data class Target(val world: ServerLevel, val pos: BlockPos, val shelf: BlockEntityNoeticBookshelf)

    fun resolve(args: List<Iota>, env: CastingEnvironment, edit: Boolean = false): Target {
        val iota = args[0] as? NoeticBookshelfIota
        val pos = iota?.ref?.pos ?: args.getBlockPos(0, args.size)
        val world = if (iota == null) env.world else env.world.server.getLevel(
            ResourceKey.create(Registries.DIMENSION, iota.ref.dimension)) ?: fail(pos, "noetic_bookshelf_expected")
        if (iota == null) env.assertPosInRange(pos)
        val shelf = world.getBlockEntity(pos) as? BlockEntityNoeticBookshelf ?: fail(pos, "noetic_bookshelf_expected")
        if (iota != null && iota.ref.keybindId != shelf.keybindId) fail(pos, "noetic_bookshelf_expected")
        val player = env.castingEntity as? ServerPlayer ?: fail(pos, "noetic_bookshelf_expected")
        if (!shelf.hasAccess(player) || (edit && !canEdit(env, world, player, pos))) {
            fail(pos, "noetic_bookshelf_expected")
        }
        return Target(world, pos, shelf)
    }

    fun canEdit(env: CastingEnvironment, world: ServerLevel, player: ServerPlayer, pos: BlockPos) =
        world.mayInteract(player, pos) && (world != env.world || env.canEditBlockAt(pos))

    fun fail(pos: BlockPos, message: String): Nothing = throw NoeticShelfMishap(pos, message)
}
