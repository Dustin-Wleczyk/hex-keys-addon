package dev.munebase.hexkeys

import net.minecraft.core.BlockPos
import java.util.Random
import java.util.UUID

object MindscapeLayout {
    const val FLOOR = 64
    const val CURRENT_VERSION = 1

    fun center(owner: UUID, version: Int): BlockPos {
        val spacing = if (version == 0) 20000 else 500
        val range = if (version == 0) 1000 else 2000
        val x = spacing * Random(owner.leastSignificantBits).nextInt(-range, range)
        val z = spacing * Random(owner.mostSignificantBits).nextInt(-range, range)
        return BlockPos(x, FLOOR + 2, z)
    }
}
