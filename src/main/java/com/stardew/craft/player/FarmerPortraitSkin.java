package com.stardew.craft.player;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;

/** Public account texture and the player's visible outer skin layers. */
public record FarmerPortraitSkin(String texture, String signature, int layers) {
    public static final FarmerPortraitSkin DEFAULT = new FarmerPortraitSkin("", "", 127);
    public static final StreamCodec<io.netty.buffer.ByteBuf,FarmerPortraitSkin> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32767), FarmerPortraitSkin::texture, ByteBufCodecs.stringUtf8(1024), FarmerPortraitSkin::signature,
            ByteBufCodecs.VAR_INT, FarmerPortraitSkin::layers, FarmerPortraitSkin::new);

    public static FarmerPortraitSkin from(net.minecraft.world.entity.player.Player player) {
        int layers = 0;
        for (var part : net.minecraft.world.entity.player.PlayerModelPart.values())
            if (player.isModelPartShown(part)) layers |= part.getMask();
        return from(player.getGameProfile(), layers);
    }

    public static FarmerPortraitSkin from(GameProfile account, int layers) {
        var property = account.getProperties().get("textures").stream().findFirst().orElse(null);
        return new FarmerPortraitSkin(property == null ? "" : property.getValue(),
                property == null || !property.hasSignature() ? "" : property.getSignature(), layers & 127);
    }

    public GameProfile profile(UUID id) {
        // Cosmetic rendering uses the account UUID. The character name is displayed by the row.
        var profile = new GameProfile(id,"Farmer");
        if (!texture.isEmpty()) profile.getProperties().put("textures",
                new Property("textures",texture,signature.isEmpty() ? null : signature));
        return profile;
    }

    static FarmerPortraitSkin load(CompoundTag tag) {
        if (!tag.contains("PortraitLayers")) return DEFAULT;
        return new FarmerPortraitSkin(tag.getString("PortraitTexture"),tag.getString("PortraitSignature"),tag.getByte("PortraitLayers") & 127);
    }

    void save(CompoundTag tag) {
        tag.putByte("PortraitLayers",(byte)layers);
        if (!texture.isEmpty()) tag.putString("PortraitTexture",texture);
        if (!signature.isEmpty()) tag.putString("PortraitSignature",signature);
    }
}
