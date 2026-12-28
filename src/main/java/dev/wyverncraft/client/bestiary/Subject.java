package dev.wyverncraft.client.bestiary;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BeastSpawning;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.bestiary.BeastPage;
import dev.wyverncraft.client.aim.PartWheel;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.hunt.Contract;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** One species in the bestiary: what the book says of it, and one of its kind to draw, that is in no world. */
final class Subject {
    private static final String LEFT = "left_", RIGHT = "right_", ADVICE = ".advice";
    /** The boxes that can be hit stop a little before the horns and the claws. */
    private static final float ROOM = 1.12f;

    /**
     * A line of the table of the parts.
     *
     * @param part one of them when both sides are the same
     */
    record Row(Component name, BeastPart part, HitZones zones) {}

    /**
     * Something to be afraid of.
     *
     * @param strikes every blow that one hunter can take from it
     * @param advice  how it shows and how to avoid it, or null when nobody has written it
     */
    record Attack(Component name, List<BeastMove> strikes, @Nullable Component advice) {
        float damage() {
            return (float) strikes.stream().mapToDouble(BeastMove::damage).sum();
        }
    }

    final EntityType<?> species;
    /** What the server tells of it, or null when it was never observed. */
    @Nullable
    final BeastPage page;
    final boolean known;
    /** Of its easiest contract, 0 without one. */
    final int stars;
    final List<Row> rows;
    /** The most dangerous first. */
    final List<Attack> attacks;
    private final GreatBeast<?, ?> beast;
    /** On the ground, from its feet to the middle of all of it: a long tail does not push it aside. */
    private final Vec3 middle;
    /** In blocks: its height, and the most that it covers while it turns. */
    private final float tall, wide;

    private Subject(GreatBeast<?, ?> beast) {
        this.beast = beast;
        species = beast.getType();
        page = ClientBestiary.page(species);
        known = page != null;
        stars = Contract.all(beast.registryAccess()).stream().filter(contract -> contract.species() == species).mapToInt(Contract::stars).min().orElse(0);
        rows = rows(beast);
        attacks = attacks(beast);
        beast.setHeight(beast.species().size().ordinary());
        AABB all = Arrays.stream(beast.getParts()).map(Entity::getBoundingBox).reduce(AABB::minmax).orElseGet(beast::getBoundingBox).move(beast.position().reverse());
        middle = new Vec3(all.getCenter().x, 0, all.getCenter().z);
        tall = (float) Math.max(beast.getHeight(), all.maxY) * ROOM;
        wide = (float) Math.hypot(all.getXsize(), all.getZsize()) * ROOM;
    }

    /** Those that live somewhere, and those that the player knows, the least dangerous first. */
    static List<Subject> all(ClientLevel level) {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(type -> BeastSpawning.habitat(type) != null || ClientBestiary.knows(type))
                .map(type -> type.create(level) instanceof GreatBeast<?, ?> beast ? new Subject(beast) : null).filter(Objects::nonNull)
                .sorted(Comparator.<Subject>comparingInt(subject -> subject.stars).thenComparing(subject -> BuiltInRegistries.ENTITY_TYPE.getKey(subject.species)))
                .toList();
    }

    /** The left and the right are a single line when nothing sets them apart and when there is a word for both. */
    private static List<Row> rows(GreatBeast<?, ?> beast) {
        List<Row> rows = new ArrayList<>();
        for (BeastPart part : beast.species().parts()) {
            Component name = PartWheel.name(beast.getType(), part.name());
            BeastPart twin = part.name().startsWith(LEFT) ? beast.species().part(RIGHT + part.name().substring(LEFT.length()))
                    : part.name().startsWith(RIGHT) ? beast.species().part(LEFT + part.name().substring(RIGHT.length())) : null;
            if (twin != null && twin.kind().equals(part.kind()) && twin.strength() == part.strength() && (twin.severed() == null) == (part.severed() == null)) {
                Component both = PartWheel.name(beast.getType(), part.name().substring(part.name().indexOf('_') + 1) + "s");
                if (both.getContents() instanceof TranslatableContents text && Language.getInstance().has(text.getKey())) {
                    if (part.name().startsWith(RIGHT)) {
                        continue;
                    }
                    name = both;
                }
            }
            rows.add(new Row(name, part, Zones.of(beast, part.kind())));
        }
        return rows;
    }

    /** Those with an advice, or else all of them. The left and the right are a single one when there is a word for both. */
    private static List<Attack> attacks(GreatBeast<?, ?> beast) {
        String species = BuiltInRegistries.ENTITY_TYPE.getKey(beast.getType()).toLanguageKey("beast_move") + ".";
        Map<String, Attack> attacks = new LinkedHashMap<>();
        for (BeastAction move : beast.species().moves()) {
            if (move.strikes().isEmpty()) {
                continue;
            }
            String name = move.toString().toLowerCase(Locale.ROOT), both = name.startsWith(LEFT) || name.startsWith(RIGHT) ? name.substring(name.indexOf('_') + 1) : name;
            String key = Language.getInstance().has(species + both) ? both : name;
            attacks.putIfAbsent(key, new Attack(Component.translatableWithFallback(species + key, key.replace('_', ' ')), move.strikes(),
                    Language.getInstance().has(species + key + ADVICE) ? Component.translatable(species + key + ADVICE) : null));
        }
        boolean advised = attacks.values().stream().anyMatch(attack -> attack.advice() != null);
        return attacks.values().stream().filter(attack -> !advised || attack.advice() != null)
                .sorted(Comparator.comparingDouble(Attack::damage).reversed()).toList();
    }

    GreatBeast<?, ?> beast() {
        return beast;
    }

    List<HitZones> zones() {
        return rows.stream().map(Row::zones).toList();
    }

    /** It breathes. */
    void tick() {
        beast.tickCount++;
    }

    /**
     * Draws it in this place, its feet a little above the bottom.
     *
     * @param turn in degrees, 0 to face the reader
     */
    void draw(GuiGraphics graphics, int left, int top, int width, int height, float turn) {
        beast.yBodyRot = beast.yHeadRot = 180 + turn;
        beast.yBodyRotO = beast.yHeadRotO = beast.yBodyRot;
        beast.setYRot(beast.yBodyRot);
        beast.yRotO = beast.yBodyRot;
        float scale = Math.min(height * 0.86f / tall, width / wide);
        graphics.enableScissor(left, top, left + width, top + height);
        graphics.pose().pushPose();
        // So that no part of it goes behind the page.
        graphics.pose().translate(0, 0, 100);
        if (!known) {
            graphics.flush();
            RenderSystem.setShaderColor(0, 0, 0, 1);
        }
        var seen = new Quaternionf().rotateZ(Mth.PI).rotateX(-8 * Mth.DEG_TO_RAD);
        InventoryScreen.renderEntityInInventory(graphics, left + width / 2f, top + height * 0.88f, scale,
                seen.transform(middle.yRot(-beast.yBodyRot * Mth.DEG_TO_RAD).reverse().toVector3f()), seen, null, beast);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        graphics.pose().popPose();
        graphics.disableScissor();
    }
}
