package dev.munebase.hexkeys

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.iota.IotaType
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.ChatFormatting
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import java.util.UUID

class MindscapeIota(val owner: UUID, val ownerName: String) : Iota({ TYPE }) {
    override fun isTruthy(env: CastingEnvironment?) = true
    override fun toleratesOther(that: Iota) = that is MindscapeIota && owner == that.owner
    override fun hashCode() = owner.hashCode()
    override fun display(): Component = Component.literal("$ownerName's Library").withStyle(ChatFormatting.GOLD)

    companion object {
        @JvmField
        val TYPE: IotaType<MindscapeIota> = object : IotaType<MindscapeIota>() {
            override fun color() = 0x55ffff
            override fun codec() = RecordCodecBuilder.mapCodec<MindscapeIota> { builder ->
                builder.group(UUIDUtil.CODEC.fieldOf("uuid").forGetter(MindscapeIota::owner),
                    Codec.STRING.fieldOf("name").forGetter(MindscapeIota::ownerName)).apply(builder, ::MindscapeIota)
            }
            override fun streamCodec(): StreamCodec<RegistryFriendlyByteBuf, MindscapeIota> = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, MindscapeIota::owner, ByteBufCodecs.STRING_UTF8, MindscapeIota::ownerName, ::MindscapeIota)
        }
    }
}
