package dev.munebase.hexkeys

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
import net.minecraft.world.level.portal.TeleportTransition
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.attachment.AttachmentType
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.registries.NeoForgeRegistries
import java.util.Optional
import java.util.UUID
import java.util.function.Supplier

object Mindscape {
    @JvmField val WORLD = ResourceKey.create(Registries.DIMENSION, HexKeys.id("mindscape"))
    private val attachments = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HexKeys.ID)
    private val visits = attachments.register("visit") { ->
        AttachmentType.builder(Supplier { Optional.empty<Visit>() })
            .serialize(Visit.CODEC.optionalFieldOf("visit")) { it.isPresent }.build()
    }

    internal fun register(bus: IEventBus) = attachments.register(bus)
    internal fun inside(player: ServerPlayer) = player.level().dimension() == WORLD
    private fun visit(player: ServerPlayer): Visit? = player.getData(visits).orElse(null)

    @JvmStatic
    fun restoreOriginalVisit(player: ServerPlayer, savedDimension: String, archive: CompoundTag) {
        if (savedDimension != WORLD.identifier().toString() || player.getExistingDataOrNull(visits)?.isPresent == true) return
        val tag = originalPlayerData(archive)
        val owner = try {
            UUID.fromString(tag.getStringOr("CURRENT_MINDSCAPE_OWNER_UUID", ""))
        } catch (_: IllegalArgumentException) {
            return
        }
        val dimension = Identifier.tryBuild(tag.getStringOr("LAST_DIMENSION_MOD_ID", ""),
            tag.getStringOr("LAST_DIMENSION_MOD_DIMENSION", "")) ?: return
        val key = ResourceKey.create(Registries.DIMENSION, dimension)
        if (key == WORLD) return
        val server = player.level().server
        val level = server.getLevel(key) ?: return
        val x = tag.getDoubleOr("LAST_DIMENSION_X", Double.NaN)
        val y = tag.getDoubleOr("LAST_DIMENSION_Y", Double.NaN)
        val z = tag.getDoubleOr("LAST_DIMENSION_Z", Double.NaN)
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
        val origin = Vec3(x, y, z)
        val pos = BlockPos.containing(origin)
        if (!level.isInWorldBounds(pos) || !level.worldBorder.isWithinBounds(pos)
            || LibraryData.get(server).version(owner) == null) return
        player.setData(visits, Optional.of(Visit(owner, key, origin, tag.getBooleanOr("LAST_DIMENSION_COULD_FLY", false))))
        if (inside(player)) player.abilities.mayfly = true
    }

    @JvmStatic
    fun center(owner: UUID, version: Int): BlockPos = MindscapeLayout.center(owner, version)

    internal fun template(world: ServerLevel): StructureTemplate? =
        world.structureTemplateManager.get(HexKeys.id("mindscape")).orElse(null)

    internal fun enter(player: ServerPlayer, world: ServerLevel, owner: UUID, create: StructureTemplate?) {
        val previous = visit(player)
        if (inside(player) && previous == null) return
        val data = LibraryData.get(world.server)
        val knownVersion = data.version(owner)
        val destination = center(owner, knownVersion ?: MindscapeLayout.CURRENT_VERSION)
        if (knownVersion == null) {
            if (create == null) return
            val size = create.size
            val origin = BlockPos(destination.x - size.x / 2, MindscapeLayout.FLOOR - (size.y - 20), destination.z - size.z / 2)
            if (!create.placeInWorld(world, origin, BlockPos.ZERO, StructurePlaceSettings().setIgnoreEntities(true),
                    world.random, Block.UPDATE_CLIENTS)) return
            data.record(owner, MindscapeLayout.CURRENT_VERSION)
        }

        val next = if (inside(player)) previous!!.copy(owner = owner) else Visit(
            owner, player.level().dimension(), player.position(), player.abilities.mayfly)
        if (!move(player, world, Vec3.atBottomCenterOf(destination))) return
        player.setData(visits, Optional.of(next))
        player.abilities.mayfly = true
        player.onUpdateAbilities()
    }

    internal fun leave(player: ServerPlayer) {
        val server = player.level().server
        val previous = visit(player)
        val origin = previous?.let { server.getLevel(it.dimension) }
        val respawn = player.respawnConfig?.respawnData()
        val destination = origin ?: respawn?.dimension()?.takeUnless { it == WORLD }?.let(server::getLevel)
            ?: server.overworld()
        val fallback = if (respawn?.dimension() == destination.dimension()) respawn.pos() else destination.respawnData.pos()
        val position = if (origin != null && previous != null) previous.position else Vec3.atBottomCenterOf(fallback)
        if (!move(player, destination, position)) return
        player.abilities.mayfly = previous?.mayFly ?: (player.isCreative || player.isSpectator)
        if (!player.abilities.mayfly) player.abilities.flying = false
        player.onUpdateAbilities()
        player.removeData(visits)
    }

    internal fun verify(player: ServerPlayer) {
        if (!inside(player) || !player.isAlive) return
        val active = visit(player)
        val version = active?.let { LibraryData.get(player.level().server).version(it.owner) }
        if (active == null || version == null) {
            leave(player)
            return
        }
        val center = Vec3.atBottomCenterOf(center(active.owner, version))
        if (player.y < -40 || player.position().distanceToSqr(center) > 3000.0 * 3000.0) {
            player.resetFallDistance()
            move(player, player.level(), center)
        }
    }

    private fun move(player: ServerPlayer, world: ServerLevel, pos: Vec3): Boolean =
        player.teleport(TeleportTransition(world, pos, Vec3.ZERO, player.yRot, player.xRot,
            TeleportTransition.DO_NOTHING)) != null

    private data class Visit(val owner: UUID, val dimension: ResourceKey<Level>, val position: Vec3,
                             val mayFly: Boolean) {
        companion object {
            val CODEC: Codec<Visit> = RecordCodecBuilder.create { builder ->
                builder.group(UUIDUtil.CODEC.fieldOf("owner").forGetter(Visit::owner),
                    ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Visit::dimension),
                    Vec3.CODEC.fieldOf("position").forGetter(Visit::position),
                    Codec.BOOL.fieldOf("may_fly").forGetter(Visit::mayFly)).apply(builder, ::Visit)
            }
        }
    }
}
