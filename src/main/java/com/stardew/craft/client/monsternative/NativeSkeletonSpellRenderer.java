package com.stardew.craft.client.monsternative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.projectile.SkeletonSpellEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Both spells leave four fading traces with the profile of their actual three-dimensional core. */
public final class NativeSkeletonSpellRenderer extends EntityRenderer<SkeletonSpellEntity> {
    private static final ResourceLocation FROST = texture("skeleton_frost_spell");
    private static final ResourceLocation FLAME = texture("skeleton_flame_spell");

    public NativeSkeletonSpellRenderer(EntityRendererProvider.Context context) { super(context); }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/entity/monster_native/" + name + ".png");
    }

    @Override public ResourceLocation getTextureLocation(SkeletonSpellEntity spell) {
        return spell.frost() ? FROST : FLAME;
    }

    @Override public void render(SkeletonSpellEntity spell, float yaw, float partial, PoseStack stack,
                                MultiBufferSource buffers, int light) {
        var origin = spell.getPosition(partial);
        var tail = spell.tail();
        for (int i = tail.size() - 1; i >= 0; i--) {
            var next = i == 0 ? spell.position() : tail.get(i - 1);
            var offset = tail.get(i).lerp(next, partial).subtract(origin);
            if (offset.lengthSqr() > .007) {
                draw(spell, partial, stack, buffers, offset, .76F - .13F * i, .48F - .09F * i);
            }
        }
        draw(spell, partial, stack, buffers, Vec3.ZERO, 1, 1);
        super.render(spell, yaw, partial, stack, buffers, light);
    }

    private static void draw(SkeletonSpellEntity spell, float partial, PoseStack stack, MultiBufferSource buffers,
                             Vec3 offset, float size, float alpha) {
        var velocity = spell.getDeltaMovement();
        stack.pushPose();
        stack.translate(offset.x, offset.y + spell.getBbHeight() / 2, offset.z);
        stack.mulPose(Axis.YP.rotation((float) Math.atan2(-velocity.x, -velocity.z)));
        if (spell.frost()) stack.mulPose(Axis.ZP.rotationDegrees((spell.tickCount + partial) * 33.75F));
        stack.scale(size / 16, size / 16, size / 16);
        NativeSkeletonRenderer.drawSpell(stack, buffers, spell.frost(), alpha);
        stack.popPose();
    }
}
