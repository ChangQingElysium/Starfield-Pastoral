package com.stardew.craft.gametest;

import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import com.stardew.craft.api.v1.internal.farm.StardewFarmLayoutRegistry;
import com.stardew.craft.communitycenter.data.BundleDataManager;
import com.stardew.craft.communitycenter.data.BundleItemResolver;
import com.stardew.craft.communitycenter.data.RemixedBundles;
import com.stardew.craft.communitycenter.menu.BundleMenu;
import com.stardew.craft.communitycenter.network.BundleClaimRewardPayload;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.FarmSelectionSubmitPayload;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("stardewcraft_joja_membership")
@PrefixGameTestTemplate(false)
public final class RemixedBundleGameTests {
    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void remixedFarm(GameTestHelper helper) {
        verify(helper.getLevel());
        helper.succeed();
    }

    public static void verify(ServerLevel level) {
        var defaults = BundleDataManager.getAllBundles();
        var names = new HashSet<String>();
        for (int seed = 0; seed < 128; seed++) {
            var draw = RemixedBundles.generate(seed, defaults);
            check(draw.size() == defaults.size(), "Changed slot count");
            for (var bundle : draw) {
                int id = bundle.bundleId();
                if (bundle.areaId() == 4 || bundle.areaId() == 6) {
                    check(bundle.equals(BundleDataManager.getBundle(id)), "Changed vault or missing bundle");
                    continue;
                }
                names.add(bundle.internalName());
                check(!BundleClaimRewardPayload.parseRewardString(bundle.rewardString()).isEmpty(), bundle.rewardString());
                check(bundle.requiredCount() > 0 && bundle.requiredCount() <= bundle.totalSlots(), bundle.internalName());
                for (var item : bundle.ingredients()) {
                    check(!BundleItemResolver.displayStack(item).isEmpty(), item.toString());
                    if (item.category() == -5) {
                        check(BundleMenu.isItemTypeMatch(ModItems.DUCK_EGG.get().getDefaultInstance(), item), "Duck egg");
                        check(BundleMenu.isItemTypeMatch(ModItems.DINOSAUR_EGG.get().getDefaultInstance(), item), "Dinosaur egg exception");
                        check(!BundleMenu.isItemTypeMatch(ModItems.MILK.get().getDefaultInstance(), item), "Milk as egg");
                    }
                    if (item.category() == -6) {
                        check(BundleMenu.isItemTypeMatch(ModItems.LARGE_GOAT_MILK.get().getDefaultInstance(), item), "Goat milk");
                    }
                }
                // 1.6.15, game ID zero. The dye alternatives draw from right to left.
                if (seed == 0 && id == 32) {
                    check(bundle.internalName().equals("Dye") && bundle.ingredients().stream()
                            .map(i -> i.sdvId()).toList().equals(java.util.List.of("284","300","268","90","62","337")),
                            "Dye ingredient order");
                    check(RemixedBundles.sprite(bundle).index() == 34, "Dye artwork follows the bundle");
                }
            }
        }
        check(names.size() == 43, "Incomplete remixed pool " + names.size());

        var registry = FarmInstanceRegistry.get(level.getServer());
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID(), other = UUID.randomUUID();
        var mixed = registry.createFarm(owner, "Owner", "Mixed", StardewFarmLayoutRegistry.builtinId(FarmType.STANDARD), Map.of(), true);
        check(registry.addMember(owner, member), "Join");
        var standard = registry.createFarm(other, "Other", "Standard", FarmType.STANDARD);
        check(FarmInstance.load(standard.save()).remixedBundles().isEmpty(), "Standard save changed");
        check(FarmInstance.load(mixed.save()).remixedBundles().equals(mixed.remixedBundles()), "Draw changed on load");
        var data = CommunityCenterSavedData.get(level);
        var farmer = FakePlayerFactory.get(level, new GameProfile(owner, "MixedOwner"));
        var menu = new BundleMenu(1, farmer.getInventory(), 0);
        var first = com.stardew.craft.port.PortJava.getFirst(StardewCommunityCenterVariantRegistry.bundle(owner, 0).ingredients());
        var stack = BundleItemResolver.displayStack(first);
        var reader = FakePlayerFactory.get(level, new GameProfile(member, "MixedReader"));
        com.stardew.craft.communitycenter.state.CCStoryFlags.addFlag(reader, "canReadJunimoText");
        int originalCount = stack.getCount();
        check(!menu.tryDeposit(farmer, 0, 0, stack) && stack.getCount() == originalCount
                && !data.isSlotComplete(member, 0, 0), "Farmhand reading ability leaked to owner");
        com.stardew.craft.communitycenter.state.CCStoryFlags.addFlag(farmer, "canReadJunimoText");
        check(menu.tryDeposit(farmer, 0, 0, stack) && stack.isEmpty(), "Deposit");
        check(!menu.tryDeposit(farmer, 0, 0, BundleItemResolver.displayStack(first)), "Repeated donation");
        check(data.isSlotComplete(member, 0, 0) && !data.isSlotComplete(other, 0, 0), "Farm isolation");
        check(registry.transferFarm(owner, member, "Member"), "Transfer");
        check(data.isSlotComplete(member, 0, 0), "Lost progress on transfer");
        UUID legacy = UUID.randomUUID();
        check(data.markSlotComplete(legacy, 0, 0), "Legacy deposit");
        var migrated = registry.createFarm(legacy, "Legacy", "Legacy", StardewFarmLayoutRegistry.builtinId(FarmType.STANDARD), Map.of(), true);
        check(migrated.remixedBundles().isEmpty() && data.isSlotComplete(legacy, 0, 0), "Lost legacy donation");

        var request = new FarmSelectionSubmitPayload("standard", "Home", false, "Farmer", "Summer", true,
                Map.of(), "", "", "", "", 2, true);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            FarmSelectionSubmitPayload.STREAM_CODEC.encode(buffer, request);
            check(request.equals(FarmSelectionSubmitPayload.STREAM_CODEC.decode(buffer)), "Farm creation packet");
            buffer.readerIndex(0);
            buffer.writerIndex(buffer.writerIndex() - 1);
            check(!FarmSelectionSubmitPayload.STREAM_CODEC.decode(buffer).remixedBundles(), "Legacy creation packet");
        } finally {
            buffer.release();
        }
        for (var bundle : mixed.remixedBundles()) {
            int id = bundle.bundleId();
            check(bundle.equals(StardewCommunityCenterVariantRegistry.bundle(member, id)), "Lost draw " + id);
            check(BundleDataManager.getBundle(id).equals(StardewCommunityCenterVariantRegistry.bundle(other, id)),
                    "Changed other farm " + id);
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
