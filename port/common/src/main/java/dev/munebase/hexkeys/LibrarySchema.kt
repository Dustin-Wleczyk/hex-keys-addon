package dev.munebase.hexkeys

import at.petrak.hexcasting.api.misc.MediaConstants
import com.mojang.serialization.Codec
import net.minecraft.core.UUIDUtil
import java.util.UUID

object LibrarySchema {
    const val SLOTS = 54
    val SLOT = Codec.intRange(0, SLOTS - 1)
    val BUILT = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.intRange(0, MindscapeLayout.CURRENT_VERSION))

    fun <T> inventories(stack: Codec<T>): Codec<Map<UUID, List<T>>> =
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, stack.listOf())

    fun accessPrice(creating: Boolean) = MediaConstants.CRYSTAL_UNIT * if (creating) 64 else 1

    fun kleinPrice(occupied: Int) = MediaConstants.SHARD_UNIT + MediaConstants.DUST_UNIT * occupied / 4
}
