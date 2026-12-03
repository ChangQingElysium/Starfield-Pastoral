package com.stardew.craft.client.model;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.tree.TreeMoss;
import com.stardew.craft.tree.WildTrees;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Mossy logs and roots sample a continuous cutout material. */
final class TreeMossModels {
    private static final ModelProperty<Integer> POSITION = new ModelProperty<>();
    private static final ChunkRenderTypeSet MOSS_PASS = ChunkRenderTypeSet.of(RenderType.cutoutMipped());
    private final TextureAtlasSprite bark;
    private final Map<Key,BakedQuad> painted = Collections.synchronizedMap(new LinkedHashMap<>(128, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key,BakedQuad> eldest) { return size() > 4096; }
    });

    private record Key(BakedQuad source, int phase) {}

    private static ModelResourceLocation id(String path) {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "block/tree/moss/" + path), "standalone");
    }

    static void register(ModelEvent.RegisterAdditional event) {
        event.register(id("material"));
    }

    private TreeMossModels(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        var material = Objects.requireNonNull(models.get(id("material")));
        bark = material.getQuads(null, Direction.UP, RandomSource.create(0)).getFirst().getSprite();

    }

    static void bake(ModelEvent.ModifyBakingResult event) {
        var material = new TreeMossModels(event);
        for (var tree : List.of(WildTrees.OAK, WildTrees.MAPLE, WildTrees.PINE, WildTrees.GREEN_10, WildTrees.GREEN_11)) {
            material.wrap(event, tree.modernRoot().get());
            material.wrap(event, tree.modernLog().get());
        }
    }

    private void wrap(ModelEvent.ModifyBakingResult event, Block block) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            if (!state.getValue(TreeMoss.MOSSY)) continue;
            var id = BlockModelShaper.stateToModelLocation(state);
            var model = Objects.requireNonNull(event.getModels().get(id));
            event.getModels().put(id, new Covered(model));
        }
    }

    private final class Covered extends BakedModelWrapper<BakedModel> implements IDynamicBakedModel {
        Covered(BakedModel base) { super(base); }

        @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            var result = originalModel.getModelData(level,pos,state,data).derive();
            int phase = (pos.getX() & 3) | ((pos.getY() & 3) << 2) | ((pos.getZ() & 3) << 4);
            return result.with(POSITION,phase).build();
        }

        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            return ChunkRenderTypeSet.union(originalModel.getRenderTypes(state, random, data), MOSS_PASS);
        }

        @Override public List<BakedQuad> getQuads(@Nullable BlockState state,@Nullable Direction side,RandomSource random,
                                                   ModelData data,@Nullable RenderType type) {
            if (state == null || (type != null && type != RenderType.cutoutMipped()))
                return originalModel.getQuads(state,side,random,data,type);
            boolean basePass = type == null || originalModel.getRenderTypes(state,random,data).contains(type);
            List<BakedQuad> base = basePass ? originalModel.getQuads(state,side,random,data,type) : List.of();
            Integer phase = data.get(POSITION);
            if (phase == null) return base;
            var surface = basePass ? base : originalModel.getQuads(state,side,random,data,null);
            var combined = new ArrayList<>(base);
            for (var q : surface) {
                if (state.hasProperty(BlockStateProperties.AXIS) && q.getDirection().getAxis()==state.getValue(BlockStateProperties.AXIS)) continue;
                if (state.getBlock() instanceof TreeMoss.Root && cutEnd(q)) continue;
                combined.add(painted.computeIfAbsent(new Key(q,phase),TreeMossModels.this::project));
            }
            return combined;
        }
    }

    private static boolean cutEnd(BakedQuad q) {
        if (q.getDirection().getAxis()!=Direction.Axis.Y) return false;
        int[] v=q.getVertices(); int stride=v.length/4;
        float plane=q.getDirection()==Direction.UP ? 1 : 0;
        for(int i=0;i<v.length;i+=stride) if(Math.abs(Float.intBitsToFloat(v[i+1])-plane)>.00001f) return false;
        return true;
    }

    private BakedQuad project(Key key) {
        var q=key.source(); int phase=key.phase(); var normal=q.getDirection();
        int[] v=q.getVertices().clone(); int stride=v.length/4;
        boolean horizontal=normal.getAxis()==Direction.Axis.Y;
        // Start each quad inside the first repeat; a second copy in the sprite supplies a continuous gutter across wrap.
        float[] us=new float[4], vs=new float[4];
        float minU=Float.POSITIVE_INFINITY,minV=Float.POSITIVE_INFINITY;
        for (int i=0;i<4;i++) {
            int j=i*stride;
            float x=Float.intBitsToFloat(v[j])+(phase&3);
            float y=Float.intBitsToFloat(v[j+1])+((phase>>2)&3);
            float z=Float.intBitsToFloat(v[j+2])+(phase>>4);
            us[i]=horizontal?x:x+z; vs[i]=horizontal?z:-y;
            minU=Math.min(minU,us[i]); minV=Math.min(minV,vs[i]);
        }
        int wrapU=Mth.floor(minU/4)*4, wrapV=Mth.floor(minV/4)*4;
        for (int i=0;i<4;i++) {
            int j=i*stride;
            v[j+4]=Float.floatToRawIntBits(bark.getU((us[i]-wrapU)/8));
            v[j+5]=Float.floatToRawIntBits(bark.getV((vs[i]-wrapV)/8));
            v[j]=Float.floatToRawIntBits(Float.intBitsToFloat(v[j])+normal.getStepX()*.001f);
            v[j+1]=Float.floatToRawIntBits(Float.intBitsToFloat(v[j+1])+normal.getStepY()*.001f);
            v[j+2]=Float.floatToRawIntBits(Float.intBitsToFloat(v[j+2])+normal.getStepZ()*.001f);
        }
        return new BakedQuad(v,-1,normal,bark,q.isShade(),q.hasAmbientOcclusion());
    }
}
