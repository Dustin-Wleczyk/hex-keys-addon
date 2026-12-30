package dev.munebase.hexkeys

import com.mojang.logging.LogUtils
import com.mojang.serialization.Dynamic
import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.SharedConstants
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.resources.RegistryOps
import net.minecraft.server.MinecraftServer
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.SimpleContainer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.dimension.DimensionType
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import net.minecraft.world.level.storage.LevelResource
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

internal class LibraryData private constructor(
    private val built: MutableMap<UUID, Int>,
    persisted: Map<UUID, List<StoredStack>>
) : SavedData() {
    private val storage = mutableMapOf<UUID, SimpleContainer>()

    init {
        persisted.forEach { (owner, items) ->
            val inventory = inventory(owner)
            items.forEach { (slot, stack) -> inventory.setItem(slot, stack) }
        }
    }

    fun version(owner: UUID): Int? = built[owner]

    fun record(owner: UUID, version: Int) {
        built[owner] = version
        setDirty()
    }

    fun inventory(owner: UUID): SimpleContainer = storage.getOrPut(owner) {
        object : SimpleContainer(LibrarySchema.SLOTS) {
            override fun setChanged() {
                super.setChanged()
                setDirty()
            }
        }
    }

    private fun snapshot(): Map<UUID, List<StoredStack>> = storage.mapValues { (_, container) ->
        container.items.mapIndexedNotNull { index, stack -> if (stack.isEmpty) null else StoredStack(index, stack) }
    }.filterValues { it.isNotEmpty() }

    private data class StoredStack(val slot: Int, val stack: ItemStack) {
        companion object {
            val CODEC: Codec<StoredStack> = RecordCodecBuilder.create { builder ->
                builder.group(LibrarySchema.SLOT.fieldOf("slot").forGetter(StoredStack::slot),
                    ItemStack.CODEC.fieldOf("stack").forGetter(StoredStack::stack)).apply(builder, ::StoredStack)
            }
        }
    }

    companion object {
        private val CODEC: Codec<LibraryData> = RecordCodecBuilder.create { builder ->
            builder.group(LibrarySchema.BUILT.fieldOf("built")
                .forGetter { data: LibraryData -> data.built },
                LibrarySchema.inventories(StoredStack.CODEC).fieldOf("klein")
                    .forGetter(LibraryData::snapshot)).apply(builder) { built, items -> LibraryData(built.toMutableMap(), items) }
        }
        private val TYPE = SavedDataType(HexKeys.id("libraries"), { LibraryData(mutableMapOf(), emptyMap()) }, CODEC, null)
        private val LOGGER = LogUtils.getLogger()
        private const val ORIGINAL_DATA_VERSION = 3465

        fun get(server: MinecraftServer): LibraryData {
            val storage = server.overworld().dataStorage
            storage.get(TYPE)?.let { return it }
            val imported = readOriginal(server)
            storage.set(TYPE, imported)
            return imported
        }

        private fun readOriginal(server: MinecraftServer): LibraryData {
            val root = server.getWorldPath(LevelResource.ROOT)
            val dataFolders = listOf(DimensionType.getStorageFolder(Level.OVERWORLD, root).resolve("data"), root.resolve("data"))
            val status = dataFolders.firstNotNullOfOrNull { read(it.resolve("hexkeys_mindscape_state.dat")) }
            val klein = dataFolders.firstNotNullOfOrNull { read(it.resolve("hexkeys_klein_storage_state.dat")) }
            val built = mutableMapOf<UUID, Int>()
            val inventories = mutableMapOf<UUID, List<StoredStack>>()

            for (entry in status?.getCompoundOrEmpty("data")?.getListOrEmpty("internallyLearned").orEmpty()) {
                val owner = (entry as? StringTag)?.value()?.let(::uuid) ?: continue
                built[owner] = originalLayout(server, owner)
            }
            if (klein != null) {
                val owners = klein.getCompoundOrEmpty("data").getCompoundOrEmpty("klein_map")
                val version = klein.getIntOr("DataVersion", ORIGINAL_DATA_VERSION)
                val ops = RegistryOps.create(NbtOps.INSTANCE, server.overworld().registryAccess())
                val fixer = DataFixers.getDataFixer()
                val target = SharedConstants.getCurrentVersion().dataVersion().version()
                for (key in owners.keySet()) {
                    val owner = uuid(key) ?: continue
                    val items = owners.getListOrEmpty(key).mapNotNull { entry ->
                        val old = entry as? CompoundTag ?: return@mapNotNull null
                        val slot = old.getByte("Slot").orElse(null)?.toInt()?.and(255) ?: return@mapNotNull null
                        if (slot !in 0 until LibrarySchema.SLOTS) return@mapNotNull null
                        val fixed = fixer.update(References.ITEM_STACK, Dynamic<Tag>(NbtOps.INSTANCE, old), version, target)
                        val stack = ItemStack.CODEC.parse(ops, fixed.value).result().orElse(null)
                        stack?.takeUnless(ItemStack::isEmpty)?.let { StoredStack(slot, it) }
                    }
                    if (items.isNotEmpty()) inventories[owner] = items
                }
            }
            return LibraryData(built, inventories)
        }

        private fun originalLayout(server: MinecraftServer, owner: UUID): Int {
            val root = server.getWorldPath(LevelResource.ROOT)
            val file = listOf(server.getWorldPath(LevelResource.PLAYER_DATA_DIR), root.resolve("playerdata"))
                .firstNotNullOfOrNull { read(it.resolve("$owner.dat")) }
            return file?.getCompoundOrEmpty("hexkeys.data")?.let(::originalPlayerData)?.getIntOr("MINDSCAPE_VERSION_NUM", 0)
                ?.takeIf { it in 0..MindscapeLayout.CURRENT_VERSION } ?: 0
        }

        private fun uuid(value: String): UUID? = try {
            UUID.fromString(value).takeIf { it.toString().equals(value, ignoreCase = true) }
        } catch (_: IllegalArgumentException) {
            null
        }

        private fun read(path: Path): CompoundTag? {
            if (!Files.isRegularFile(path)) return null
            return try {
                NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap())
            } catch (error: IOException) {
                LOGGER.warn("Could not read original Hex Keys state at {}", path, error)
                null
            }
        }
    }
}

internal fun originalPlayerData(archive: CompoundTag): CompoundTag =
    archive.getCompoundOrEmpty("hexkeys.data").getCompoundOrEmpty("hexkeys:hexkeys")
