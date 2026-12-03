package com.stardew.craft.client.render;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import com.stardew.craft.port.PortVertex;
/** Continuous sewn panels fitted to the player's hips, thighs and articulated knees. */
final class SkirtModel {
    private record Mesh(float[][] vertices, int[][] quads, float[][] uv, int[] joints) {}
    private final Mesh mesh;
    private final Vector3f[] posed;
    private final Vector3f left = new Vector3f(), right = new Vector3f();
    private final Vector3f normal = new Vector3f(), edge = new Vector3f();
    private final Matrix4f body = new Matrix4f(), leftHip = new Matrix4f(), rightHip = new Matrix4f();
    private final Matrix4f leftKnee = new Matrix4f(), rightKnee = new Matrix4f();

    SkirtModel(String pattern) {
        mesh = readMesh(pattern);
        posed = new Vector3f[mesh.vertices.length];
        for (int i = 0; i < posed.length; i++) posed[i] = new Vector3f();
    }

    private static Mesh readMesh(String pattern) {
        var path = "/assets/stardewcraft/native_models/entity/player/" + pattern + ".json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(SkirtModel.class.getResourceAsStream(path)),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Mesh.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read skirt mesh", e);
        }
    }

    private static Matrix4f transform(Matrix4f matrix, ModelPart part) {
        return matrix.translate(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot)
                .scale(part.xScale, part.yScale, part.zScale);
    }

    private static void leg(ModelPart part, float restX, Matrix4f hip, Matrix4f knee) {
        transform(hip.identity(), part);
        knee.set(hip);
        hip.translate(-restX, -12, 0);
        if (part.hasChild("bend")) {
            transform(knee, part.getChild("bend")).translate(-restX, -18, 0);
        } else {
            knee.set(hip);
        }
    }

    private void poseTrouserVertex(Vector3f out, int joint, float x, float y, float z) {
        if (joint == 0) {
            body.transformPosition(out.set(x, y, z)).mul(1 / 16F);
            return;
        }
        Matrix4f hip = joint > 0 ? leftHip : rightHip;
        Matrix4f knee = joint > 0 ? leftKnee : rightKnee;
        float flex = com.stardew.craft.port.PortJava.clamp((y - 17F) / 2F, 0F, 1F);
        hip.transformPosition(out.set(x, y, z));
        out.lerp(knee.transformPosition(edge.set(x, y, z)), flex * flex * (3 - 2 * flex)).mul(1 / 16F);
    }

    void render(PlayerModel<?> model, PoseStack.Pose pose, VertexConsumer out, int color, int light, float length) {
        transform(body.identity(), model.body);
        leg(model.leftLeg, 1.9F, leftHip, leftKnee);
        leg(model.rightLeg, -1.9F, rightHip, rightKnee);
        // On the shorter dress the waist stays on the torso and the folded hem follows the shin as one band.
        float kneeStart = length < 1F ? 16F : 18F;
        float kneeSpan = length < 1F ? 4F : 5F;
        float waist = length < 1F ? 12F : 10F;
        for (int i = 0; i < posed.length; i++) {
            var point = mesh.vertices[i];
            float x = point[0], y = point[1], z = point[2];
            if (mesh.joints != null) {
                poseTrouserVertex(posed[i], mesh.joints[i], x, y, z);
                continue;
            }
            y = 10F + (y - 10F) * length;
            leftHip.transformPosition(left.set(x, y, z));
            rightHip.transformPosition(right.set(x, y, z));
            if (y > kneeStart) {
                float flex = Math.min(1, (y - kneeStart) / kneeSpan);
                flex = flex * flex * (3 - 2 * flex) * (z < 0 ? .55F : .95F);
                left.lerp(leftKnee.transformPosition(edge.set(x,y,z)), flex);
                right.lerp(rightKnee.transformPosition(edge.set(x,y,z)), flex);
            }
            float weight = com.stardew.craft.port.PortJava.clamp((x + 2) / 4, 0, 1);
            // At the centre seam the front panel clears the leading knee and the back clears the trailing knee.
            if (x == 0) weight = z < 0 ? (left.z < right.z ? 1 : 0) : (left.z > right.z ? 1 : 0);
            body.transformPosition(posed[i].set(x, y, z));
            posed[i].lerp(right.lerp(left, weight), com.stardew.craft.port.PortJava.clamp((y - waist) / 2, 0, 1)).mul(1 / 16F);
        }
        for (int i = 0; i < mesh.quads.length; i++) {
            int[] face = mesh.quads[i];
            var uv = mesh.uv[i];
            normal.set(posed[face[1]]).sub(posed[face[0]])
                    .cross(edge.set(posed[face[3]]).sub(posed[face[0]])).normalize();
            for (int k = 0; k < face.length; k++) {
                var p = posed[face[k]];
                PortVertex.of(out).addVertex(pose.pose(), p.x, p.y, p.z).setColor(color).setUv(uv[2*k], uv[2*k+1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normal.x, normal.y, normal.z).endVertex();
            }
        }
    }
}
