package dev.wyverncraft.client.aim;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.CreaturePart;
import dev.wyverncraft.beast.rules.WheelPart;
import dev.wyverncraft.client.rules.Prey;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.Aims;
import dev.wyverncraft.net.AimRequest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What our own player aims at, and the creatures around that can be. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientAims {
    private ClientAims() {}

    static void choose(LocalPlayer player, Aim aim) {
        if (!aim.equals(Aims.get(player))) {
            Aims.store(player, aim);
            PacketDistributor.sendToServer(new AimRequest(aim));
        }
    }

    /** Dead, gone or too far: nothing is aimed at any more. */
    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (player != null && !Aims.get(player).equals(Aim.NONE) && Aims.of(player) == null) {
            choose(player, Aim.NONE);
        }
    }

    /** The middle of a part, as it is drawn now. */
    public static Vec3 middle(CreaturePart<?> box, float partialTick) {
        return box.getPosition(partialTick).add(0, box.getBbHeight() / 2, 0);
    }

    /** Whether something solid is between these two points. */
    static boolean isHidden(Vec3 from, Vec3 to) {
        var mc = Minecraft.getInstance();
        return mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS;
    }

    /** The creature the wheel would be about now, or null. */
    @Nullable
    static LivingEntity prey(LocalPlayer player) {
        int aimed = Aims.get(player).creatureId();
        List<Prey> around = new ArrayList<>();
        for (Entity entity : player.clientLevel.entitiesForRendering()) {
            if (entity instanceof LivingEntity creature && creature instanceof CreaturePart.Owner owner && creature.isAlive()) {
                double least = Double.MAX_VALUE;
                boolean inView = false;
                for (WheelPart part : owner.wheel()) {
                    for (CreaturePart<?> box : owner.boxes(part)) {
                        Vec3 middle = box.getBoundingBox().getCenter();
                        least = Math.min(least, box.getBoundingBox().distanceToSqr(player.position()));
                        inView |= ScreenPoint.of(middle) != null && !isHidden(player.getEyePosition(), middle);
                    }
                }
                around.add(new Prey(creature.getId(), Math.sqrt(least), inView, creature.getId() == aimed));
            }
        }
        Prey chosen = Prey.choose(around);
        return chosen != null && player.clientLevel.getEntity(chosen.id()) instanceof LivingEntity creature ? creature : null;
    }
}
