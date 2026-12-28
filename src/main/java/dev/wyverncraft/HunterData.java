package dev.wyverncraft;

import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.beast.carving.Carving;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swing;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.vitals.Recovery;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** What the game keeps about each player for us. The names are in the saved worlds. */
public final class HunterData {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    /** What the player wears besides armour. Copied after a death only when the game keeps the inventory. */
    public static final Supplier<AttachmentType<Equipment>> EQUIPMENT =
            ATTACHMENTS.register("equipment", () -> AttachmentType.builder(Equipment::new).serialize(Equipment.SAVED).build());

    /** Back to full stamina after a death. */
    public static final Supplier<AttachmentType<CombatState>> COMBAT =
            ATTACHMENTS.register("combat", () -> AttachmentType.builder(() -> CombatState.INITIAL)
                    .serialize(Combat.SAVED, state -> !state.stamina().equals(Stamina.FULL)).build());

    /** Red health, meal and hunt. Lost at death. */
    public static final Supplier<AttachmentType<Vitals>> VITALS =
            ATTACHMENTS.register("vitals", () -> AttachmentType.builder(() -> Vitals.RESTED)
                    .serialize(Recovery.CODEC, vitals -> !vitals.equals(Vitals.RESTED)).build());

    /** Flat unit vector of the last roll, zero before the first one. Not saved. */
    public static final Supplier<AttachmentType<Vec3>> ROLL_DIRECTION =
            ATTACHMENTS.register("roll_direction", () -> AttachmentType.builder(() -> Vec3.ZERO).build());

    /** The last attack. Not saved. */
    public static final Supplier<AttachmentType<Swing>> SWING =
            ATTACHMENTS.register("swing", () -> AttachmentType.builder(() -> new Swing(0)).build());

    /** The part the player aims at. Not saved. */
    public static final Supplier<AttachmentType<Aim>> AIM =
            ATTACHMENTS.register("aim", () -> AttachmentType.builder(() -> Aim.NONE).build());

    /** What the player is carving. Not saved. */
    public static final Supplier<AttachmentType<Carving.Work>> CARVING =
            ATTACHMENTS.register("carving", () -> AttachmentType.builder(() -> Carving.Work.NONE).build());

    /** All that is worn, added up. Not saved: see {@link Armour#worn}. */
    public static final Supplier<AttachmentType<Armour.Known>> WORN =
            ATTACHMENTS.register("worn", () -> AttachmentType.builder(() -> Armour.Known.NOTHING).build());

    /** What the player earned for the skills that wait for it. Lost at death, and not saved. */
    public static final Supplier<AttachmentType<SkillTimers>> SKILL_TIMERS =
            ATTACHMENTS.register("skill_timers", () -> AttachmentType.builder(() -> SkillTimers.NONE).build());

    private HunterData() {}

    static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
