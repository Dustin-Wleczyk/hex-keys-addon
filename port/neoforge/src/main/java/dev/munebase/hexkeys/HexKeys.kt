package dev.munebase.hexkeys

import at.petrak.hexcasting.api.HexRegistries
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import dev.munebase.hexkeys.blocks.BlockEntityNoeticBookshelf
import dev.munebase.hexkeys.blocks.BlockNoeticBookshelf
import dev.munebase.hexkeys.casting.environment.NoeticBookshelfAmbitComponent
import dev.munebase.hexkeys.casting.iotas.NoeticBookshelfIota
import dev.munebase.hexkeys.casting.patterns.operators.OpGetNoeticBookshelfRef
import dev.munebase.hexkeys.casting.patterns.operators.OpReadNoeticBookshelf
import dev.munebase.hexkeys.casting.patterns.spells.OpConcatNoeticBookshelf
import dev.munebase.hexkeys.casting.patterns.spells.OpEraseNoeticBookshelf
import dev.munebase.hexkeys.casting.patterns.spells.greater.OpWriteNoeticBookshelf
import dev.munebase.hexkeys.network.NoeticShelfKeybindNetworking
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntityType
import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.material.PushReaction
import net.minecraft.world.level.block.state.BlockBehaviour
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.minecraft.server.level.ServerPlayer
import java.util.function.Supplier

@Mod(HexKeys.ID)
class HexKeys(bus: IEventBus) {
    init {
        blocks.register(bus)
        items.register(bus)
        actions.register(bus)
        blockEntities.register(bus)
        bus.addListener(NoeticShelfKeybindNetworking::register)
        CastingEnvironment.addCreateEventListener { env, _ -> env.addExtension(NoeticBookshelfAmbitComponent(env)) }
        iotas.register(bus)
        Mindscape.register(bus)
        NeoForge.EVENT_BUS.addListener { event: PlayerTickEvent.Post ->
            (event.entity as? ServerPlayer)?.let(Mindscape::verify)
        }
    }

    companion object {
        const val ID = "hexkeys"
        @JvmStatic fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(ID, path)

        private val blocks = DeferredRegister.createBlocks(ID)
        private val items = DeferredRegister.createItems(ID)
        private val actions = DeferredRegister.create(HexRegistries.ACTION, ID)
        private val iotas = DeferredRegister.create(HexRegistries.IOTA_TYPE, ID)

        private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID)

        @JvmField val NOETIC_SHELF = blocks.registerBlock("noetic_bookshelf", ::BlockNoeticBookshelf, Supplier {
            BlockBehaviour.Properties.ofFullCopy(Blocks.BOOKSHELF).strength(3f, 4f)
                .lightLevel { if (it.getValue(BlockNoeticBookshelf.HAS_BOOKS)) 4 else 0 }
        })
        @JvmField val NOETIC_SHELF_TILE = blockEntities.register("noetic_bookshelf") { ->
            BlockEntityType(::BlockEntityNoeticBookshelf, NOETIC_SHELF.get())
        }

        init {
            items.registerSimpleBlockItem(NOETIC_SHELF)
            iotas.register("noetic_bookshelf") { -> NoeticBookshelfIota.TYPE }
            action("read_noetic_bookshelf", "qqqwqqqqqwedewqwede", HexDir.WEST, OpReadNoeticBookshelf)
            action("get_noetic_bookshelf_ref", "qwdedwqeedeeqwdedwqeede", HexDir.EAST, OpGetNoeticBookshelfRef)
            action("concat_noetic_bookshelf", "eeeweeeeewqaqwewqaq", HexDir.EAST, OpConcatNoeticBookshelf)
            action("erase_noetic_bookshelf", "qqqeedeeqqqeede", HexDir.EAST, OpEraseNoeticBookshelf)
            action("write_noetic_bookshelf", "wqwawqwqwqwqwqawewdwewa", HexDir.EAST, OpWriteNoeticBookshelf)
            val barrier = blocks.registerBlock("mindscape_barrier", ::Block, Supplier {
                BlockBehaviour.Properties.of().strength(-1f, 3600000f).noLootTable().noOcclusion()
                    .isValidSpawn { _, _, _, _ -> false }.noTerrainParticles().pushReaction(PushReaction.IMMOVEABLE)
            })
            items.registerSimpleBlockItem(barrier)
            iotas.register("mindscape") { -> MindscapeIota.TYPE }
            action("library", "qqqqqewwddada", HexDir.NORTH_WEST, LibrarySpells.access)
            action("visit_library", "waqqqqqewwddada", HexDir.EAST, LibrarySpells.visit)
            action("create_library_key", "ewdwewdeewdwewdewewdwe", HexDir.WEST, LibrarySpells.key)
            action("kleins_chest", "eawaeawqawwawqq", HexDir.SOUTH_EAST, LibrarySpells.klein)
        }

        private fun action(path: String, signature: String, dir: HexDir, action: Action) {
            actions.register(path) { -> ActionRegistryEntry(HexPattern.fromAngleString(signature, dir), action) }
        }
    }
}
