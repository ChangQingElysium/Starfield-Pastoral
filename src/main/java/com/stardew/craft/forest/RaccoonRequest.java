package com.stardew.craft.forest;

import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreserveType;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.artisan.SmokedFishItem;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Raccoon.GetBundle. Repeated entries in the seasonal pools carry their original weight. */
record RaccoonRequest(Ingredient first, Ingredient second) {
    private static final String[] SHELLFISH = {"722","721","716","719","723","718","372"};
    private static final String[][] FISH = {
            {"136","132","700","702","156","267","706"},
            {"136","132","700","702","156","267","706","138","701","146","130"},
            {"136","132","700","702","156","701","269","139","139"},
            {"136","132","700","702","156","146","130","141","269"}};
    private static final String[][] FRUIT = {
            {"90","634","638","400","88"}, {"90","258","260","635","636","88","396"},
            {"90","613","282","637","410","88","406"}, {"90","414","414","88","Powdermelon","Powdermelon"}};
    private static final String[][] MUSHROOM = {
            {"422","404","257"}, {"422","404"}, {"422","404","281"}, {"422","404"}};
    private static final String[][] VEGETABLE = {
            {"190","188","250","192","16","22","Carrot","Carrot"}, {"270","264","256","78","SummerSquash","SummerSquash"},
            {"Broccoli","Broccoli","278","272","276"}, {"416","412","78"}};
    private static final String[] SIDES = {"-5","78","157"};
    private static final Ingredient[] SUPPLIES = {
            raw("Moss",10),raw("110",1),raw("168",5),raw("766",99),raw("767",20),raw("535",8),raw("536",5),
            raw("537",3),raw("393",4),raw("397",2),raw("684",20),raw("72",1),raw("68",3),raw("156",3)};

    static StardewDeterministicRandom generator(long seed, int completed) {
        var random = StardewDeterministicRandom.create(seed, (long)completed * 377, 0);
        for (int i = 0; i < 10; i++) random.nextInt();
        return random;
    }

    static RaccoonRequest generate(long seed, int completed, int season) {
        var random = generator(seed, completed);
        int kind = completed < 5 ? completed : random.nextInt(5);
        return switch (kind) {
            case 0 -> new RaccoonRequest(raw(pick(random,SHELLFISH),5), new Ingredient(pick(random,FISH[season]),1,Form.SMOKED));
            case 1 -> preserves(random, FRUIT[season], Form.DRIED_FRUIT, Form.JELLY);
            case 2 -> new RaccoonRequest(new Ingredient(pick(random,MUSHROOM[season]),1,Form.DRIED_MUSHROOM),
                    raw(pick(random,SIDES),5));
            case 3 -> preserves(random, VEGETABLE[season], Form.JUICE, Form.PICKLES);
            default -> {
                var first = SUPPLIES[random.nextInt(SUPPLIES.length)];
                Ingredient second;
                do { second = SUPPLIES[random.nextInt(SUPPLIES.length)]; } while (first.equals(second));
                yield new RaccoonRequest(first,second);
            }
        };
    }

    private static Ingredient raw(String source, int count) { return new Ingredient(source, count, Form.RAW); }
    private static String pick(StardewDeterministicRandom random, String[] pool) { return pool[random.nextInt(pool.length)]; }

    private static RaccoonRequest preserves(StardewDeterministicRandom random, String[] pool, Form a, Form b) {
        String first = pick(random,pool), second;
        do { second = pick(random,pool); } while (first.equals(second));
        return new RaccoonRequest(new Ingredient(first,1,a), new Ingredient(second,1,b));
    }

    enum Form {
        RAW(null, null), SMOKED(null, "smoked_fish"), DRIED_FRUIT(PreserveType.DRIED_FRUIT,"dried_fruit"),
        DRIED_MUSHROOM(PreserveType.DRIED_MUSHROOMS,"dried_mushrooms"), JELLY(PreserveType.JELLY,"jelly"),
        JUICE(PreserveType.JUICE,"juice"), PICKLES(PreserveType.PICKLES,"pickles");
        final PreserveType type;
        final String key;
        Form(PreserveType type, String key) { this.type=type; this.key=key; }
    }

    record Ingredient(String source, int count, Form form) {
        boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (form == Form.RAW) {
                var entry = VanillaObjectCatalog.resolve(stack);
                if ("-5".equals(source)) return entry != null && (entry.category() == -5 || "107".equals(entry.key()));
                return entry != null && source.equals(entry.key()) || stack.is(base().getItem());
            }
            ResourceLocation parent;
            if (form == Form.SMOKED && stack.getItem() instanceof SmokedFishItem smoked) {
                parent = BuiltInRegistries.ITEM.getKey(smoked.getSourceItem());
            } else if (stack.getItem() instanceof PreservesItem preserve && preserve.getPreserveType() == form.type) {
                parent = PreservesItem.getSourceItemId(stack);
            } else if (stack.getItem() instanceof FlavoredArtisanDrinkItem drink && drink.getFlavorType() == form.type) {
                parent = FlavoredArtisanDrinkItem.getSourceItemId(stack);
            } else return false;
            var original = VanillaObjectCatalog.entryByKey(source);
            return parent != null && original != null && (parent.equals(BuiltInRegistries.ITEM.getKey(base().getItem()))
                    || VanillaObjectCatalog.matchesItemId(original, parent.toString()));
        }

        ItemStack base() {
            return VanillaObjectCatalog.stackFor(VanillaObjectCatalog.entryByKey("-5".equals(source) ? "176" : source));
        }

        ItemStack display() {
            var raw = base();
            var result = switch (form) {
                case RAW -> raw;
                case SMOKED -> BuiltInRegistries.ITEM.stream()
                        .filter(item -> item instanceof SmokedFishItem fish && fish.getSourceItem() == raw.getItem())
                        .findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
                case JUICE -> FlavoredArtisanDrinkItem.createFlavored(form.type, raw, new ItemStack(ModItems.JUICE.get()));
                case DRIED_FRUIT, DRIED_MUSHROOM, JELLY, PICKLES -> PreservesItem.createFlavored(form.type, raw,
                        new ItemStack(switch (form) {
                            case DRIED_FRUIT -> ModItems.DRIED_FRUIT.get();
                            case DRIED_MUSHROOM -> ModItems.DRIED_MUSHROOMS.get();
                            case JELLY -> ModItems.JELLY.get();
                            default -> ModItems.PICKLES.get();
                        }));
            };
            return result.copyWithCount(count);
        }

        Component label() {
            var name = "-5".equals(source) ? Component.translatable("stardewcraft.desert_festival.race.eggs") : base().getHoverName();
            return form == Form.RAW ? name : Component.translatable("stardewcraft.preserve."+form.key+".flavored_name",name);
        }
    }
}
