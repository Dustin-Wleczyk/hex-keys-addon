package dev.munebase.hexkeys.casting.patterns.spells.greater

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import at.petrak.hexcasting.common.blocks.akashic.BlockAkashicBookshelf
import at.petrak.hexcasting.common.blocks.akashic.BlockEntityAkashicBookshelf
import dev.munebase.hexkeys.HexKeys
import dev.munebase.hexkeys.Mindscape
import dev.munebase.hexkeys.blocks.BlockEntityNoeticBookshelf
import dev.munebase.hexkeys.blocks.BlockNoeticBookshelf
import dev.munebase.hexkeys.casting.iotas.NoeticBookshelfIota
import dev.munebase.hexkeys.casting.patterns.spells.NoeticBookshelfCostUtils
import dev.munebase.hexkeys.casting.patterns.spells.NoeticBookshelfTargetResolver
import dev.munebase.hexkeys.casting.patterns.spells.NoeticBookshelfTargetResolver.fail
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.Block

object OpWriteNoeticBookshelf : SpellAction {
    override val argc = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val value = ListIota(args.getList(1, argc))
        val ref = args[0] as? NoeticBookshelfIota
        val target = ref?.let { NoeticBookshelfTargetResolver.resolve(args, env, true) }
        val pos = target?.pos ?: args.getBlockPos(0, argc)
        val world = target?.world ?: env.world
        if (world.dimension() != Mindscape.WORLD) fail(pos, "noetic_write_mindscape_expected")
        if (target == null) env.assertPosInRangeForEditing(pos)
        val player = env.castingEntity as? ServerPlayer ?: fail(pos, "noetic_bookshelf_expected")
        val original = world.getBlockEntity(pos)
        val state = world.getBlockState(pos)
        when (original) {
            is BlockEntityNoeticBookshelf -> {
                if (!original.canBind(player)) fail(pos, "noetic_bookshelf_expected")
                if (original.hasStoredIota()) fail(pos, "bookshelf_not_empty")
            }
            is BlockEntityAkashicBookshelf -> if (original.pattern != null || original.iota != null ||
                state.getValue(BlockAkashicBookshelf.HAS_BOOKS)) fail(pos, "bookshelf_not_empty")
            else -> fail(pos, "noetic_or_akashic_bookshelf_expected")
        }
        MishapOthersName.getTrueNameMishapFromDatum(env.world, value, player)?.let { throw it }
        val cost = NoeticBookshelfCostUtils.BASE_WRITE_COST +
            NoeticBookshelfCostUtils.countTotalElements(value) * NoeticBookshelfCostUtils.WRITE_COST_PER_ELEMENT
        val effect = object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
            if (world.getBlockEntity(pos) === original && NoeticBookshelfTargetResolver.canEdit(env, world, player, pos)) {
                if (original is BlockEntityAkashicBookshelf && original.iota == null && original.pattern == null) {
                    world.setBlock(pos, HexKeys.NOETIC_SHELF.get().defaultBlockState()
                        .setValue(BlockNoeticBookshelf.FACING, state.getValue(BlockAkashicBookshelf.FACING)), Block.UPDATE_ALL)
                }
                val shelf = world.getBlockEntity(pos) as? BlockEntityNoeticBookshelf
                if (shelf != null && !shelf.hasStoredIota() && shelf.canBind(player)) {
                    shelf.bind(player)
                    shelf.setStoredIota(value)
                }
            }
            }
        }
        return SpellAction.Result(effect, cost, emptyList())
    }
}
