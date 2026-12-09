package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Vector2f;

/** What a first-person cut leaves on screen, drawn in hand-camera space against its clip time. */
interface BladeTrail {
    /** Soft light under the pixels. */
    void renderGlow(PoseStack pose, MultiBufferSource buffers, float t);

    void render(PoseStack pose, MultiBufferSource buffers, float t);

    /** Longest it can still show anything, in clip milliseconds. */
    float endTime();

    /** Direction the cut crossed the screen, x right and y up. */
    Vector2f screenDirection();

    void close();
}
