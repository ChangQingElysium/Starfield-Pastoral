package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;

/** A clip that lands several strikes: one trail per strike, all on the clip's clock. */
final class MultiTrail implements BladeTrail {
    /** Indexed like the clip's strikes; null where a strike leaves no trail or was skipped. */
    private final List<@Nullable BladeTrail> trails = new ArrayList<>();

    /** {@code first}: strikes before it are drawn by another swing and are left out here. */
    MultiTrail(BladeMotion.Clip clip, int first, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors,
            boolean mirror) {
        for (int i = 0; i < clip.strikes().size(); i++) {
            BladeMotion.Clip strike = clip.strike(clip.strikes().get(i));
            trails.add(i < first ? null : single(strike, itemAt, anchors, mirror));
        }
    }

    /** The trail for a clip of one cut, or null when it leaves none. */
    @Nullable
    static BladeTrail single(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors,
            boolean mirror) {
        if (clip.slash() == null || clip.slash().breath()) return null;
        if (clip.slash().starneedle()) return new StarNeedleTrail(clip, itemAt, anchors, mirror);
        if (clip.slash().starline()) return new StarlineSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().seamneedle()) return new SeamNeedleTrail(clip, itemAt, anchors, mirror);
        if (clip.slash().seam()) return new SeamSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().needle()) return new NeedleTrail(clip, itemAt, anchors, mirror);
        if (clip.slash().bite()) return new ShivNeedleTrail(clip, itemAt, anchors, mirror);
        if (clip.slash().claw()) return new ClawSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().steel()) return new SteelSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().bone()) return new BoneSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().fang()) return new FangSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().frost()) return new FrostSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().galaxy()) return new GalaxySlash(clip, itemAt, anchors, mirror);
        if (clip.slash().wave()) return new WaveSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().leaf()) return new LeafSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().holy()) return new HolySlash(clip, itemAt, anchors, mirror);
        if (clip.slash().templar()) return new TemplarSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().obsidian()) return new ObsidianSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().ossified()) return new OssifiedSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().dark()) return new DarkSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().forge()) return new ForgeSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().crystal()) return new CrystalSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().venom()) return new VenomSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().rust()) return new RustSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().smallsword()) return new SmallswordSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().timber()) return new TimberSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().plunder()) return new PlunderSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().filigree()) return new FiligreeSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().wane()) return new WaneSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().forged()) return new ForgedSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().rainbow()) return new RainbowSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().bonesaw()) return new BoneSawSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().folded()) return new FoldSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().chitin()) return new ChitinSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().temper()) return new TemperSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().rune()) return new RuneSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().coldiron()) return new ColdIronSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().wind()) return new WindSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().purse()) return new PurseSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().eclipse()) return new EclipseSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().copper()) return new CopperSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().tine()) return new TineNeedleTrail(clip, itemAt, anchors, mirror);
        if (clip.slash().dew()) return new DewNeedleTrail(clip, itemAt, anchors, mirror);
        if (clip.slash().crescent()) return new MoonSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().rake()) return new RakeSlash(clip, itemAt, anchors, mirror);
        if (clip.slash().infinity()) return new InfinitySlash(clip, itemAt, anchors, mirror);
        if (clip.slash().torn()) return new TearSlash(clip, itemAt, anchors, mirror);
        return new PixelSlash(clip, itemAt, anchors, mirror);
    }

    @Override
    public void renderGlow(PoseStack pose, MultiBufferSource buffers, float t) {
        for (BladeTrail trail : trails) if (trail != null) trail.renderGlow(pose, buffers, t);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, float t) {
        for (BladeTrail trail : trails) if (trail != null) trail.render(pose, buffers, t);
    }

    @Override
    public float endTime() {
        float end = 0;
        for (BladeTrail trail : trails) if (trail != null) end = Math.max(end, trail.endTime());
        return end;
    }

    @Override
    public Vector2f screenDirection() {
        return screenDirection(0);
    }

    /** Direction strike {@code i} crossed the screen. */
    Vector2f screenDirection(int i) {
        BladeTrail trail = i >= 0 && i < trails.size() ? trails.get(i) : null;
        return trail == null ? new Vector2f(-0.8f, -0.6f) : trail.screenDirection();
    }

    @Override
    public void close() {
        for (BladeTrail trail : trails) if (trail != null) trail.close();
    }
}
