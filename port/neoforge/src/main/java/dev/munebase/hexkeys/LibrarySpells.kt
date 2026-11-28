package dev.munebase.hexkeys

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.ConstMediaAction
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.mishaps.MishapBadLocation
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.utils.TreeList
import net.minecraft.world.item.DyeColor
import at.petrak.hexcasting.api.misc.MediaConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.inventory.ChestMenu

internal object LibrarySpells {
    val key = object : ConstMediaAction {
        override val argc = 0
        override fun execute(args: List<Iota>, env: CastingEnvironment): List<Iota> {
            val caster = env.castingEntity as? ServerPlayer ?: return emptyList()
            env.assertEntityInRange(caster)
            return listOf(MindscapeIota(caster.uuid, caster.gameProfile.name))
        }
    }

    val access = object : SpellAction {
        override val argc = 0
        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
            if (Mindscape.inside(player)) return spell(player, 0) { Mindscape.leave(player) }
            val world = env.world.server.getLevel(Mindscape.WORLD)
                ?: throw MishapBadLocation(player.position(), "bad_dimension")
            val creating = LibraryData.get(env.world.server).version(player.uuid) == null
            val template = if (creating) Mindscape.template(world)
                ?: throw MishapBadLocation(player.position(), "bad_dimension") else null
            val cost = LibrarySchema.accessPrice(creating)
            return spell(player, cost) { Mindscape.enter(player, world, player.uuid, template) }
        }
    }

    val visit = object : SpellAction {
        override val argc = 1
        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
            val key = args[0] as? MindscapeIota ?: throw VisitMishap("not_a_mindscape_key")
            val world = env.world.server.getLevel(Mindscape.WORLD)
                ?: throw MishapBadLocation(player.position(), "bad_dimension")
            if (LibraryData.get(env.world.server).version(key.owner) == null) {
                throw VisitMishap("mindscape_doesnt_exist")
            }
            return spell(player, MediaConstants.CRYSTAL_UNIT) { Mindscape.enter(player, world, key.owner, null) }
        }
    }

    val klein = object : SpellAction {
        override val argc = 0
        override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
            val player = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()
            val inventory = LibraryData.get(env.world.server).inventory(player.uuid)
            val occupied = inventory.items.count { !it.isEmpty }
            val cost = LibrarySchema.kleinPrice(occupied)
            return spell(player, cost) {
                player.openMenu(SimpleMenuProvider({ id, slots, _ -> ChestMenu.sixRows(id, slots, inventory) },
                    Component.translatable("container.kleins_chest")))
            }
        }
    }

    private fun spell(player: ServerPlayer, cost: Long, effect: () -> Unit): SpellAction.Result =
        SpellAction.Result(object : RenderedSpell {
            override fun cast(env: CastingEnvironment) = effect()
        }, cost, listOf(ParticleSpray.burst(player.position(), 1.0)))
}

private class VisitMishap(private val reason: String) : Mishap() {
    override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.BROWN)
    override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = error(reason)
    override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>) = stack
}
