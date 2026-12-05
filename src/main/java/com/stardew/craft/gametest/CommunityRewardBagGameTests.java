package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.api.v1.communitycenter.StardewCommunityCenterActions;
import com.stardew.craft.communitycenter.block.CommunityRewardsChestBlock;
import com.stardew.craft.communitycenter.data.BundleDefinition;
import com.stardew.craft.communitycenter.data.BundleDataManager;
import com.stardew.craft.communitycenter.menu.BundleRewardMenu;
import com.stardew.craft.communitycenter.menu.BundleMenu;
import com.stardew.craft.communitycenter.data.BundleItemResolver;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.communitycenter.reward.MissedRewardsService;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_cc_rewards")
@PrefixGameTestTemplate(false)
public final class CommunityRewardBagGameTests {
    private CommunityRewardBagGameTests() {}
    private static FakePlayer player(GameTestHelper h,BlockPos pos) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"CC rewards test"));
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.north(4)));return p;
    }
    private static BundleDefinition stackReward() {
        return BundleDataManager.getAllBundles().stream().filter(d->d.areaId()<=5
                && com.stardew.craft.communitycenter.network.BundleClaimRewardPayload.parseRewardString(d.rewardString()).getCount()>=4).findFirst().orElseThrow();
    }
    private static void grant(GameTestHelper h,UUID owner,BundleDefinition def,boolean complete) {
        var data=CommunityCenterSavedData.get(h.getLevel());data.getSlots(owner,def.bundleId());data.setRewardAvailable(owner,def.bundleId(),true);
        if(complete)data.markAreaComplete(owner,def.areaId());
    }
    private static int count(FakePlayer p,ItemStack example) {
        int total=0;for(var stack:p.getInventory().items)if(ItemStack.isSameItemSameTags(stack,example))total+=stack.getCount();return total;
    }
    private static int bagDrops(GameTestHelper h,BlockPos pos) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(6)).stream().filter(e->e.getItem().is(ModItems.COMMUNITY_REWARDS_CHEST.get())).mapToInt(e->e.getItem().getCount()).sum();
    }
    @GameTest(templateNamespace="stardewcraft_cc_rewards", template="ring_utilities", timeoutTicks=100)
    public static void ordinaryBundleIngredientsAndRewardsResolve(GameTestHelper h) {
        int count = 0;
        for (var bundle : BundleDataManager.getAllBundles()) {
            if (bundle.areaId() >= 6) continue;
            count++;
            for (var ingredient : bundle.ingredients()) {
                if (ingredient.isMoneyIngredient()) continue;
                var stack = BundleItemResolver.resolveItemStack(ingredient.itemId());
                h.assertTrue(!stack.isEmpty(), bundle.internalName() + " missing ingredient " + ingredient.sdvId());
                QualityHelper.setQuality(stack, ingredient.quality());
                h.assertTrue(BundleMenu.isItemTypeMatch(stack, ingredient), "Displayed ingredient cannot be donated");
            }
            h.assertTrue(!com.stardew.craft.communitycenter.network.BundleClaimRewardPayload
                    .parseRewardString(bundle.rewardString()).isEmpty(), bundle.internalName() + " missing reward");
        }
        h.assertTrue(count == 30, "Expected all six ordinary rooms");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_cc_rewards", template="ring_utilities", timeoutTicks=100)
    public static void completeOneOrdinaryBundleAndClaimOnce(GameTestHelper h) {
        var farmer = player(h, h.absolutePos(new BlockPos(2, 1, 2)));
        CCStoryFlags.addFlag(farmer, CCStoryFlags.CAN_READ_JUNIMO);
        var spring = BundleDataManager.getBundle(0);
        var menu = new BundleMenu(1, farmer.getInventory(), spring.areaId());
        farmer.containerMenu = menu;
        for (int i = 0; i < spring.ingredients().size(); i++) {
            var ingredient = spring.ingredients().get(i);
            menu.setCarried(BundleItemResolver.resolveItemStack(ingredient.itemId()).copyWithCount(ingredient.stack()));
            var result = StardewCommunityCenterActions.deposit(farmer, spring.bundleId(), i);
            h.assertTrue(result == StardewCommunityCenterActions.Result.SUCCESS && menu.getCarried().isEmpty(),
                    "Spring crops rejected slot " + i);
        }
        var reward = MissedRewardsService.rewardStack(farmer, spring);
        h.assertTrue(!reward.isEmpty(), "Completed spring crops did not expose its reward");
        h.assertTrue(StardewCommunityCenterActions.claimReward(farmer, spring.bundleId()) == StardewCommunityCenterActions.Result.SUCCESS,
                "Could not claim ordinary bundle reward");
        h.assertTrue(count(farmer, reward) == reward.getCount(), "Ordinary reward stack size changed");
        h.assertTrue(StardewCommunityCenterActions.claimReward(farmer, spring.bundleId()) != StardewCommunityCenterActions.Result.SUCCESS,
                "Second reward claim succeeded");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_cc_rewards", template="ring_utilities", timeoutTicks=100)
    public static void partialDonationsKeepBothQualitiesWhenReturned(GameTestHelper h) {
        var farmer = player(h, h.absolutePos(new BlockPos(3, 1, 3)));
        var bundle = BundleDataManager.getBundle(3); // Quality crops, five gold parsnips.
        var ingredient = com.stardew.craft.port.PortJava.getFirst(bundle.ingredients());
        var menu = new BundleMenu(1, farmer.getInventory(), bundle.areaId());
        ItemStack gold = BundleItemResolver.resolveItemStack(ingredient.itemId()).copyWithCount(2);
        ItemStack iridium = gold.copyWithCount(3);
        QualityHelper.setQuality(gold, QualityHelper.GOLD);
        QualityHelper.setQuality(iridium, QualityHelper.IRIDIUM);
        farmer.getInventory().setItem(0, iridium.copy());
        menu.setCarried(gold.copy());
        h.assertTrue(!menu.handlePartialDeposit(farmer, 3, 0, 2, menu.getCarried())
                && menu.getCarried().getCount() == 2 && !menu.hasPartialDonation(), "Unreadable note took a partial stack");
        CCStoryFlags.addFlag(farmer, CCStoryFlags.CAN_READ_JUNIMO);
        h.assertTrue(menu.handlePartialDeposit(farmer, 3, 0, 2, menu.getCarried()), "First donation rejected");
        menu.setCarried(farmer.getInventory().removeItem(0, 1));
        h.assertTrue(menu.handlePartialDeposit(farmer, 3, 0, 1, menu.getCarried()), "Second quality rejected");
        menu.retrieveOneFromPartial(farmer, 3);
        h.assertTrue(menu.getCarried().getCount() == 1 && ItemStack.isSameItemSameTags(menu.getCarried(), gold),
                "Right click should return one gold parsnip");
        farmer.getInventory().add(menu.getCarried());
        menu.setCarried(ItemStack.EMPTY);
        menu.returnAllPartials(farmer, true);
        h.assertTrue(menu.getCarried().getCount() == 1 && ItemStack.isSameItemSameTags(menu.getCarried(), gold),
                "Clicking the partial slot should return its first component to the hand");
        h.assertTrue(count(farmer, iridium) == 3 && count(farmer, gold) == 1 && !menu.hasPartialDonation(),
                "Returning the remainder lost a quality component");
        farmer.getInventory().add(menu.getCarried());
        menu.setCarried(farmer.getInventory().removeItem(0, 3));
        h.assertTrue(menu.handlePartialDeposit(farmer, 3, 0, 3, menu.getCarried()), "Retry rejected");
        int slot = farmer.getInventory().findSlotMatchingItem(gold);
        menu.setCarried(farmer.getInventory().removeItem(slot, 2));
        h.assertTrue(menu.handlePartialDeposit(farmer, 3, 0, 2, menu.getCarried()), "Final deposit rejected");
        h.assertTrue(!menu.hasPartialDonation() && CommunityCenterSavedData.get(h.getLevel()).isSlotComplete(farmer.getUUID(), 3, 0),
                "Mixed quality deposit did not complete the ingredient");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void allCompletedAreasFitAndOrdinaryEntryUsesSavedRemainder(GameTestHelper h) {
        var p=player(h,h.absolutePos(new BlockPos(8,1,8)));int expected=0;
        for(var def:BundleDataManager.getAllBundles())if(def.areaId()>=0&&def.areaId()<=5) {
            grant(h,p.getUUID(),def,true);if(!MissedRewardsService.rewardStack(p,def).isEmpty())expected++;
        }
        var all=new BundleRewardMenu(1,p.getInventory(),-1);int shown=0;
        for(int i=0;i<all.getRewardSlotCount();i++)if(all.getSlot(i).hasItem())shown++;
        h.assertTrue(expected>9&&expected<=54&&shown==expected,"Missed rewards truncated completed areas");
        var q=player(h,p.blockPosition());var def=stackReward();grant(h,q.getUUID(),def,true);
        com.stardew.craft.player.PlayerDataManager.getPlayerData(q).addMailFlag(
                com.stardew.craft.communitycenter.state.CCStoryFlags.CAN_READ_JUNIMO);
        var original=MissedRewardsService.rewardStack(q,def);var data=CommunityCenterSavedData.get(h.getLevel());
        data.storeRewardRemainder(q.getUUID(),def.bundleId(),original.copyWithCount(2),h.getLevel().registryAccess());
        q.containerMenu=new com.stardew.craft.communitycenter.menu.BundleMenu(2,q.getInventory(),def.areaId(),true);
        var rejected=com.stardew.craft.api.v1.communitycenter.StardewCommunityCenterActions.claimReward(q,def.bundleId());
        h.assertTrue(rejected!=com.stardew.craft.api.v1.communitycenter.StardewCommunityCenterActions.Result.SUCCESS&&count(q,original)==0,"Read-only journal claimed rewards");
        q.containerMenu=new com.stardew.craft.communitycenter.menu.BundleMenu(3,q.getInventory(),def.areaId());
        var result=com.stardew.craft.api.v1.communitycenter.StardewCommunityCenterActions.claimReward(q,def.bundleId());
        h.assertTrue(result==com.stardew.craft.api.v1.communitycenter.StardewCommunityCenterActions.Result.SUCCESS&&count(q,original)==2,"Legacy claim regenerated full reward");
        h.assertTrue(!data.isRewardAvailable(q.getUUID(),def.bundleId()),"Legacy claim left missed reward available");h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void partialPickupCloseReloadAndReopenConserveRewards(GameTestHelper h) {
        var p=player(h,h.absolutePos(new BlockPos(8,1,8)));var def=stackReward();grant(h,p.getUUID(),def,true);
        var original=MissedRewardsService.rewardStack(p,def);int n=original.getCount();var data=CommunityCenterSavedData.get(h.getLevel());
        var menu=new BundleRewardMenu(1,p.getInventory(),def.areaId());
        h.assertTrue(menu.getRows()==1,"Ordinary area rewards layout changed");menu.clicked(0,1,ClickType.PICKUP,p);
        int left=menu.getSlot(0).getItem().getCount();h.assertTrue(left==n/2&&menu.getCarried().getCount()==n-left,"Right click did not split reward");
        menu.removed(p);h.assertTrue(data.isRewardAvailable(p.getUUID(),def.bundleId()),"Partial claim marked fully claimed");
        var reloaded=CommunityCenterSavedData.load(data.save(new CompoundTag()),h.getLevel().registryAccess());
        h.assertTrue(reloaded.remainingReward(p.getUUID(),def.bundleId(),h.getLevel().registryAccess()).getCount()==left,"Reload lost remainder");
        var next=new BundleRewardMenu(2,p.getInventory(),-1);h.assertTrue(next.getSlot(0).getItem().getCount()==left,"Reopen regenerated full reward");
        next.quickMoveStack(p,0);next.removed(p);h.assertTrue(count(p,original)==n,"Reward duplicated or lost across split/close/shift");
        h.assertTrue(!data.isRewardAvailable(p.getUUID(),def.bundleId())&&new BundleRewardMenu(3,p.getInventory(),-1).getSlot(0).getItem().isEmpty(),"Claimed reward reappeared");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_rewards", template="ring_utilities")
    public static void sharedFarmClaimsConserveOneRewardAcrossOpenMenus(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(8, 1, 8));
        var owner = player(h, pos);
        var member = player(h, pos);
        var outsider = player(h, pos);
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(h.getLevel().getServer());
        farms.createFarm(owner.getUUID(), "Owner", "Reward farm", com.stardew.craft.farm.FarmType.STANDARD);
        farms.createFarm(outsider.getUUID(), "Neighbor", "Other farm", com.stardew.craft.farm.FarmType.STANDARD);
        h.assertTrue(farms.addMember(owner.getUUID(), member.getUUID()), "Missing test farm member");

        var def = stackReward();
        var data = CommunityCenterSavedData.get(h.getLevel());
        grant(h, owner.getUUID(), def, true);
        grant(h, outsider.getUUID(), def, true);
        var whole = MissedRewardsService.rewardStack(owner, def);
        var front = new BundleRewardMenu(1, owner.getInventory(), def.areaId());
        var bag = new BundleRewardMenu(2, member.getInventory(), -1);
        var stale = new BundleRewardMenu(3, member.getInventory(), def.areaId());
        var neighbor = new BundleRewardMenu(4, outsider.getInventory(), -1);
        front.clicked(0, 1, ClickType.PICKUP, owner);
        int split = whole.getCount() / 2;
        stale.removed(member);
        h.assertTrue(data.remainingReward(member.getUUID(), def.bundleId(), member.level().registryAccess()).getCount() == split,
                "Closing another open page restored the original quantity");
        bag.quickMoveStack(member, 0);
        h.assertTrue(count(member, whole) == split, "Same-tick shift-click collected a stale quantity");
        front.clicked(0, 0, ClickType.PICKUP, owner);
        h.assertTrue(front.getCarried().getCount() + count(member, whole) == whole.getCount()
                && !front.getSlot(0).hasItem(), "Farm received more than its single reward");
        neighbor.quickMoveStack(outsider, 0);
        h.assertTrue(count(outsider, whole) == whole.getCount(), "First farm changed its neighbor's reward");

        grant(h, owner.getUUID(), def, true);
        var departing = new BundleRewardMenu(5, member.getInventory(), -1);
        var otherViewer = new BundleRewardMenu(6, owner.getInventory(), def.areaId());
        h.assertTrue(farms.removeMember(owner.getUUID(), member.getUUID()), "Test member could not leave");
        h.assertTrue(!departing.stillValid(member) && departing.quickMoveStack(member, 0).isEmpty(),
                "Departed member still collected from the previous farm");
        owner.containerMenu = new BundleMenu(7, owner.getInventory(), def.areaId());
        h.assertTrue(StardewCommunityCenterActions.claimReward(owner, def.bundleId()) != StardewCommunityCenterActions.Result.SUCCESS,
                "Unreadable note issued a reward");
        CCStoryFlags.addFlag(owner, CCStoryFlags.CAN_READ_JUNIMO);
        h.assertTrue(StardewCommunityCenterActions.claimReward(owner, def.bundleId()) == StardewCommunityCenterActions.Result.SUCCESS,
                "Direct claim failed");
        otherViewer.broadcastChanges();
        h.assertTrue(!otherViewer.getSlot(0).hasItem(), "Open menu kept a directly claimed reward");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void fullInventoryAndPartialShiftKeepRemainingInBag(GameTestHelper h) {
        var p=player(h,h.absolutePos(new BlockPos(8,1,8)));var def=stackReward();grant(h,p.getUUID(),def,true);
        var original=MissedRewardsService.rewardStack(p,def);int n=original.getCount();
        for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        var menu=new BundleRewardMenu(1,p.getInventory(),-1);h.assertTrue(menu.quickMoveStack(p,0).isEmpty()&&menu.getSlot(0).getItem().getCount()==n,"Full inventory lost reward");
        p.getInventory().setItem(8,original.copyWithCount(original.getMaxStackSize()-2));
        menu.quickMoveStack(p,0);h.assertTrue(menu.getSlot(0).getItem().getCount()==n-2,"Partial shift did not preserve remainder");menu.removed(p);
        var reopened=new BundleRewardMenu(2,p.getInventory(),-1);h.assertTrue(reopened.getSlot(0).getItem().getCount()==n-2,"Partial shift reset on reopen");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(p.blockPosition()).inflate(5)).isEmpty(),"Full inventory spilled reward to ground");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void completedAreasOnlyTakeOnlyAndOwnerIsolation(GameTestHelper h) {
        var p=player(h,h.absolutePos(new BlockPos(8,1,8)));var def=stackReward();grant(h,p.getUUID(),def,false);
        h.assertTrue(MissedRewardsService.available(p).isEmpty(),"Incomplete area leaked into missed rewards");
        CommunityCenterSavedData.get(h.getLevel()).markAreaComplete(p.getUUID(),def.areaId());
        var menu=new BundleRewardMenu(1,p.getInventory(),-1);h.assertTrue(menu.getRows()==6&&menu.getRewardSlotCount()==54,"Missed rewards uses truncated area layout");
        h.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)),"Player can store arbitrary items");
        p.getInventory().setItem(9,new ItemStack(Items.DIAMOND,2));h.assertTrue(menu.quickMoveStack(p,54).isEmpty()&&p.getInventory().getItem(9).getCount()==2,"Inventory shifted into reward slots");
        var other=player(h,p.blockPosition());h.assertTrue(MissedRewardsService.available(other).isEmpty()&&new BundleRewardMenu(2,other.getInventory(),-1).getSlot(0).getItem().isEmpty(),"Another owner sees rewards");
        h.assertTrue(!menu.atAnchor(h.absolutePos(new BlockPos(8,1,8))).stillValid(p),"Missing anchor kept menu valid");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void fourFacingsPlacementMiningAndSupportDrops(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(8,1,8));var level=h.getLevel();level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            var p=player(h,pos);p.setYRot(facing.getOpposite().toYRot());var stack=new ItemStack(ModItems.COMMUNITY_REWARDS_CHEST.get(),2);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0,.5,0),Direction.UP,pos.below(),false);
            var result=p.gameMode.useItemOn(p,level,stack,InteractionHand.MAIN_HAND,hit);var state=level.getBlockState(pos);
            h.assertTrue(result.consumesAction()&&stack.getCount()==1&&state.getValue(CommunityRewardsChestBlock.FACING)==facing,"Placement/facing failed");
            var closed=state.getCollisionShape(level,pos).bounds();var open=state.setValue(CommunityRewardsChestBlock.OPEN,true).getShape(level,pos).bounds();
            h.assertTrue(open.minX>=0&&open.minZ>=0&&open.maxX<=1&&open.maxZ<=1&&open.maxY<=1,"Open bag exceeds cell");
            h.assertTrue(closed.equals(state.setValue(CommunityRewardsChestBlock.OPEN,true).getCollisionShape(level,pos).bounds()),"Flap changed body collision");
            level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(6)).forEach(ItemEntity::discard);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            h.assertTrue(state.getDestroyProgress(p,level,pos)>0&&p.hasCorrectToolForDrops(state),"Cannot recover bag by hand");p.gameMode.destroyBlock(pos);
            h.assertTrue(bagDrops(h,pos)==1,"Survival did not drop one bag");
        }
        level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(6)).forEach(ItemEntity::discard);
        level.setBlock(pos,ModBlocks.COMMUNITY_REWARDS_CHEST.get().defaultBlockState(),3);level.destroyBlock(pos.below(),false);
        h.assertTrue(level.isEmptyBlock(pos)&&bagDrops(h,pos)==1,"Support removal lost bag");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void sceneAppearanceUsesEmptyCandidatesAndClaimsDisappear(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,1,8));var origin=root.subtract(com.stardew.craft.port.PortJava.getFirst(MissedRewardsService.OFFSETS));var owner=UUID.randomUUID();var def=stackReward();grant(h,owner,def,true);
        for(var offset:MissedRewardsService.OFFSETS)level.setBlock(origin.offset(offset).below(),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(root,Blocks.CHEST.defaultBlockState(),3);var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(root);chest.setItem(0,new ItemStack(Items.DIAMOND,3));
        MissedRewardsService.ensure(level,owner,origin);var fallback=origin.offset(MissedRewardsService.OFFSETS.get(1));
        h.assertTrue(level.getBlockEntity(root)==chest&&chest.getItem(0).getCount()==3,"Scene placement replaced player container");
        var state=level.getBlockState(fallback);h.assertTrue(state.is(ModBlocks.COMMUNITY_REWARDS_CHEST.get())&&state.getValue(CommunityRewardsChestBlock.SCENE),"Missing fallback scene bag");
        h.assertTrue(state.getDestroyProgress(player(h,root),level,fallback)==0,"Scene reward anchor mineable in survival");
        MissedRewardsService.ensure(level,owner,origin);h.assertTrue(level.isEmptyBlock(origin.offset(MissedRewardsService.OFFSETS.get(2))),"Duplicate scene bag");
        level.removeBlock(fallback.below(),false);
        h.assertTrue(level.isEmptyBlock(fallback)&&bagDrops(h,root)==0&&CommunityCenterSavedData.get(level).isRewardAvailable(owner,def.bundleId()),"Scene bag floated or lost rewards after support removal");
        MissedRewardsService.ensure(level,owner,origin);var third=origin.offset(MissedRewardsService.OFFSETS.get(2));
        h.assertTrue(level.getBlockState(third).is(ModBlocks.COMMUNITY_REWARDS_CHEST.get()),"Scene bag did not move to a supported empty candidate");
        CommunityCenterSavedData.get(level).setRewardAvailable(owner,def.bundleId(),false);MissedRewardsService.ensure(level,owner,origin);
        h.assertTrue(level.isEmptyBlock(third),"Claimed fallback bag remained");
        h.assertTrue(level.isEmptyBlock(fallback)&&bagDrops(h,root)==0,"Claimed scene bag leaves item/solid block");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_rewards",template="ring_utilities",timeoutTicks=100)
    public static void waterCannotWashAwayOrEnterBag(GameTestHelper h) {
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(8,1,8));
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);level.setBlock(pos,ModBlocks.COMMUNITY_REWARDS_CHEST.get().defaultBlockState(),3);
        var source=pos.north();level.setBlock(source.below(),Blocks.STONE.defaultBlockState(),3);
        for(Direction d:new Direction[]{Direction.NORTH,Direction.EAST,Direction.WEST})level.setBlock(source.relative(d),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(source,Blocks.WATER.defaultBlockState(),3);level.scheduleTick(source,Fluids.WATER,1);
        h.runAfterDelay(25,()->{h.assertTrue(level.getBlockState(pos).is(ModBlocks.COMMUNITY_REWARDS_CHEST.get())&&level.getFluidState(pos).isEmpty()&&bagDrops(h,pos)==0,"Water replaced or broke bag");h.succeed();});
    }
}
