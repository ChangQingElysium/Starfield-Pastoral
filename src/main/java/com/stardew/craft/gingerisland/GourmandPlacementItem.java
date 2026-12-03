package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.network.GlobalHudMessagePayload;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.item.IStardewItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Creative building handle for the existing cave actor, never a collectible NPC or reward item. */
public final class GourmandPlacementItem extends Item implements IStardewItem {
    private static final String SELECTION = "GourmandSelection";
    private static final String DIMENSION = "GourmandDimension";
    private static final String MESSAGE = "stardewcraft.gourmand_builder.";

    public GourmandPlacementItem(Properties properties) { super(properties); }
    @Override public String getItemTypeKey() { return "stardewcraft.type.building"; }

    @Override public void appendHoverText(ItemStack stack, @javax.annotation.Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack,level,lines,flag);
        lines.add(Component.translatable(MESSAGE+"help"));
        lines.add(Component.translatable(MESSAGE+"move"));
        lines.add(Component.translatable(MESSAGE+"remove"));
        if(data(stack).hasUUID(SELECTION)) lines.add(Component.translatable(MESSAGE+"selected"));
    }

    private static CompoundTag data(ItemStack stack) {
        return PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }

    private static void clear(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{tag.remove(SELECTION);tag.remove(DIMENSION);});
    }

    public static boolean canEdit(Player player,GourmandEntity actor) {
        return player instanceof ServerPlayer server && player.isCreative() && !player.isSpectator()
                && actor.level()==player.level() && IslandContext.canModifyAt(server,actor.blockPosition());
    }

    /** Entity.interact is used because this actor deliberately isn't a LivingEntity. */
    public static InteractionResult interact(GourmandEntity actor,Player player,InteractionHand hand) {
        ItemStack stack=player.getItemInHand(hand);
        if(!(stack.getItem() instanceof GourmandPlacementItem)) return InteractionResult.PASS;
        if(player.level().isClientSide) return InteractionResult.SUCCESS;
        if(!canEdit(player,actor)) return fail(player,"denied");
        if(player.isShiftKeyDown()) {
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{
                tag.putUUID(SELECTION,actor.getUUID());
                tag.putString(DIMENSION,actor.level().dimension().location().toString());
            });
            if (player instanceof ServerPlayer recipient) GlobalHudMessagePayload.sendTo(recipient, Component.translatable(MESSAGE+"selected"));
        } else {
            float yaw=Direction.fromYRot(actor.getYRot()).getClockWise().toYRot();
            actor.moveTo(actor.getX(),actor.getY(),actor.getZ(),yaw,0);
        }
        return InteractionResult.CONSUME;
    }

    public static boolean remove(GourmandEntity actor,Player player) {
        if(!(player.getMainHandItem().getItem() instanceof GourmandPlacementItem) || !canEdit(player,actor)) return false;
        var tag=data(player.getMainHandItem());
        if(tag.hasUUID(SELECTION) && actor.getUUID().equals(tag.getUUID(SELECTION))) clear(player.getMainHandItem());
        actor.discard();
        return true;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(!player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        if(!level.isClientSide) clear(stack);
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Player player=context.getPlayer();
        if(player==null) return InteractionResult.FAIL;
        if(context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer server) || !player.isCreative() || player.isSpectator()) return fail(player,"denied");
        if(context.getClickedFace()!=Direction.UP) return fail(player,"blocked");
        ServerLevel level=server.serverLevel();
        BlockPos clicked=context.getClickedPos();
        if(!level.hasChunkAt(clicked)) return fail(player,"blocked");
        var surface=level.getBlockState(clicked).getCollisionShape(level,clicked);
        if(surface.isEmpty()) return fail(player,"blocked");
        double top=surface.max(Direction.Axis.Y);
        if(top<=0 || top>1) return fail(player,"blocked");
        // The clicked cell is the minimum X/Z corner of a 2x2 footprint, independent of facing.
        Vec3 feet=new Vec3(clicked.getX()+1,clicked.getY()+top,clicked.getZ()+1);
        var stack=context.getItemInHand();var tag=data(stack);
        GourmandEntity actor;
        boolean moving=tag.hasUUID(SELECTION);
        if(moving) {
            if(!level.dimension().location().toString().equals(tag.getString(DIMENSION))
                    || !(level.getEntity(tag.getUUID(SELECTION)) instanceof GourmandEntity selected)
                    || selected.distanceToSqr(player)>64*64) return fail(player,"missing");
            actor=selected;
            if(!canEdit(player,actor)) return fail(player,"denied");
        } else actor=new GourmandEntity(ModEntities.GINGER_GOURMAND.get(),level);
        if(!canPlace(server,actor,feet)) return fail(player,"blocked");
        actor.moveTo(feet.x,feet.y,feet.z,player.getDirection().getOpposite().toYRot(),0);
        if(!moving && !level.addFreshEntity(actor)) return InteractionResult.FAIL;
        clear(stack);
        return InteractionResult.CONSUME;
    }

    /** Loaded-space checks only: no block writes, chunk requests or removal of existing decoration. */
    public static boolean canPlace(ServerPlayer player,GourmandEntity actor,Vec3 feet) {
        ServerLevel level=player.serverLevel();
        if(!player.isCreative() || player.isSpectator() || actor.level()!=level
                || !Double.isFinite(feet.x) || !Double.isFinite(feet.y) || !Double.isFinite(feet.z)) return false;
        AABB box=actor.getDimensions(actor.getPose()).makeBoundingBox(feet);
        AABB checked=box.expandTowards(0,-.126,0);
        if(checked.minY<level.getMinBuildHeight() || checked.maxY>level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(checked)) return false;
        BlockPos min=BlockPos.containing(checked.minX+.00001,checked.minY,checked.minZ+.00001);
        BlockPos max=BlockPos.containing(checked.maxX-.00001,checked.maxY-.00001,checked.maxZ-.00001);
        for(int x=min.getX()>>4;x<=max.getX()>>4;x++)
            for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++) if(!level.hasChunk(x,z)) return false;
        for(BlockPos p:BlockPos.betweenClosed(min,max))
            if(!IslandContext.canModifyAt(player,p) || !level.getFluidState(p).isEmpty()) return false;
        if(!level.noCollision(actor,box)) return false;
        // A two-pixel mat or slab is valid; a single floating support beneath one corner isn't.
        for(double x:new double[]{box.minX+.2,box.maxX-.2})
            for(double z:new double[]{box.minZ+.2,box.maxZ-.2}) {
                AABB foot=new AABB(x-.05,feet.y-.126,z-.05,x+.05,feet.y,z+.05);
                if(!level.getBlockCollisions(actor,foot).iterator().hasNext()) return false;
            }
        return true;
    }

    private static InteractionResult fail(Player player,String key) {
        if (player instanceof ServerPlayer recipient) GlobalHudMessagePayload.sendTo(recipient, Component.translatable(MESSAGE+key));
        return InteractionResult.FAIL;
    }
}
