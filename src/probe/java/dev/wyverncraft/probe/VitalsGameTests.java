package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.dummy.SparringDummy;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.harm.HarmSource;
import dev.wyverncraft.harm.rules.HarmProfile;
import dev.wyverncraft.net.StaminaChanged;
import dev.wyverncraft.net.VitalsChanged;
import dev.wyverncraft.vitals.Recovery;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The 100 health of the players, what takes them and what gives them back. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class VitalsGameTests {
    private static final BlockPos PLACE = new BlockPos(4, 2, 4);
    private static final String MARK = "wyverncraft:health_scale";

    private static void health(GameTestHelper helper, ServerPlayer player, float health, float most, String what) {
        helper.assertTrue(Math.abs(player.getHealth() - health) < 1e-3 && player.getMaxHealth() == most,
                what + ": " + player.getHealth() + "/" + player.getMaxHealth() + ", not " + health + "/" + most);
    }

    private static void hurt(TestHunter hunter, DamageSource source, float damage) {
        hunter.player.invulnerableTime = 0;
        hunter.player.hurt(source, damage);
    }

    /** The test does not run the clock that ends the pause after a blow. */
    private static void patiently(TestHunter hunter, int ticks) {
        for (int i = 0; i < ticks; i++) {
            hunter.player.invulnerableTime = 0;
            hunter.ticks(1);
        }
    }

    private static void use(GameTestHelper helper, TestHunter hunter, DeferredItem<Item> item) {
        var player = hunter.player;
        player.setItemInHand(InteractionHand.MAIN_HAND, item.toStack(2));
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem(), "must begin to use " + item.getId());
        hunter.ticks(40);
        helper.assertTrue(!player.isUsingItem() && player.getMainHandItem().getCount() == 1, "one is gone: " + item.getId());
    }

    // The maximum

    @GameTest(template = "room")
    public static void newHuntersHaveAHundred(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        health(helper, hunter.player, 100, 100, "new");
        helper.assertValueEqual(Combat.get(hunter.player).stamina(), new Stamina(100, 100, 100, 0), "stamina");
        hunter.succeed();
    }

    /** What 0.8.0 and the game write: no mark, health out of 20, the attribute only when something has touched it. */
    private static CompoundTag old(TestHunter hunter, float health, Double base) {
        var tag = hunter.player.saveWithoutId(new CompoundTag());
        tag.remove(MARK);
        tag.putFloat("Health", health);
        var attributes = new ListTag();
        for (var one : tag.getList("attributes", CompoundTag.TAG_COMPOUND)) {
            if (!((CompoundTag) one).getString("id").equals("minecraft:generic.max_health")) attributes.add(one);
        }
        if (base != null) {
            var most = new CompoundTag();
            most.putString("id", "minecraft:generic.max_health");
            most.putDouble("base", base);
            attributes.add(most);
        }
        tag.put("attributes", attributes);
        return tag;
    }

    @GameTest(template = "room")
    public static void oldSavesKeepTheirShareOnce(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        for (Double base : new Double[] {null, 20.0}) {
            var back = new TestHunter(helper, PLACE);
            back.player.load(old(hunter, 12, base));
            health(helper, back.player, 60, 100, "12/20, base " + base);
            for (int i = 0; i < 2; i++) {
                back.player.load(back.player.saveWithoutId(new CompoundTag()));
                health(helper, back.player, 60, 100, "after another relog");
            }
            back.player.teleportTo(helper.getLevel().getServer().getLevel(Level.NETHER), 0.5, 100, 0.5, 0, 0);
            health(helper, back.player, 60, 100, "in the Nether");
            back.leave();
        }
        var chosen = new TestHunter(helper, PLACE);
        chosen.player.load(old(hunter, 30, 40.0));
        health(helper, chosen.player, 30, 40, "a base that somebody chose");
        chosen.player.load(chosen.player.saveWithoutId(new CompoundTag()));
        health(helper, chosen.player, 30, 40, "the same after a relog");
        chosen.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void onlyTheMealRaisesTheMaximum(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 1000, 4));
        player.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(
                ResourceLocation.parse("probe:heart"), 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        hunter.ticks(2);
        health(helper, player, 100, 100, "without a meal");
        Recovery.eatMeal(player, 1000);
        player.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 1000, 5));
        hunter.ticks(2);
        health(helper, player, 150, 150, "with a meal");
        hunter.succeed();
    }

    // Meals

    @GameTest(template = "room")
    public static void aMealGivesFiftyOnce(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.setHealth(70);
        Combat.changeStamina(player, stamina -> new Stamina(10, 50, 100, 0));
        hunter.packets();
        Recovery.eatMeal(player, 100);
        health(helper, player, 120, 150, "the first meal");
        helper.assertValueEqual(Combat.get(player).stamina(), new Stamina(150, 150, 150, 0), "stamina");
        helper.assertValueEqual(hunter.payloads(VitalsChanged.class), List.of(new VitalsChanged(0, 100)), "told");
        Recovery.eatMeal(player, 200);
        health(helper, player, 120, 150, "another one gives no health");
        hunter.ticks(199);
        player.setHealth(125);
        helper.assertValueEqual(Recovery.get(player).mealTicks(), 1, "ticks left");
        int hurtTime = player.hurtTime;
        hunter.ticks(1);
        health(helper, player, 100, 100, "the end of the meal");
        helper.assertTrue(player.hurtTime == hurtTime && player.getLastDamageSource() == null, "without any wound");
        helper.assertValueEqual(Combat.get(player).stamina(), Stamina.FULL, "stamina afterwards");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void mealsAreSavedAndLostAtDeath(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        Recovery.eatMeal(player, 5000);
        player.setHealth(130);
        Combat.changeStamina(player, Stamina::tire);
        var worn = Combat.get(player).stamina();
        var back = new TestHunter(helper, PLACE);
        back.player.load(player.saveWithoutId(new CompoundTag()));
        health(helper, back.player, 130, 150, "after a relog");
        helper.assertValueEqual(Recovery.get(back.player).mealTicks(), 5000, "time left after a relog");
        helper.assertValueEqual(Combat.get(back.player).stamina(), worn, "stamina after a relog");
        back.leave();

        // The way out of the End makes a new entity, like a death.
        var players = player.getServer().getPlayerList();
        player = players.respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        health(helper, player, 130, 150, "out of the End");
        helper.assertValueEqual(Recovery.get(player).mealTicks(), 5000, "time left out of the End");
        helper.assertValueEqual(Combat.get(player).stamina(), worn, "stamina out of the End");
        player.kill();
        player = players.respawn(player, false, Entity.RemovalReason.KILLED);
        health(helper, player, 100, 100, "after a death");
        helper.assertValueEqual(Recovery.get(player), Vitals.RESTED, "nothing left after a death");
        helper.assertValueEqual(Combat.get(player).stamina(), Stamina.FULL, "stamina after a death");
        players.remove(player);
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void newClientsAreTold(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        Recovery.eatMeal(hunter.player, 5000);
        hunter.packets();
        hunter.player.teleportTo(helper.getLevel().getServer().getLevel(Level.NETHER), 0.5, 100, 0.5, 0, 0);
        helper.assertValueEqual(hunter.payloads(VitalsChanged.class), List.of(new VitalsChanged(0, 5000)), "meal");
        hunter.player.teleportTo(helper.getLevel(), 0.5, 100, 0.5, 0, 0);
        helper.assertValueEqual(hunter.payloads(StaminaChanged.class), List.of(new StaminaChanged(new Stamina(150, 150, 150, 0))), "stamina");
        hunter.succeed();
    }

    // Healing

    @GameTest(template = "room")
    public static void halfOfABlowComesBack(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        var blow = player.damageSources().mobAttack(hunter.golem(1.5, 1.5));
        hurt(hunter, blow, 4);
        health(helper, player, 80, 100, "after the blow");
        helper.assertValueEqual(Recovery.get(player).red().amount(), 10f, "red");
        hunter.ticks(60);
        health(helper, player, 80, 100, "three seconds later");
        hunter.ticks(1);
        health(helper, player, 81, 100, "then the first point");
        hunter.ticks(20 * 8);
        health(helper, player, 89, 100, "one per second");
        hunter.ticks(200);
        health(helper, player, 90, 100, "half and no more");

        hurt(hunter, blow, 4);
        Recovery.heal(player, 25);
        hunter.ticks(1);
        helper.assertValueEqual(Recovery.get(player).red().amount(), 5f, "red health never goes past the maximum");
        player.setHealth(50);
        hunter.ticks(400);
        player.setHealth(50);
        hurt(hunter, player.damageSources().fall(), 4);
        helper.assertValueEqual(Recovery.get(player).red().amount(), 0f, "nothing comes back from a fall");

        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 1000, 0));
        helper.assertValueEqual(player.getAbsorptionAmount(), 20f, "absorption");
        hurt(hunter, blow, 3);
        health(helper, player, 30, 100, "the absorption first");
        helper.assertTrue(player.getAbsorptionAmount() == 5 && Recovery.get(player).red().amount() == 0, "and nothing to give back");
        hurt(hunter, blow, 3);
        health(helper, player, 20, 100, "then the health");
        helper.assertValueEqual(Recovery.get(player).red().amount(), 5f, "half of what the health lost");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void foodNoLongerHeals(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.setHealth(50);
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20);
        hunter.ticks(400);
        health(helper, player, 50, 100, "well fed");
        helper.assertValueEqual(player.getFoodData().getSaturationLevel(), 20f, "nothing spent for it");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void potionsGiveTheSameShareAsBefore(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.setHealth(10);
        player.addEffect(new MobEffectInstance(MobEffects.HEAL, 1, 0));
        hunter.ticks(1);
        health(helper, player, 30, 100, "instant health");
        player.addEffect(new MobEffectInstance(MobEffects.HEAL, 1, 1));
        hunter.ticks(1);
        health(helper, player, 70, 100, "instant health II");
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        hunter.ticks(100);
        health(helper, player, 80, 100, "regeneration, twice in five seconds");
        player.heal(3);
        health(helper, player, 83, 100, "the healing of others is real health");
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(1.5, 2, 1.5));
        pig.setHealth(1);
        pig.addEffect(new MobEffectInstance(MobEffects.HEAL, 1, 0));
        pig.tick();
        helper.assertValueEqual(pig.getHealth(), 5f, "a pig is not a player");
        pig.discard();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void suppliesDoWhatTheySay(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.setHealth(50);
        use(helper, hunter, Wyverncraft.HUNTING_POTION);
        health(helper, player, 85, 100, "potion");
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "the bottle is given back");
        use(helper, hunter, Wyverncraft.HUNTING_POTION);
        health(helper, player, 100, 100, "never above the maximum");

        Combat.changeStamina(player, stamina -> new Stamina(40, 50, 100, 20));
        use(helper, hunter, Wyverncraft.HUNTING_RATION);
        helper.assertValueEqual(Combat.get(player).stamina().cap(), 75f, "cap after a ration");
        player.setHealth(70);
        use(helper, hunter, Wyverncraft.CAMP_MEAL);
        health(helper, player, 120, 150, "meal");
        helper.assertTrue(Math.abs(Recovery.get(player).mealTicks() - 60_000) <= 10, "50 minutes: " + Recovery.get(player).mealTicks());
        helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BOWL)), "the bowl is given back");
        use(helper, hunter, Wyverncraft.HEARTY_MEAL);
        health(helper, player, 120, 150, "better meal");
        helper.assertTrue(Math.abs(Recovery.get(player).mealTicks() - 84_000) <= 10, "70 minutes: " + Recovery.get(player).mealTicks());

        // Nothing to heal, nothing to give back, or the weapon out: nothing is wasted.
        player.setHealth(150);
        for (var item : Wyverncraft.SUPPLIES) {
            boolean meal = item == Wyverncraft.CAMP_MEAL || item == Wyverncraft.HEARTY_MEAL;
            player.setItemInHand(InteractionHand.MAIN_HAND, item.toStack());
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertValueEqual(player.isUsingItem(), meal, "useful now: " + item.getId());
            player.stopUsingItem();
        }
        Combat.tryStart(player, CombatAction.DRAW);
        hunter.ticks(10);
        item(player, Wyverncraft.CAMP_MEAL).use(player.level(), player, InteractionHand.OFF_HAND);
        helper.assertFalse(player.isUsingItem(), "not with the weapon out");
        hunter.succeed();
    }

    private static Item item(ServerPlayer player, DeferredItem<Item> item) {
        player.setItemInHand(InteractionHand.OFF_HAND, item.toStack());
        return item.get();
    }

    @GameTest(template = "room")
    public static void suppliesCanBeCrafted(GameTestHelper helper) {
        ItemStack ration = Wyverncraft.HUNTING_RATION.toStack();
        var made = Map.of(
                Wyverncraft.HUNTING_RATION, List.of(new ItemStack(Items.BREAD), new ItemStack(Items.CARROT), new ItemStack(Items.SUGAR)),
                Wyverncraft.CAMP_MEAL, List.of(ration, new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.BOWL)),
                Wyverncraft.HEARTY_MEAL, List.of(ration, new ItemStack(Items.COOKED_MUTTON), new ItemStack(Items.RED_MUSHROOM),
                        new ItemStack(Items.SWEET_BERRIES), new ItemStack(Items.BOWL)),
                Wyverncraft.HUNTING_POTION, List.of(new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.DANDELION), new ItemStack(Items.APPLE)));
        made.forEach((item, ingredients) -> {
            var grid = CraftingInput.of(ingredients.size() == 5 ? 5 : 3, 1, ingredients);
            var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel());
            helper.assertTrue(recipe.isPresent(), "recipe of " + item.getId());
            var result = recipe.get().value().assemble(grid, helper.getLevel().registryAccess());
            helper.assertTrue(result.is(item) && result.getCount() == (item == Wyverncraft.HUNTING_RATION ? 2 : 1), "made: " + result);
        });
        helper.succeed();
    }

    /** 300 seconds under the eyes of a beast, then the next ones. */
    @GameTest(template = "room")
    public static void theHuntWearsTheStamina(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        Recovery.eatMeal(player, 100_000);
        for (int tick = 0; tick < 5999; tick++) {
            Recovery.engage(player);
            hunter.ticks(1);
        }
        helper.assertValueEqual(Combat.get(player).stamina().cap(), 150f, "just before");
        hunter.packets();
        Recovery.engage(player);
        hunter.ticks(1);
        helper.assertValueEqual(Combat.get(player).stamina(), new Stamina(125, 125, 150, 0), "after 300 seconds");
        helper.assertValueEqual(hunter.payloads(StaminaChanged.class).size(), 1, "told once");
        hunter.ticks(7000);
        helper.assertValueEqual(Combat.get(player).stamina().cap(), 125f, "out of the hunt");
        hunter.succeed();
    }

    // Harm

    @GameTest(template = "room")
    public static void everyKnownDamageHasItsProfile(GameTestHelper helper) {
        helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).holders()
                .filter(type -> !type.key().location().getNamespace().equals("probe")).forEach(type ->
                        helper.assertTrue(HarmProfiles.of(new DamageSource(type)) != HarmProfile.UNKNOWN, "no profile for " + type.key().location()));
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void absoluteHarmKillsThroughEverything(GameTestHelper helper) {
        for (String how : List.of("void", "kill", "command")) {
            var hunter = new TestHunter(helper, PLACE);
            var player = hunter.player;
            var strongest = Wyverncraft.WAYFARER_CHESTPLATE.toStack();
            strongest.set(Armour.PIECE, new ArmourPiece(1000, Map.of(Element.VOID, 100), Map.of(), Optional.empty()));
            Equipment.of(player).set(Place.CHEST, strongest);
            if (how.equals("void")) {
                hurt(hunter, player.damageSources().fellOutOfWorld(), 4);
                health(helper, player, 80, 100, "the void");
                for (int i = 0; i < 4; i++) hurt(hunter, player.damageSources().fellOutOfWorld(), 4);
            } else if (how.equals("kill")) {
                player.kill();
            } else {
                hunter.command("kill @s");
            }
            helper.assertTrue(player.isDeadOrDying(), "dead: " + how);
            hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(template = "room")
    public static void theRulesOfTheGameStillHold(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 2, 5.5));
        var blow = player.damageSources().mobAttack(zombie);
        // Right after a blow, a weaker one does nothing and a stronger one takes the difference.
        hurt(hunter, blow, 4);
        player.hurt(blow, 3);
        health(helper, player, 80, 100, "a weaker blow at once");
        player.hurt(blow, 6);
        health(helper, player, 70, 100, "a stronger one");
        player.setGameMode(GameType.CREATIVE);
        hurt(hunter, blow, 4);
        health(helper, player, 70, 100, "creative");
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        hurt(hunter, blow, 1000);
        helper.assertTrue(player.isAlive() && player.getOffhandItem().isEmpty(), "saved by the totem");
        helper.assertTrue(player.getAbsorptionAmount() == 40, "with its absorption: " + player.getAbsorptionAmount());
        player.removeAllEffects();

        // The arrow of another hunter: scale, defence and credit.
        player.setHealth(100);
        var archer = new TestHunter(helper, new BlockPos(2, 2, 2));
        var server = player.getServer();
        boolean pvp = server.isPvpAllowed();
        var arrow = new Arrow(helper.getLevel(), archer.player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        try {
            server.setPvpAllowed(false);
            hurt(hunter, player.damageSources().arrow(arrow, archer.player), 6);
            health(helper, player, 100, 100, "without PvP");
            server.setPvpAllowed(true);
            hurt(hunter, player.damageSources().arrow(arrow, archer.player), 6);
            health(helper, player, 70, 100, "an arrow");
            hurt(hunter, player.damageSources().arrow(arrow, archer.player), 60);
        } finally {
            server.setPvpAllowed(pvp);
        }
        helper.assertTrue(player.isDeadOrDying() && player.getKillCredit() == archer.player, "killed by the archer");
        zombie.discard();
        archer.leave();
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void poisonNeverKills(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        hunter.player.setHealth(12);
        hunter.player.addEffect(new MobEffectInstance(MobEffects.POISON, 1000, 0));
        patiently(hunter, 200);
        health(helper, hunter.player, 1, 100, "poisoned");
        hunter.succeed();
    }

    @GameTest(template = "room")
    public static void hungerStopsAtTheSameShare(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        var level = helper.getLevel();
        var before = level.getDifficulty();
        try {
            for (var difficulty : List.of(Difficulty.EASY, Difficulty.NORMAL)) {
                level.getServer().setDifficulty(difficulty, true);
                player.setHealth(difficulty == Difficulty.EASY ? 57 : 12);
                player.getFoodData().setFoodLevel(0);
                player.getFoodData().setSaturation(0);
                patiently(hunter, 400);
                health(helper, player, difficulty == Difficulty.EASY ? 47 : 2, 100, difficulty.getKey());
            }
        } finally {
            level.getServer().setDifficulty(before, true);
        }
        hunter.succeed();
    }

    /** Made only for the skill that does not exist yet: the guard neither stops it nor pays for it. */
    @GameTest(template = "room")
    public static void someBlowsIgnoreTheGuard(GameTestHelper helper) {
        for (var blocking : HarmProfile.Blocking.values()) {
            var hunter = TestHunter.drawn(helper, PLACE);
            hunter.asks(CombatAction.GUARD);
            hunter.ticks(10);
            var type = hunter.player.damageSources().source(SparringDummy.BLOW).typeHolder();
            hurt(hunter, new Blow(type, hunter.player.position().add(0, 0, 2), blocking), 30);
            boolean stopped = blocking == HarmProfile.Blocking.ORDINARY;
            health(helper, hunter.player, stopped ? 100 : 70, 100, blocking.name());
            helper.assertValueEqual(hunter.stamina(), stopped ? 90f : 100f, "stamina, " + blocking);
            hunter.leave();
        }
        helper.succeed();
    }

    private static final class Blow extends DamageSource implements HarmSource {
        private final HarmProfile harm;

        Blow(Holder<DamageType> type, Vec3 from, HarmProfile.Blocking blocking) {
            super(type, from);
            harm = new HarmProfile(1, Map.of(), 0, false, blocking, 20, false, true);
        }

        @Override
        public HarmProfile harm() {
            return harm;
        }
    }

    @GameTest(template = "room")
    public static void shieldsDoNothing(GameTestHelper helper) {
        var hunter = new TestHunter(helper, PLACE);
        var player = hunter.player;
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        hunter.ticks(10);
        helper.assertTrue(player.isBlocking(), "must hold the shield");
        var type = player.damageSources().source(DamageTypes.MOB_ATTACK).typeHolder();
        hurt(hunter, new DamageSource(type, player.position().add(0, 0, 2)), 4);
        health(helper, player, 80, 100, "behind a shield");
        hunter.succeed();
    }
}
