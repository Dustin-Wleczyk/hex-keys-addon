package dev.munebase.hexkeys.casting.environment

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.eval.CastingEnvironmentComponent
import dev.munebase.hexkeys.blocks.BlockEntityNoeticBookshelf
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3

class NoeticBookshelfAmbitComponent(private val environment: CastingEnvironment) : CastingEnvironmentComponent.IsVecInRange {
    override fun getKey() = KEY

    override fun onIsVecInRange(vec: Vec3, current: Boolean): Boolean {
        if (current) return true
        val caster = environment.castingEntity as? ServerPlayer ?: return false
        val pos = BlockPos.containing(vec)
        return environment.world.hasChunkAt(pos) &&
            (environment.world.getBlockEntity(pos) as? BlockEntityNoeticBookshelf)?.owner == caster.uuid
    }

    companion object {
        private val KEY = object : CastingEnvironmentComponent.Key<CastingEnvironmentComponent.IsVecInRange> {}
    }
}
