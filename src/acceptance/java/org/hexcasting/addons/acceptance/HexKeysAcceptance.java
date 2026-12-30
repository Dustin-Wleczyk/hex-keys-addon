package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.common.blocks.circles.BlockEntitySlate;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.casting.PatternRegistryManifest;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.common.lib.HexItems;
import com.mojang.authlib.GameProfile;
import dev.munebase.hexkeys.HexKeys;
import dev.munebase.hexkeys.Mindscape;
import dev.munebase.hexkeys.MindscapeIota;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.PacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod("hexkeys_acceptance")
public final class HexKeysAcceptance {
    private static final Logger LOG = LoggerFactory.getLogger(HexKeysAcceptance.class);
    private static final UUID OWNER = new UUID(13, -7);
    private static final UUID GUEST = new UUID(-8, 19);
    private static final Vec3 ORIGIN = new Vec3(5.5, 82, 5.5);
    private static final BlockPos FOCUS = new BlockPos(7, 82, 7);
    private static final long FUND = 80 * MediaConstants.CRYSTAL_UNIT;
    private static final int SLOT = 31;

    public HexKeysAcceptance() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) ->
                event.getServer().overworld().setChunkForced(0, 0, true));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() != 30) return;
            try {
                run(event.getServer().overworld(), FMLPaths.GAMEDIR.get());
            } catch (Throwable failure) {
                LOG.error("HEXKEYS ACCEPTANCE FAIL", failure);
            } finally {
                event.getServer().halt(false);
            }
        });
    }

    private static ServerPlayer create(ServerLevel world, UUID uuid, String name) {
        var player = new ServerPlayer(world.getServer(), world, new GameProfile(uuid, name), ClientInformation.createDefault());
        var transport = new net.minecraft.network.Connection(PacketFlow.SERVERBOUND) {
            @Override public void setListenerForServerboundHandshake(PacketListener listener) {}
        };
        new EmbeddedChannel(transport);
        player.connection = new ServerGamePacketListenerImpl(world.getServer(), transport, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet, ChannelFutureListener listener) {}
        };
        player.connection.markClientLoaded();
        return player;
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }

    @SuppressWarnings("unchecked")
    private static TreeList<Iota> cast(ServerPlayer player, String path, boolean expectSuccess, Iota... args) {
        var world = player.level();
        var actions = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var id = HexKeys.id(path);
        var key = ResourceKey.create(HexRegistries.ACTION, id);
        boolean perWorld = path.equals("create_library_key") || path.equals("kleins_chest");
        var strokes = perWorld ? PatternRegistryManifest.getCanonicalStrokesPerWorld(key, world)
                : actions.getValue(id).prototype();
        check(strokes != null, "registered native glyph " + path);
        var image = new CastingImage(TreeList.from(List.of(args)), 0, TreeList.empty(), false, false, 0, Map.of());
        var vm = new CastingVM(image, new StaffCastEnv(player, InteractionHand.MAIN_HAND));
        var resolution = vm.queueExecuteAndWrapIota(new PatternIota(strokes), world).getResolutionType();
        check(resolution.getSuccess() == expectSuccess, path + " returned " + resolution);
        return vm.getImage().getStack();
    }

    private static void fund(ServerPlayer player, long media) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), media, media));
        var advancement = player.level().getServer().getAdvancements().get(Identifier.parse("hexcasting:enlightenment"));
        for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
    }

    private static long media(ServerPlayer player) {
        return HexAPI.instance().findMediaHolder(player.getInventory().getItem(10)).withdrawMedia(-1, true);
    }

    private static ChestMenu openKlein(ServerPlayer player, int occupied) {
        var before = media(player);
        cast(player, "kleins_chest", true);
        check(player.containerMenu instanceof ChestMenu, "the real generic container menu was opened");
        var menu = (ChestMenu) player.containerMenu;
        check(menu.getRowCount() == 6 && media(player) == before - MediaConstants.SHARD_UNIT
                - occupied * MediaConstants.DUST_UNIT / 4, "original 54-slot menu and exact occupied-slot fee");
        return menu;
    }

    private static void run(ServerLevel overworld, Path profile) throws Exception {
        var world = overworld.getServer().getLevel(Mindscape.WORLD);
        check(world != null && world.getHeight() == 256 && !ModList.get().isLoaded("dynamickeybinds"),
                "real mindscape dimension and isolated core");
        var expected = Vec3.atBottomCenterOf(Mindscape.center(OWNER, 1));
        var saved = profile.resolve("owner.dat");
        var owner = create(Files.exists(saved) ? world : overworld, OWNER, "MindscapeOwner");
        boolean restoring = Files.exists(saved);
        var stored = new ItemStack(Items.COPPER_INGOT, 12);
        stored.set(DataComponents.CUSTOM_NAME, Component.literal("Klein evidence"));
        var roomMarker = BlockPos.containing(expected).offset(1, 0, 0);
        MindscapeIota ownerKey;

        if (!restoring) {
            owner.setPos(ORIGIN);
            overworld.addNewPlayer(owner);
            fund(owner, 1);
            cast(owner, "library", false);
            check(owner.level() == overworld && !owner.getAbilities().mayfly, "underfunded cast creates no visit");
            fund(owner, FUND);
            ownerKey = (MindscapeIota) cast(owner, "create_library_key", true).getLast();
            check(ownerKey.getOwner().equals(OWNER), "original per-world key reflects the actual caster");
            cast(owner, "visit_library", false, ownerKey);
            cast(owner, "visit_library", false, new NullIota());

            var focus = new ItemStack(HexItems.FOCUS.get());
            check(HexAPI.instance().findIotaHolder(focus).writeIota(ownerKey, false), "native focus stores library key");
            overworld.setBlockAndUpdate(FOCUS, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) overworld.getBlockEntity(FOCUS)).setItem(0, focus);
            cast(owner, "library", true);
            check(owner.level() == world && owner.position().equals(expected) && owner.getAbilities().mayfly
                    && media(owner) == FUND - 64 * MediaConstants.CRYSTAL_UNIT, "paid first entry and flight at original layout");
            long originalLibraryBlocks = BlockPos.betweenClosedStream(BlockPos.containing(expected).offset(-3, -3, -3),
                    BlockPos.containing(expected).offset(3, 1, 3)).filter(pos -> !world.getBlockState(pos).isAir()).count();
            check(originalLibraryBlocks > 20, "the original library template placed actual surroundings");
            world.setBlockAndUpdate(roomMarker, Blocks.GOLD_BLOCK.defaultBlockState());

            var menu = openKlein(owner, 0);
            menu.setCarried(stored.copy());
            menu.clicked(SLOT, 0, ContainerInput.PICKUP, owner);
            check(menu.getCarried().isEmpty() && ItemStack.matches(menu.getSlot(SLOT).getItem(), stored),
                    "native menu deposited a component-bearing stack into slot 31");
            owner.closeContainer();
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
            owner.saveWithoutId(output);
            NbtIo.writeCompressed(output.buildResult(), saved);
        } else {
            owner.load(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(),
                    NbtIo.readCompressed(saved, NbtAccounter.unlimitedHeap())));
            world.addNewPlayer(owner);
            fund(owner, FUND);
            check(owner.position().equals(expected) && world.getBlockState(roomMarker).is(Blocks.GOLD_BLOCK),
                    "the separate JVM recovered the exact library and visitor location");
            var focus = ((ChestBlockEntity) overworld.getBlockEntity(FOCUS)).getItem(0);
            ownerKey = (MindscapeIota) HexAPI.instance().findIotaHolder(focus).readIota();
            check(ownerKey.getOwner().equals(OWNER) && ownerKey.getOwnerName().equals("MindscapeOwner"),
                    "the separate JVM recovered the native saved key");
            var menu = openKlein(owner, 1);
            menu.clicked(SLOT, 0, ContainerInput.PICKUP, owner);
            check(ItemStack.matches(menu.getCarried(), stored) && menu.getSlot(SLOT).getItem().isEmpty(),
                    "real native menu withdrew the same component-bearing stack after restart");
            owner.closeContainer();
        }

        var slatePos = BlockPos.containing(expected).offset(0, -1, -7);
        check(world.getBlockEntity(slatePos) instanceof BlockEntitySlate slate && slate.pattern != null
                && slate.pattern.getOrientation() == HexDir.EAST
                && slate.pattern.getSignature().toAnglesString().equals("w".repeat(16)),
                "the original template slate retains its exact eastward pattern");

        var guest = create(overworld, GUEST, "MindscapeGuest");
        guest.setPos(ORIGIN.add(1, 0, 0));
        overworld.addNewPlayer(guest);
        fund(guest, FUND);
        cast(guest, "visit_library", true, ownerKey);
        check(guest.level() == world && guest.position().equals(expected)
                && media(guest) == FUND - MediaConstants.CRYSTAL_UNIT, "actual key grants the paid cross-player visit");
        check(openKlein(guest, 0).getContainer().isEmpty(), "a visitor sees only their own Klein inventory");
        guest.closeContainer();
        cast(guest, "library", true);
        check(guest.level() == overworld && guest.position().equals(ORIGIN.add(1, 0, 0)) && !guest.getAbilities().mayfly,
                "visitor returns to their own original coordinates and flight state");

        long remaining = media(owner);
        cast(owner, "library", true);
        check(owner.level() == overworld && owner.position().equals(ORIGIN) && media(owner) == remaining
                && !owner.getAbilities().mayfly, "free owner return restores exact location and prior flight state");
        cast(owner, "library", true);
        check(owner.level() == world && owner.position().equals(expected) && world.getBlockState(roomMarker).is(Blocks.GOLD_BLOCK)
                && media(owner) == remaining - MediaConstants.CRYSTAL_UNIT, "existing library re-entry charges one crystal without rebuilding");

        LOG.info(restoring ? "HEXKEYS RESTART PASS" : "HEXKEYS CAPTURE PASS");
        Files.writeString(profile.resolve("acceptance-result.txt"), "PASS " + Files.readString(profile.resolve("expected-token.txt")));
    }
}
