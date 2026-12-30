package dev.munebase.hexkeys.blocks

import at.petrak.hexcasting.api.casting.eval.vm.LegacyContinuationNbt
import at.petrak.hexcasting.api.casting.iota.IotaType
import at.petrak.hexcasting.api.casting.iota.ListIota
import dev.munebase.hexkeys.HexKeys
import dev.munebase.hexkeys.casting.iotas.NoeticBookshelfIota
import dev.munebase.hexkeys.network.NoeticShelfBindings
import dev.munebase.hexkeys.network.NoeticShelfKeybindNetworking
import net.minecraft.core.BlockPos
import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import java.util.Random
import java.util.UUID

class BlockEntityNoeticBookshelf(pos: BlockPos, state: BlockState) : BlockEntity(HexKeys.NOETIC_SHELF_TILE.get(), pos, state) {
    var storedIota: ListIota? = null
        private set
    var owner: UUID? = null
        private set
    var keybindId: String? = null
        private set
    var displayCode: String? = null
        private set
    private var opaqueProgram: CompoundTag? = null
    private var needsLegacyOwner = false

    fun hasStoredIota() = storedIota != null || opaqueProgram != null

    fun hasAccess(player: ServerPlayer): Boolean {
        val recorded = owner
        if (recorded != null) return recorded == player.uuid
        if (!needsLegacyOwner) return false
        val id = keybindId ?: return false
        val dimension = level?.dimension()?.identifier() ?: return false
        return NoeticShelfBindings.owns(player, NoeticShelfKeybindNetworking(id, dimension, blockPos))
    }

    fun canBind(player: ServerPlayer): Boolean = if (owner == null && !needsLegacyOwner) true else hasAccess(player)

    internal fun acceptsVerifiedBinding(player: ServerPlayer) = owner == player.uuid || owner == null && needsLegacyOwner

    internal fun recordVerifiedBinding(player: ServerPlayer) {
        if (owner != null || !needsLegacyOwner) return
        owner = player.uuid
        needsLegacyOwner = false
        setChanged()
    }

    fun bind(player: ServerPlayer) {
        val world = level as? ServerLevel ?: return
        if (!canBind(player)) return
        owner = player.uuid
        needsLegacyOwner = false
        val dimension = world.dimension().identifier()
        if (displayCode == null) {
            val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
            val random = Random(31L * blockPos.asLong() + dimension.hashCode())
            displayCode = (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
        }
        if (keybindId == null) keybindId = "hknb_${dimension}_${blockPos.asLong()}_${UUID.randomUUID()}"
        setChanged()
        NoeticShelfBindings.register(player, reference(world))
    }

    fun reference(world: ServerLevel) =
        NoeticBookshelfIota.Ref(world.dimension().identifier(), blockPos.immutable(), keybindId, displayCode ?: "??????")

    fun setStoredIota(value: ListIota?) {
        storedIota = value
        opaqueProgram = null
        setChanged()
        val state = blockState
        val world = level ?: return
        if (state.getValue(BlockNoeticBookshelf.HAS_BOOKS) != hasStoredIota()) {
            world.setBlock(blockPos, state.setValue(BlockNoeticBookshelf.HAS_BOOKS, hasStoredIota()), Block.UPDATE_ALL)
        }
    }

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        val world = level as? ServerLevel
        if (world != null) revokeBinding(world)
        super.preRemoveSideEffects(pos, state)
    }

    fun revokeBinding(world: ServerLevel) {
        val playerId = owner ?: return
        val id = keybindId ?: return
        NoeticShelfBindings.unregister(world, playerId, id)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        val program = storedIota
        if (program != null) output.store("iota", IotaType.TYPED_CODEC, program)
        else opaqueProgram?.let { output.store("iota", CompoundTag.CODEC, it) }
        owner?.let { output.store("NoeticOwner", UUIDUtil.CODEC, it) }
        keybindId?.let { output.putString("NoeticKeybindId", it) }
        displayCode?.let { output.putString("NoeticDisplayCode", it) }
        if (needsLegacyOwner) output.putBoolean("NoeticLegacyBinding", true)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        owner = input.read("NoeticOwner", UUIDUtil.CODEC).orElse(null)
        keybindId = input.getString("NoeticKeybindId").filter(String::isNotBlank).orElse(null)
        displayCode = input.getString("NoeticDisplayCode").filter(String::isNotBlank).orElse(null)
        val raw = input.read("iota", CompoundTag.CODEC).orElse(null)
        val original = raw?.contains("hexcasting:type") == true
        storedIota = if (raw != null && original) decodeOriginalProgram(raw)
            else input.read("iota", IotaType.TYPED_CODEC).orElse(null) as? ListIota
        opaqueProgram = raw?.takeIf { storedIota == null }
        needsLegacyOwner = owner == null && keybindId != null &&
            (original || input.getBooleanOr("NoeticLegacyBinding", false) || input.getBooleanOr("dummy", true) == false)
    }

    private fun decodeOriginalProgram(raw: CompoundTag): ListIota? {
        if (raw.getStringOr("hexcasting:type", "") != "hexcasting:list") return null
        val payload = raw.get("hexcasting:data") ?: return null
        val converted = try {
            LegacyContinuationNbt.iotas(payload)
        } catch (_: IllegalArgumentException) {
            return null
        }
        return IotaType.TYPED_CODEC.listOf().parse(NbtOps.INSTANCE, converted).result().map(::ListIota).orElse(null)
    }
}
