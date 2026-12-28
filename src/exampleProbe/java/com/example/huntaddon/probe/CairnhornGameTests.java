package com.example.huntaddon.probe;

import com.example.huntaddon.ExampleBeasts;
import com.example.huntaddon.HuntAddon;
import com.example.huntaddon.beast.Cairnhorn;
import com.example.huntaddon.beast.CairnhornMove;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.SeveredPart;
import dev.wyverncraft.beast.carving.CarveRequest;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.hunt.Contract;
import dev.wyverncraft.net.AimRequest;
import dev.wyverncraft.probe.BeastSpawningGameTests;
import dev.wyverncraft.probe.TestHunter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The great beast of the addon does all that ours does. Each test plays the ticks itself: beast, then player. */
@GameTestHolder(HuntAddon.ID)
@PrefixGameTestTemplate(false)
public final class CairnhornGameTests {
    private static final class Fight {
        final GameTestHelper helper;
        final TestHunter hunter;
        Cairnhorn beast;

        /** It looks at the hunter, this far from it. */
        Fight(GameTestHelper helper, double distance) {
            this.helper = helper;
            hunter = TestHunter.drawn(helper, new BlockPos(4, 2, 1));
            beast = ExampleBeasts.CAIRNHORN.get().create(helper.getLevel());
            Vec3 at = helper.absoluteVec(new Vec3(4.5, 2, 1.5 + distance));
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

        /** Exactly this much damage on this part, whatever its zones. */
        void wound(BeastPart part, float damage) {
            CreaturePart<?> box = beast.boxes(beast.wheel().get(place(part))).getFirst();
            beast.invulnerableTime = 0;
            beast.hurt(box, hunter.player.damageSources().playerAttack(hunter.player), damage);
        }

        int place(BeastPart part) {
            return beast.wheel().stream().map(WheelPart::name).toList().indexOf(part.name());
        }

        int shards() {
            return hunter.player.getInventory().countItem(ExampleBeasts.SHARD.get());
        }

        void carve(Entity carcass) {
            // Beside it: the beast pushes away whoever stands in it.
            hunter.player.setPos(carcass.getX() + 1.8, beast.getY(), carcass.getZ());
            Carving.answer(hunter.player, new CarveRequest(carcass.getId(), true));
            hunter.ticks(Carving.TICKS + 1);
        }

        void reload() {
            var saved = new CompoundTag();
            helper.assertTrue(beast.save(saved), "saved");
            beast.discard();
            beast = (Cairnhorn) EntityType.loadEntityRecursive(saved, helper.getLevel(), each -> each);
            helper.getLevel().addFreshEntity(beast);
            beast.tick();
        }

        void sheathe() {
            Combat.tryStart(hunter.player, CombatAction.SHEATHE);
            hunter.ticks(20);
        }

        void end() {
            beast.discard();
            hunter.leave();
            helper.succeed();
        }
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void itsHornIsAimedAt(GameTestHelper helper) {
        var fight = new Fight(helper, 3.6);
        fight.beast.setNoAi(true);
        fight.beast.tick();
        var horn = fight.beast.wheel().get(fight.place(Cairnhorn.HORN));
        helper.assertValueEqual(fight.beast.boxes(horn).size(), 1, "boxes of the horn");
        helper.assertValueEqual(Zones.of(fight.beast, horn.kind()).of(PhysicalType.CRUSHING), 80f, "a zone with a name of its own");
        Aims.answer(fight.hunter.player, new AimRequest(new Aim(fight.beast.getId(), fight.place(Cairnhorn.HORN))));
        helper.assertTrue(Aims.of(fight.hunter.player) != null, "aimed at");
        helper.assertTrue(fight.hunter.asks(CombatAction.PRIMARY) && fight.hunter.asks(CombatAction.RELEASE), "strikes");
        fight.hunter.fight(26);
        var saved = new CompoundTag();
        fight.beast.addAdditionalSaveData(saved);
        helper.assertTrue(saved.getCompound("PartDamage").getFloat("horn") > 0, "the horn is hurt: " + saved.getCompound("PartDamage"));
        fight.end();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void whatBreaksIsGivenAndRemembered(GameTestHelper helper) {
        var fight = new Fight(helper, 4);
        fight.wound(Cairnhorn.HORN, Cairnhorn.HORN.strength() - 1);
        helper.assertValueEqual(fight.shards(), 0, "not yet");
        fight.wound(Cairnhorn.HORN, 2);
        helper.assertTrue(fight.beast.isBroken(Cairnhorn.HORN) && !fight.beast.isBroken(Cairnhorn.TAIL), "the horn alone");
        helper.assertTrue(fight.shards() >= 2, "a piece of it for the hunter");
        helper.assertValueEqual(fight.beast.move(), CairnhornMove.DAZED, "move");

        fight.wound(Cairnhorn.TAIL, Cairnhorn.TAIL.strength());
        var tails = helper.getLevel().getEntitiesOfClass(SeveredPart.class, fight.beast.getBoundingBox().inflate(6));
        helper.assertValueEqual(tails.size(), 1, "tails on the ground");
        fight.sheathe();
        int before = fight.shards();
        fight.carve(tails.getFirst());
        helper.assertTrue(fight.shards() > before, "carved from the tail");
        tails.getFirst().discard();

        fight.beast.setHeight(3.3f);
        float health = fight.beast.getHealth();
        fight.reload();
        helper.assertTrue(fight.beast.isBroken(Cairnhorn.HORN) && fight.beast.isBroken(Cairnhorn.TAIL), "still broken once loaded");
        helper.assertValueEqual(fight.beast.getHealth(), health, "health once loaded");
        helper.assertTrue(Math.abs(fight.beast.getHeight() - 3.3f) < 1e-3 && fight.beast.wasStruckBy(fight.hunter.player.getUUID()), "the same one");
        fight.end();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void itsBodyIsCarved(GameTestHelper helper) {
        var fight = new Fight(helper, 3);
        fight.beast.setHealth(1);
        fight.wound(Cairnhorn.BODY, 5);
        helper.assertTrue(fight.beast.isDeadOrDying(), "dead");
        for (int i = 0; i <= Cairnhorn.SPECIES.poses().deathTicks(); i++) fight.beast.tick();
        fight.reload();
        fight.sheathe();
        for (int i = 0; i < 5; i++) fight.carve(fight.beast);
        helper.assertValueEqual(fight.shards(), Cairnhorn.SPECIES.carvings(), "carved");
        fight.end();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room", skyAccess = true)
    public static void itsAttacksHurt(GameTestHelper helper) {
        for (var move : new CairnhornMove[] {CairnhornMove.BUTT, CairnhornMove.CHARGE}) {
            var fight = new Fight(helper, move == CairnhornMove.BUTT ? 2.5 : 5.5);
            fight.beast.setTarget(fight.hunter.player);
            fight.beast.begin(move);
            for (int i = 0; i <= move.move().hitsTo() && fight.loss() == 0; i++) fight.ticks(1);
            helper.assertValueEqual(fight.loss(), move.move().damage(), "lost to " + move);
            helper.assertValueEqual(fight.hunter.stance(), move.move().heavy() ? Stance.DOWNED : Stance.DRAWN, "stance after " + move);
            fight.beast.discard();
            fight.hunter.leave();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = Wyverncraft.ID, template = "room", skyAccess = true)
    public static void itHuntsByItself(GameTestHelper helper) {
        var fight = new Fight(helper, 5.5);
        for (int i = 0; i < 400 && fight.loss() == 0; i++) fight.ticks(1);
        helper.assertTrue(fight.loss() > 0, "must have hurt the hunter");
        fight.end();
    }

    /** On the bare ground far from the rooms, where nothing else lives. */
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room", timeoutTicks = 200)
    public static void itsPlaceInTheWorldIsKnown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(BeastSpawning.habitat(ExampleBeasts.CAIRNHORN.get()) != null, "it lives somewhere");
        helper.assertValueEqual(Contract.all(level.registryAccess()).get(HuntAddon.id("cairnhorn")).species(),
                ExampleBeasts.CAIRNHORN.get(), "contract");
        BeastSpawningGameTests.at(helper, 40000, 40000, ground -> {
            helper.assertTrue(BeastSpawning.isGoodPlace(level, ground), "nobody there");
            var beast = ExampleBeasts.CAIRNHORN.get().create(level);
            beast.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
            level.addFreshEntity(beast);
            // The world counts them, a test that ticks by itself does not.
            beast.tickCount = 1;
            beast.tick();
            helper.assertFalse(BeastSpawning.isAlone(level, ground), "it told where it is");
            beast.discard();
            helper.assertTrue(BeastSpawning.isAlone(level, ground), "gone");
            helper.assertFalse(BeastSpawning.isGoodPlace(level, ground), "and its region rests");
        });
    }
}
