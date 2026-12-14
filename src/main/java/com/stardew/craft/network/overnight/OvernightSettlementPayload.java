package com.stardew.craft.network.overnight;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

@SuppressWarnings("null")
public record OvernightSettlementPayload(
        List<ShippedItem> shippedItems,
        List<LevelUpData> levelUps,
        int passOutType,               // -1 = 未晕倒；>=0 = PassOutService.PassOutType.getId()
        int passOutMoneyLost,
        List<ItemStack> passOutLostItems,
        OvernightContext context
) implements CustomPacketPayload {

    /** 无晕倒的便捷构造（兼容旧调用点） */
    public OvernightSettlementPayload(List<ShippedItem> shippedItems, List<LevelUpData> levelUps) {
        this(shippedItems, levelUps, -1, 0, List.of(), OvernightContext.unknown());
    }

    /** 兼容尚未提供日期/天气快照的旧调用点。 */
    public OvernightSettlementPayload(
            List<ShippedItem> shippedItems,
            List<LevelUpData> levelUps,
            int passOutType,
            int passOutMoneyLost,
            List<ItemStack> passOutLostItems
    ) {
        this(shippedItems, levelUps, passOutType, passOutMoneyLost, passOutLostItems, OvernightContext.unknown());
    }

    /** 是否包含晕倒数据 */
    public boolean hasPassOut() {
        return passOutType >= 0;
    }

    public static final Type<OvernightSettlementPayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "overnight_settlement"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OvernightSettlementPayload> STREAM_CODEC = StreamCodec.composite(
            ShippedItem.STREAM_CODEC.apply(ByteBufCodecs.list()), OvernightSettlementPayload::shippedItems,
            LevelUpData.STREAM_CODEC.apply(ByteBufCodecs.list()), OvernightSettlementPayload::levelUps,
            ByteBufCodecs.VAR_INT, OvernightSettlementPayload::passOutType,
            ByteBufCodecs.VAR_INT, OvernightSettlementPayload::passOutMoneyLost,
            com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.apply(ByteBufCodecs.list()), OvernightSettlementPayload::passOutLostItems,
            OvernightContext.STREAM_CODEC, OvernightSettlementPayload::context,
            OvernightSettlementPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OvernightSettlementPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(OvernightSettlementPayload payload) {
        OvernightCollapseClientState.acceptSettlement(payload);
    }

    public record LevelUpData(int skillIndex, int newLevel) {
        public static final StreamCodec<RegistryFriendlyByteBuf, LevelUpData> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, LevelUpData::skillIndex,
                ByteBufCodecs.VAR_INT, LevelUpData::newLevel,
                LevelUpData::new
        );
    }

    public record ShippedItem(ItemStack stack, int category, int pricePerItem) {
        public static final StreamCodec<RegistryFriendlyByteBuf, ShippedItem> STREAM_CODEC = StreamCodec.composite(
                com.stardew.craft.port.PortCodecs.ITEM_STACK, ShippedItem::stack,
                ByteBufCodecs.VAR_INT, ShippedItem::category,
                ByteBufCodecs.VAR_INT, ShippedItem::pricePerItem,
                ShippedItem::new
        );
    }

    /**
     * Immutable night snapshot. The client must not infer these values from the
     * live time/weather caches: those caches switch to the new day while the
     * end-of-night menus are still being shown.
     */
    public record OvernightContext(
            int previousDay,
            int previousSeason,
            int previousYear,
            int newDay,
            int newSeason,
            int newYear,
            String previousWeather,
            boolean boatRepair, boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene, String minecartScene, String busScene, String greenhouseScene, boolean abandonedStrike, String cinemaScene,
            java.util.UUID witchFarm, String lostAnimal, boolean windstorm
    ) {
        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene, String busScene, String greenhouseScene, boolean abandonedStrike,
                                String cinemaScene, java.util.UUID witchFarm) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, busScene,
                    greenhouseScene, abandonedStrike, cinemaScene, witchFarm, "", false);
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene, String busScene, String greenhouseScene, boolean abandonedStrike,
                                String cinemaScene, java.util.UUID witchFarm, String lostAnimal) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, busScene,
                    greenhouseScene, abandonedStrike, cinemaScene, witchFarm, lostAnimal, false);
        }

        public OvernightContext withWindstorm() {
            return new OvernightContext(previousDay, previousSeason, previousYear, newDay, newSeason, newYear,
                    previousWeather, boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene,
                    minecartScene, busScene, greenhouseScene, abandonedStrike, cinemaScene, witchFarm, lostAnimal, true);
        }

        public OvernightContext withAnimalLoss(String name) {
            return new OvernightContext(previousDay, previousSeason, previousYear, newDay, newSeason, newYear,
                    previousWeather, boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene,
                    minecartScene, busScene, greenhouseScene, abandonedStrike, cinemaScene, witchFarm, name, windstorm);
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene, String busScene, String greenhouseScene, boolean abandonedStrike,
                                String cinemaScene) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, busScene,
                    greenhouseScene, abandonedStrike, cinemaScene, null);
        }

        public OvernightContext withWitch(java.util.UUID farm) {
            return new OvernightContext(previousDay, previousSeason, previousYear, newDay, newSeason, newYear,
                    previousWeather, boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene,
                    minecartScene, busScene, greenhouseScene, abandonedStrike, cinemaScene, farm);
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, "");
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, "");
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, "");
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, "");
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene, String busScene) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, busScene, "");
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene, String busScene, String greenhouseScene) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, busScene, greenhouseScene, false);
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair,
                                boolean treehouse, int goldenParrotBags, String boulderScene, String bridgeScene,
                                String minecartScene, String busScene, String greenhouseScene, boolean abandonedStrike) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather,
                    boatRepair, treehouse, goldenParrotBags, boulderScene, bridgeScene, minecartScene, busScene,
                    greenhouseScene, abandonedStrike, "");
        }

        public boolean hasNightScene() { return witchFarm != null || !cinemaScene.isEmpty() || abandonedStrike || boatRepair || treehouse || goldenParrotBags > 0 || !boulderScene.isEmpty() || !bridgeScene.isEmpty() || !minecartScene.isEmpty() || !busScene.isEmpty() || !greenhouseScene.isEmpty(); }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair, boolean treehouse) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather, boatRepair, treehouse, 0);
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather, boolean boatRepair) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather, boatRepair, false);
        }

        public OvernightContext(int previousDay, int previousSeason, int previousYear, int newDay,
                                int newSeason, int newYear, String previousWeather) {
            this(previousDay, previousSeason, previousYear, newDay, newSeason, newYear, previousWeather, false);
        }

        public static final StreamCodec<RegistryFriendlyByteBuf, OvernightContext> STREAM_CODEC = StreamCodec.of(
                (buffer, value) -> {
                    ByteBufCodecs.VAR_INT.encode(buffer, value.previousDay());
                    ByteBufCodecs.VAR_INT.encode(buffer, value.previousSeason());
                    ByteBufCodecs.VAR_INT.encode(buffer, value.previousYear());
                    ByteBufCodecs.VAR_INT.encode(buffer, value.newDay());
                    ByteBufCodecs.VAR_INT.encode(buffer, value.newSeason());
                    ByteBufCodecs.VAR_INT.encode(buffer, value.newYear());
                    ByteBufCodecs.STRING_UTF8.encode(buffer, value.previousWeather());
                    buffer.writeBoolean(value.boatRepair());
                    buffer.writeBoolean(value.treehouse());
                    buffer.writeVarInt(value.goldenParrotBags());
                    buffer.writeUtf(value.boulderScene());
                    buffer.writeUtf(value.bridgeScene());
                    buffer.writeUtf(value.minecartScene());
                    buffer.writeUtf(value.busScene());
                    buffer.writeUtf(value.greenhouseScene());
                    buffer.writeBoolean(value.abandonedStrike());
                    buffer.writeUtf(value.cinemaScene());
                    buffer.writeNullable(value.witchFarm(), (out, id) -> out.writeUUID(id));
                    buffer.writeUtf(value.lostAnimal());
                    buffer.writeBoolean(value.windstorm());
                },
                buffer -> new OvernightContext(
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.STRING_UTF8.decode(buffer), buffer.readBoolean(), buffer.readBoolean(), buffer.readVarInt(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf(), buffer.readBoolean(), buffer.readUtf(), buffer.readNullable(in -> in.readUUID()), buffer.readUtf(), buffer.readBoolean()
                )
        );

        public OvernightContext {
            if (lostAnimal == null) lostAnimal = "";
            if (!com.stardew.craft.communitycenter.state.FarmCinema.isBuildScene(cinemaScene)) cinemaScene = "";
            if (!com.stardew.craft.mining.MountainBoulder.isScene(boulderScene)) boulderScene = "";
            if (!com.stardew.craft.communitycenter.quarry.QuarryBridge.isScene(bridgeScene)) bridgeScene = "";
            if (!com.stardew.craft.minecart.MinecartRepair.isScene(minecartScene)) minecartScene = "";
            if (!com.stardew.craft.desert.DesertBusRepair.isScene(busScene)) busScene = "";
            if (!com.stardew.craft.greenhouse.GreenhouseRepair.isScene(greenhouseScene)) greenhouseScene = "";
            goldenParrotBags = com.stardew.craft.port.PortJava.clamp(goldenParrotBags, 0, 14);
            previousDay = Math.max(1, previousDay);
            previousSeason = Math.max(0, Math.min(3, previousSeason));
            previousYear = Math.max(1, previousYear);
            newDay = Math.max(1, newDay);
            newSeason = Math.max(0, Math.min(3, newSeason));
            newYear = Math.max(1, newYear);
            previousWeather = previousWeather == null || previousWeather.isBlank() ? "Sun" : previousWeather;
        }

        public static OvernightContext unknown() {
            return new OvernightContext(1, 0, 1, 2, 0, 1, "Sun");
        }
    }
}
