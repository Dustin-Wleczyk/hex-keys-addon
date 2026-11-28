package dev.munebase.hexkeys.casting.iotas

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.resources.Identifier
import java.util.Optional

class NoeticBookshelfIota(val ref: Ref) : Iota({ TYPE }) {
    @JvmRecord
    data class Ref(val dimension: Identifier, val pos: BlockPos, val keybindId: String?, val displayCode: String)

    override fun isTruthy(env: CastingEnvironment?) = true
    override fun toleratesOther(that: Iota) = that is NoeticBookshelfIota &&
        ref.dimension == that.ref.dimension && ref.pos == that.ref.pos
    override fun hashCode() = 31 * ref.dimension.hashCode() + ref.pos.hashCode()
    override fun display(): Component = Component.literal(PREFIX + ref.displayCode).withStyle(ChatFormatting.GOLD)

    companion object {
        const val PREFIX = "Noetic Bookshelf "
        private val CODEC = RecordCodecBuilder.mapCodec<NoeticBookshelfIota> { builder ->
            builder.group(
                Identifier.CODEC.fieldOf("dimension").forGetter { it.ref.dimension },
                Codec.LONG.fieldOf("pos").forGetter { it.ref.pos.asLong() },
                Codec.STRING.optionalFieldOf("keybind_id").forGetter { Optional.ofNullable(it.ref.keybindId) },
                Codec.STRING.optionalFieldOf("display_code", "??????").forGetter { it.ref.displayCode }
            ).apply(builder) { dimension, pos, key, code ->
                NoeticBookshelfIota(Ref(dimension, BlockPos.of(pos), key.orElse(null), code))
            }
        }
        @JvmField
        val TYPE: IotaType<NoeticBookshelfIota> = object : IotaType<NoeticBookshelfIota>() {
            override fun color() = 0xffffaa00.toInt()
            override fun codec() = CODEC
            override fun streamCodec() = ByteBufCodecs.fromCodecWithRegistries(CODEC.codec())
        }
    }
}
