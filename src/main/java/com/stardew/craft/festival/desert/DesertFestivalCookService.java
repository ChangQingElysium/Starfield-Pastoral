package com.stardew.craft.festival.desert;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class DesertFestivalCookService {
    public static final String TARGET_ID = "desert_festival_cook";
    public static final String MARKER_TAG = "sdv_festival_marker:desert_cook";
    public static final BlockPos INTERACTION_MIN = DesertFestivalMap.tile(7, 23);
    public static final BlockPos INTERACTION_MAX = DesertFestivalMap.tile(9, 23).above(1);

    private static final String CONTEXT_INTRO = "cook_intro";
    private static final String CONTEXT_CONFIRM = "cook_confirm";
    private static final String CONTEXT_INGREDIENT = "cook_ingredient";
    private static final String CONTEXT_SAUCE = "cook_sauce";
    private record Order(int day, String stage, int ingredient) {}
    private static final java.util.Map<ServerPlayer, Order> ORDERS = new java.util.WeakHashMap<>();
    private record Serving(ServerPlayer guest, Dish dish, long started) {}
    private static final java.util.Map<java.util.UUID, Serving> SERVINGS = ServerScopedState.track("DesertFestivalCookService.SERVINGS", new java.util.HashMap<>());
    private static final String START = "cook_start";

    static boolean preparing(net.minecraft.server.level.ServerLevel level) {
        return SERVINGS.values().stream().anyMatch(order -> order.guest().serverLevel() == level);
    }

    static void reset() {
        SERVINGS.clear();
        ORDERS.clear();
    }

    static void tick(net.minecraft.server.level.ServerLevel level) {
        if (SERVINGS.isEmpty()) return;
        var stove = DesertFestivalMap.tile(8, 22);
        boolean chop = false, fire = false, steam = false;
        for (var it = SERVINGS.values().iterator(); it.hasNext();) {
            Serving order = it.next();
            ServerPlayer guest = order.guest();
            if (guest.isRemoved() || guest.serverLevel() != level || !DesertFestivalService.isFestivalOpen()) {
                it.remove();
                continue;
            }
            long elapsed = level.getGameTime() - order.started();
            chop |= elapsed >= 16 && elapsed <= 40 && elapsed % 8 == 0;
            fire |= elapsed == 50;
            steam |= elapsed >= 54 && elapsed < 74 && elapsed % 2 == 0;
            if (elapsed >= 96) {
                it.remove();
                giveDish(guest, order.dish().ingredient(), order.dish().sauce());
            }
        }
        if (chop || fire) level.playSound(null, stove, (chop ? com.stardew.craft.sound.ModSounds.HAMMER
                : com.stardew.craft.sound.ModSounds.FURNACE).get(), net.minecraft.sounds.SoundSource.BLOCKS, .85F, 1F);
        if (steam) level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                stove.getX() + .5, stove.getY() + 1.25, stove.getZ() + .5, 3, .22, .05, .12, .025);
    }

    private static final String YES_ID = "yes";
    private static final String NO_ID = "no";

    private static final Dish[] DISHES = new Dish[] {
        new Dish(0, 1, "earthy_mousse"),
        new Dish(0, 2, "sweet_bean_cake"),
        new Dish(0, 3, "skull_cave_casserole"),
        new Dish(0, 4, "spicy_tacos"),
        new Dish(1, 0, "mountain_chili"),
        new Dish(1, 2, "crystal_cake"),
        new Dish(1, 3, "cave_kebab"),
        new Dish(1, 4, "hot_log"),
        new Dish(2, 0, "sour_salad"),
        new Dish(2, 1, "superfood_cake"),
        new Dish(2, 3, "warrior_smoothie"),
        new Dish(2, 4, "rumpled_fruit_skin"),
        new Dish(3, 0, "calico_pizza"),
        new Dish(3, 1, "stuffed_mushrooms_desert"),
        new Dish(3, 2, "elf_quesadilla"),
        new Dish(3, 4, "nachos_of_the_desert"),
        new Dish(4, 0, "cioppino_desert"),
        new Dish(4, 1, "rainforest_shrimp"),
        new Dish(4, 2, "shrimp_donut"),
        new Dish(4, 3, "smell_of_the_sea"),
        new Dish(4, 4, "desert_gumbo")
    };

    private DesertFestivalCookService() {
    }

    public static void openCook(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!DesertFestivalService.canReachInteraction(player, INTERACTION_MIN, INTERACTION_MAX)) {
            sendDialogue(player, "stardewcraft.desert_festival.cook.closed");
            return;
        }
        if (SERVINGS.containsKey(player.getUUID())) return;
        sendQuestion(player, CONTEXT_INTRO, -1, "", Component.translatable("stardewcraft.desert_festival.cook.intro"), List.of(
            response(YES_ID, Component.translatable("stardewcraft.ui.yes"), player),
            response(NO_ID, Component.translatable("stardewcraft.ui.no"), player)
        ));
    }

    public static void handleQuestionResponse(ServerPlayer player, String context, int questionIndex, String choiceId) {
        if (player == null || context == null || choiceId == null || !DesertFestivalService.canReachInteraction(player, INTERACTION_MIN, INTERACTION_MAX)) {
            return;
        }
        Order order = ORDERS.get(player);
        if (order == null || order.day() != currentDayKey() || !order.stage().equals(context)) return;
        ORDERS.remove(player);
        if (CONTEXT_INTRO.equals(context)) {
            if (YES_ID.equals(choiceId)) {
                sendQuestion(player, CONTEXT_CONFIRM, -1, "stardewcraft.desert_festival.cook.intro_yes",
                    Component.translatable("stardewcraft.desert_festival.cook.intro_yes2"), List.of(
                        response(YES_ID, Component.translatable("stardewcraft.ui.yes"), player),
                        response(NO_ID, Component.translatable("stardewcraft.ui.no"), player)
                    ));
            } else {
                sendDialogue(player, "stardewcraft.desert_festival.cook.intro_no");
            }
            return;
        }
        if (CONTEXT_CONFIRM.equals(context)) {
            if (YES_ID.equals(choiceId)) {
                sendIngredientQuestion(player);
            } else {
                sendDialogue(player, "stardewcraft.desert_festival.cook.intro_no");
            }
            return;
        }
        if (CONTEXT_INGREDIENT.equals(context)) {
            int ingredient = parseChoice(choiceId);
            if (ingredient < 0 || ingredient > 4) {
                openCook(player);
                return;
            }
            sendSauceQuestion(player, ingredient);
            return;
        }
        if (CONTEXT_SAUCE.equals(context)) {
            if (questionIndex != order.ingredient()) return;
            int ingredient = order.ingredient();
            int sauce = parseChoice(choiceId);
            if (!isValidDish(ingredient, sauce)) {
                openCook(player);
                return;
            }
            ORDERS.put(player, new Order(currentDayKey(), START, ingredient * 5 + sauce));
            PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(START, ingredient * 5 + sauce, "",
                    Component.Serializer.toJson(Component.translatable("stardewcraft.desert_festival.cook.chose_sauce",
                            Component.translatable(sauceKey(sauce))), player.registryAccess()), List.of()));
        } else if (START.equals(context) && "ready".equals(choiceId) && questionIndex == order.ingredient()) {
            Dish dish = dishFor(questionIndex / 5, questionIndex % 5);
            if (dish != null && SERVINGS.putIfAbsent(player.getUUID(), new Serving(player, dish, player.level().getGameTime())) == null)
                DesertFestivalActors.refresh(player.serverLevel());
        }
    }

    private static void sendIngredientQuestion(ServerPlayer player) {
        List<OpenDesertFestivalQuestionPayload.ResponseOption> responses = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            responses.add(response(Integer.toString(i), Component.translatable(ingredientKey(i)), player));
        }
        sendQuestion(player, CONTEXT_INGREDIENT, -1, "",
            Component.translatable("stardewcraft.desert_festival.cook.intro_yes3"), responses);
    }

    private static void sendSauceQuestion(ServerPlayer player, int ingredient) {
        List<OpenDesertFestivalQuestionPayload.ResponseOption> responses = new ArrayList<>();
        for (int sauce = 0; sauce < 5; sauce++) {
            if (sauce != ingredient || ingredient == 4) {
                responses.add(response(Integer.toString(sauce), Component.translatable(sauceKey(sauce)), player));
            }
        }
        sendQuestion(player, CONTEXT_SAUCE, ingredient, "",
            Component.translatable("stardewcraft.desert_festival.cook.chose_ingredient",
                Component.translatable(ingredientKey(ingredient))), responses);
    }

    private static void giveDish(ServerPlayer player, int ingredient, int sauce) {
        if (!DesertFestivalService.canReachInteraction(player, INTERACTION_MIN, INTERACTION_MAX)) {
            sendDialogue(player, "stardewcraft.desert_festival.cook.closed");
            return;
        }
        Dish dish = dishFor(ingredient, sauce);
        if (dish == null) {
            openCook(player);
            return;
        }
        var item = ModItems.DESERT_FESTIVAL_COOK_DISHES.get(dish.itemId()).get();
        var stack = item.getDefaultInstance();
        var previous = player.getPersistentData().getString("StardewDesertMeal");
        var previousItem = ModItems.DESERT_FESTIVAL_COOK_DISHES.get(previous);
        if (previousItem != null) {
            long expires = player.getPersistentData().getLong("StardewDesertMealEnd");
            com.stardew.craft.item.cooking.DesertFestivalCookDishRegistrar.clearPrevious(player, previousItem.get(), expires);
        }
        stack.finishUsingItem(player.level(), player);
        player.getPersistentData().putString("StardewDesertMeal", dish.itemId());
        player.getPersistentData().putLong("StardewDesertMealEnd", player.level().getGameTime()
                + com.stardew.craft.item.cooking.DesertFestivalCookDishRegistrar.DURATION);
        com.stardew.craft.npc.runtime.NpcInteractionService.sendDialogue(player, new OpenNpcDialogueScreenPayload(
            "desert_festival",
            doneKey(ingredient, sauce),
            0,
            StardewCraft.MODID + ":" + dish.itemId(),
            false
        ));
    }

    private static boolean isValidDish(int ingredient, int sauce) {
        return ingredient >= 0 && ingredient <= 4
            && sauce >= 0 && sauce <= 4
            && (sauce != ingredient || ingredient == 4)
            && dishFor(ingredient, sauce) != null;
    }

    private static Dish dishFor(int ingredient, int sauce) {
        for (Dish dish : DISHES) {
            if (dish.ingredient() == ingredient && dish.sauce() == sauce) {
                return dish;
            }
        }
        return null;
    }

    private static int parseChoice(String choiceId) {
        try {
            return Integer.parseInt(choiceId);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private static int currentDayKey() {
        return StardewTimeManager.get().getAbsoluteDay();
    }

    private static void sendQuestion(ServerPlayer player, String context, int questionIndex, String preDialogueKey,
                                     Component question, List<OpenDesertFestivalQuestionPayload.ResponseOption> responses) {
        ORDERS.put(player, new Order(currentDayKey(), context, questionIndex));
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            context,
            questionIndex,
            preDialogueKey == null ? "" : preDialogueKey,
            Component.Serializer.toJson(question, player.registryAccess()),
            responses
        ));
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(String id, Component label, ServerPlayer player) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(id, Component.Serializer.toJson(label, player.registryAccess()));
    }

    private static void sendDialogue(ServerPlayer player, String key) {
        com.stardew.craft.npc.runtime.NpcInteractionService.sendDialogue(player, new OpenNpcDialogueScreenPayload("desert_festival", key, 0));
    }

    private static String ingredientKey(int ingredient) {
        return "stardewcraft.desert_festival.cook.ingredient." + ingredient;
    }

    private static String sauceKey(int sauce) {
        return "stardewcraft.desert_festival.cook.sauce." + sauce;
    }

    private static String doneKey(int ingredient, int sauce) {
        return "stardewcraft.desert_festival.cook.done." + ingredient + "_" + sauce;
    }

    private record Dish(int ingredient, int sauce, String itemId) {
    }
}