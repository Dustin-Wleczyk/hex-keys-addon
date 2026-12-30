package dev.munebase.hexkeys.casting.patterns.spells

import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import net.minecraft.server.level.ServerPlayer

object OpEraseNoeticBookshelf : SpellAction {
    override val argc = 1
    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = NoeticBookshelfTargetResolver.resolve(args, env, true)
        val original = target.shelf.storedIota
        val player = env.castingEntity as ServerPlayer
        val cost = NoeticBookshelfCostUtils.countTotalElements(original) * NoeticBookshelfCostUtils.ERASE_COST_PER_ELEMENT
        return SpellAction.Result(object : RenderedSpell {
            override fun cast(env: CastingEnvironment) {
            if (target.world.getBlockEntity(target.pos) === target.shelf && target.shelf.storedIota === original &&
                NoeticBookshelfTargetResolver.canEdit(env, target.world, player, target.pos)) {
                target.shelf.setStoredIota(null)
                target.shelf.revokeBinding(target.world)
                player.hurtServer(player.level(), player.damageSources().magic(), 1f)
            }
            }
        }, cost, emptyList())
    }
}
