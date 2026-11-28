package dev.munebase.hexkeys.casting.patterns.spells

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getList
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.ListIota
import at.petrak.hexcasting.api.casting.mishaps.MishapOthersName
import net.minecraft.server.level.ServerPlayer

object OpConcatNoeticBookshelf : SpellAction {
    override val argc = 2
    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = NoeticBookshelfTargetResolver.resolve(args, env, true)
        val original = target.shelf.storedIota ?: NoeticBookshelfTargetResolver.fail(target.pos, "noetic_bookshelf_empty")
        val extra = ListIota(args.getList(1, argc))
        val player = env.castingEntity as ServerPlayer
        MishapOthersName.getTrueNameMishapFromDatum(env.world, extra, player)?.let { throw it }
        val cost = NoeticBookshelfCostUtils.countTotalElements(extra) * NoeticBookshelfCostUtils.CONCAT_COST_PER_ELEMENT
        return SpellAction.Result(object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
            if (target.world.getBlockEntity(target.pos) === target.shelf && target.shelf.storedIota === original &&
                NoeticBookshelfTargetResolver.canEdit(env, target.world, player, target.pos)) {
                target.shelf.setStoredIota(ListIota(original.list.toList() + extra.list.toList()))
            }
            }
        }, cost, emptyList())
    }
}
