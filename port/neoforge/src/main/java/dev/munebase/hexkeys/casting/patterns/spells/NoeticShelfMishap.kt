package dev.munebase.hexkeys.casting.patterns.spells

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.utils.TreeList
import net.minecraft.core.BlockPos
import net.minecraft.world.item.DyeColor

class NoeticShelfMishap(val pos: BlockPos, private val id: String) : Mishap() {
    override fun accentColor(env: CastingEnvironment, errorCtx: Context) = dyeColor(DyeColor.PURPLE)
    override fun errorMessage(env: CastingEnvironment, errorCtx: Context) = error(id)
    override fun execute(env: CastingEnvironment, errorCtx: Context, stack: TreeList<Iota>) = stack
}
