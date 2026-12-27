package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.Corvalith;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.CorvalithMove;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.vitals.Recovery;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The Corvalith. Each test plays the ticks itself: beast, then player. */
@GameTestHolder(Wyverncraft.ID)
@PrefixGameTestTemplate(false)
public final class CorvalithGameTests {
    private static final class Hunt {
        final GameTestHelper helper;
        final TestHunter hunter;
        final Corvalith beast;

        /** The beast looks at the hunter, this far from it. */
        Hunt(GameTestHelper helper, double distance) {
            this.helper = helper;
            hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 1));
            beast = Beasts.CORVALITH.get().create(helper.getLevel());
            var at = helper.absoluteVec(new Vec3(4.5, 2, 1.5 + distance));
            beast.moveTo(at.x, at.y, at.z, 180, 0);
            beast.setYBodyRot(180);
            beast.setYHeadRot(180);
            helper.getLevel().addFreshEntity(beast);
        }

        void ticks(int count) {
            for (int i = 0; i < count; i++) {
                beast.tick();
                hunter.fight(1);
            }
        }

        float loss() {
            return hunter.player.getMaxHealth() - hunter.player.getHealth();
        }

        CreaturePart<?> part(BodyPart kind) {
            for (var part : beast.getParts()) {
                if (part instanceof CreaturePart<?> ours && ours.kind() == kind) return ours;
            }
            throw new IllegalStateException("no such part");
        }

        void hit(BodyPart part, float damage) {
            beast.invulnerableTime = 0;
            part(part).hurt(hunter.player.damageSources().playerAttack(hunter.player), damage);
        }

        void end() {
            beast.discard();
            hunter.leave();
            helper.succeed();
        }
    }

    @GameTest(template = "room")
    public static void kickHurtsInFront(GameTestHelper helper) {
        var hunt = new Hunt(helper, 2.5);
        hunt.beast.begin(CorvalithMove.KICK);
        hunt.ticks(CorvalithMove.KICK.move().hitsFrom() - 1);
        helper.assertValueEqual(hunt.loss(), 0f, "loss before the kick");
        hunt.ticks(4);
        helper.assertValueEqual(hunt.loss(), CorvalithMove.KICK.move().damage(), "loss");
        helper.assertValueEqual(hunt.hunter.stance(), Stance.DRAWN, "a kick throws nobody");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void pounceReachesAndThrows(GameTestHelper helper) {
        var hunt = new Hunt(helper, 5.5);
        hunt.beast.setTarget(hunt.hunter.player);
        hunt.beast.begin(CorvalithMove.POUNCE);
        hunt.ticks(CorvalithMove.LEAP_TICK + 6);
        helper.assertTrue(hunt.beast.getY() > hunt.hunter.player.getY() + 1, "must be in the air");
        for (int i = 0; i < 16 && hunt.loss() == 0; i++) hunt.ticks(1);
        helper.assertValueEqual(hunt.loss(), CorvalithMove.POUNCE.move().damage(), "loss");
        helper.assertValueEqual(hunt.hunter.stance(), Stance.DOWNED, "stance");
        hunt.ticks(20);
        helper.assertTrue(hunt.beast.onGround(), "must have landed");
        hunt.end();
    }

    /** Health lost to one attack: bare, with the whole Wayfarer set, behind a guard, and then the stamina that the guard cost. */
    @GameTest(template = "room")
    public static void whatEachAttackTakes(GameTestHelper helper) {
        check(helper, CorvalithMove.KICK, 2.5, 30, 20.5128f, 0, 10);
        check(helper, CorvalithMove.SWEEP, 2.5, 35, 23.9316f, 3.5f, 25);
        check(helper, CorvalithMove.POUNCE, 5.5, 55, 37.6068f, 11, 40);
        // 25 of it physical and 15 of the void, that this set neither stops nor fears.
        check(helper, CorvalithMove.SHARDS, 4, 40, 32.0940f, 4, 25);
        check(helper, CorvalithMove.STUMP_SWEEP, 2.5, 15, 10.2564f, 0, 10);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, CorvalithMove move, double distance, float bare, float armoured, float guarded, float cost) {
        for (int i = 0; i < 3; i++) {
            var hunt = new Hunt(helper, distance);
            var player = hunt.hunter.player;
            if (i == 1) {
                Wyverncraft.ARMOUR.forEach(piece -> Equipment.of(player).set(Place.of(piece.toStack()), piece.toStack()));
            }
            hunt.beast.setTarget(player);
            hunt.beast.begin(move);
            if (i == 2) hunt.hunter.asks(CombatAction.GUARD);
            for (int tick = 0; tick < move.move().hitsTo() + 1; tick++) {
                hunt.ticks(1);
            }
            String how = move + List.of(" bare", " armoured", " guarded").get(i);
            float expected = i == 0 ? bare : i == 1 ? armoured : guarded;
            helper.assertTrue(Math.abs(hunt.loss() - expected) < 1e-3, how + ": lost " + hunt.loss() + ", not " + expected);
            helper.assertValueEqual(hunt.hunter.stamina(), i == 2 ? 100 - cost : 100f, "stamina, " + how);
            helper.assertTrue(Recovery.get(player).engagedTicks() > 0, "in the hunt, " + how);
            hunt.beast.discard();
            hunt.hunter.leave();
        }
    }

    @GameTest(template = "room")
    public static void aBrokenTailStaggersAndIsRemembered(GameTestHelper helper) {
        var hunt = new Hunt(helper, 5);
        float zone = 45 / 50f;
        hunt.hit(BodyPart.TAIL, (Corvalith.TAIL_STRENGTH - 5) / zone);
        helper.assertFalse(hunt.beast.isTailBroken(), "not yet");
        hunt.hit(BodyPart.BODY, 30);
        helper.assertFalse(hunt.beast.isTailBroken(), "only the tail counts");
        hunt.hit(BodyPart.TAIL, 10);
        helper.assertTrue(hunt.beast.isTailBroken(), "broken");
        helper.assertValueEqual(hunt.beast.move(), CorvalithMove.STAGGER, "move");
        var saved = new CompoundTag();
        hunt.beast.addAdditionalSaveData(saved);
        var loaded = Beasts.CORVALITH.get().create(helper.getLevel());
        loaded.readAdditionalSaveData(saved);
        helper.assertTrue(loaded.isTailBroken(), "still broken once loaded");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void itHuntsByItself(GameTestHelper helper) {
        var hunt = new Hunt(helper, 5.5);
        for (int i = 0; i < 400 && hunt.loss() == 0; i++) hunt.ticks(1);
        helper.assertTrue(hunt.loss() > 0, "must have hurt the hunter");
        hunt.end();
    }

    @GameTest(template = "room")
    public static void itRunsAwayOnce(GameTestHelper helper) {
        var hunt = new Hunt(helper, 4);
        hunt.beast.setTarget(hunt.hunter.player);
        hunt.beast.setHealth(100);
        boolean ran = false;
        for (int i = 0; i < 100 && !ran; i++) {
            hunt.ticks(1);
            ran = hunt.beast.isFleeing();
        }
        helper.assertTrue(ran, "must run away");
        hunt.hunter.player.setInvulnerable(true);
        hunt.ticks(130);
        for (int i = 0; i < 100; i++) {
            helper.assertFalse(hunt.beast.isFleeing(), "only once");
            hunt.ticks(1);
        }
        hunt.end();
    }

    @GameTest(template = "room")
    public static void theGreatswordHurtsItOnceAndItLeavesItsFeathers(GameTestHelper helper) {
        var hunt = new Hunt(helper, 2.6);
        hunt.hunter.asks(CombatAction.SECONDARY);
        hunt.hunter.ticks(20);
        float lost = hunt.beast.getMaxHealth() - hunt.beast.getHealth();
        helper.assertTrue(lost > 0 && lost < 20, "one sweep, not one for each part: " + lost);
        hunt.beast.setHealth(1);
        hunt.hit(BodyPart.HEAD, 10);
        helper.assertTrue(hunt.beast.isDeadOrDying(), "must die");
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, hunt.beast.getBoundingBox().inflate(3));
        helper.assertTrue(drops.stream().anyMatch(drop -> drop.getItem().is(Items.FEATHER)), "feathers");
        drops.forEach(ItemEntity::discard);
        hunt.end();
    }
}
