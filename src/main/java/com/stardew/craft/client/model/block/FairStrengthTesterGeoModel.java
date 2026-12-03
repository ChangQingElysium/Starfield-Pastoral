package com.stardew.craft.client.model.block;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.FairStrengthTesterBlockEntity;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

public class FairStrengthTesterGeoModel extends BlockbenchModel<FairStrengthTesterBlockEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "geo/block/festival/fair_strength_tester.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/block/festival/fair_strength_tester.png");

    @Override
    public void pose(FairStrengthTesterBlockEntity machine, com.stardew.craft.client.npcnative.NativeNpcPose pose, float partialTick) {
        if (machine.getLevel() == null) return;
        double tick = machine.getLevel().getGameTime() + (double)partialTick;
        pose.addPosition("slider", 0, machine.sliderHeight(tick), 0);
        if (machine.showTiming(tick)) pose.addPosition("timing_mark", 0, .32 * machine.timingPower(tick), 0);
        else pose.setScale("timing_mark", 0, 0, 0);
    }

    @Override
    public ResourceLocation getModelResource(FairStrengthTesterBlockEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FairStrengthTesterBlockEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FairStrengthTesterBlockEntity animatable) {
        return null;
    }
}
