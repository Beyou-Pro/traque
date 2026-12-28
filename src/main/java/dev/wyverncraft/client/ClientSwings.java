package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Knockdowns;
import dev.wyverncraft.combat.Swings;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stance;
import dev.wyverncraft.net.AttackAnswer;
import dev.wyverncraft.net.AttackRequest;
import dev.wyverncraft.net.Impact;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The mouse with the weapon in hand. Attacks start at once on this client, then follow the answer of the server. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class ClientSwings {
    /** Blocks that open or switch without having a menu. */
    private static final TagKey<Block> USABLE_WITH_WEAPON_OUT =
            TagKey.create(Registries.BLOCK, Wyverncraft.id("usable_with_weapon_out"));

    private ClientSwings() {}

    public static boolean isWeaponOut(LocalPlayer player) {
        return player != null && !CombatRules.canUseItems(Combat.get(player));
    }

    /** Takes the clicks before the game turns them into its own attacks and uses. */
    @SubscribeEvent
    static void onBeforeTick(ClientTickEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && Knockdowns.isDown(mc.player)) {
            ClientCombat.consumeAll(mc.options.keyAttack);
            ClientCombat.consumeAll(mc.options.keyUse);
            return;
        }
        boolean weaponOut = isWeaponOut(mc.player);
        if (weaponOut && mc.gameMode.isDestroying()) {
            mc.gameMode.stopDestroyBlock();
        }
        if (!weaponOut && (mc.player == null || !drawsByClick(mc))) {
            return;
        }
        if (ClientCombat.consumeAll(mc.options.keyAttack)) {
            ClientActions.pressLeft(mc.player);
        }
        if (weaponOut && !isAimingAtUsableBlock(mc) && ClientCombat.consumeAll(mc.options.keyUse)) {
            ClientActions.pressRight(mc.player);
        }
    }

    /** With the weapon on the back, the left button hits and mines as usual, unless there is nothing in the hand to do it with. */
    private static boolean drawsByClick(Minecraft mc) {
        return Combat.canFight(mc.player) && mc.player.getMainHandItem().isEmpty()
                && (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK);
    }

    /** The game repeats a held right click, so stopping the first one is not enough. */
    @SubscribeEvent
    static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (Knockdowns.isDown(mc.player) || event.isUseItem() && isWeaponOut(mc.player)
                && (holdsRight(Combat.get(mc.player)) || !isAimingAtUsableBlock(mc))) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** Whether the use key would open or switch what the player looks at, even with the weapon out. */
    public static boolean isAimingAtUsableBlock(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS
                || mc.player.isSecondaryUseActive()) {
            return false;
        }
        var block = mc.level.getBlockState(hit.getBlockPos());
        return block.is(USABLE_WITH_WEAPON_OUT) || block.getMenuProvider(mc.level, hit.getBlockPos()) != null;
    }

    /** Whether the player asks to walk. */
    static boolean isMoving(LocalPlayer player) {
        var keys = player.input;
        return keys.up != keys.down || keys.left != keys.right;
    }

    static boolean tryStart(LocalPlayer player, CombatAction action) {
        boolean moving = isMoving(player);
        CombatState next = Swings.start(player, action, moving);
        if (next == Combat.get(player)) {
            return false;
        }
        begin(player, next);
        ClientActions.sent(next);
        PacketDistributor.sendToServer(new AttackRequest(action, player.getYRot(), moving));
        return true;
    }

    /** Also used when a move goes on into another one by itself. */
    static void begin(LocalPlayer player, CombatState state) {
        // The same charge, with more power in it.
        if (state.isCharging() && state.isSameMove(Combat.get(player))) {
            Combat.store(player, state);
            return;
        }
        Swings.aim(player, state, player.getYRot());
        Combat.store(player, state);
        PlayerAnimations.playFor(player, state);
    }

    /** Whether the present charge needs the left button to stay down. */
    static boolean holdsLeft(CombatState state) {
        return state.held() != null && state.held().button() != CombatAction.SECONDARY;
    }

    static boolean holdsRight(CombatState state) {
        return state.held() != null && state.held().button() != CombatAction.PRIMARY;
    }

    /** Ends the charge or the guard that nothing holds any more, as soon as the rules allow it. */
    static void letGo(LocalPlayer player, boolean leftHeld, boolean rightHeld, boolean guardHeld) {
        CombatState state = Combat.get(player);
        if (holdsLeft(state) && !leftHeld || holdsRight(state) && !rightHeld) {
            tryStart(player, CombatAction.RELEASE);
        } else if (state.isCharging() && Minecraft.getInstance().options.keySprint.isDown()) {
            tryStart(player, CombatAction.SLIDE);
        } else if (state.stance() == Stance.GUARDING && !guardHeld
                && state.ticks() >= CombatRules.GUARD_MIN_TICKS + ClientActions.REST_TICKS) {
            tryStart(player, CombatAction.LOWER);
        }
    }

    /** The attack itself carries the player forward, a heavy blow backwards. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            Swings.push(player);
            Knockdowns.push(player);
        }
    }

    /** What follows can depend on whether the attack hurt somebody. */
    public static void onImpact(Impact message) {
        var player = Minecraft.getInstance().player;
        if (player != null && Combat.get(player).attack() != null && Combat.get(player).move().equals(message.move())) {
            Combat.store(player, Combat.get(player).withLanded());
        }
        CameraKick.onImpact(message);
        if (player != null && EffectsConfig.stopsOnHit()) {
            PlayerAnimations.stopFor(player, WeaponLooks.of(player).stop(message.move()));
        }
    }

    public static void onAnswer(AttackAnswer message) {
        var player = Minecraft.getInstance().player;
        if (!ClientActions.answered() || player == null) {
            return;
        }
        CombatState mine = Combat.get(player);
        CombatState real = message.state();
        if (!message.accepted() || !ClientActions.wasPredicted(real)) {
            if (!mine.isSameMove(real)) {
                PlayerAnimations.stop(player);
            }
            ClientCombat.adopt(player, real);
        } else if (mine.stance() == real.stance()) {
            // Already swinging here: keep our own clock, take what the server decided.
            Swings.correct(player, message.yaw());
            Combat.store(player, real.at(mine.ticks()));
            if (!mine.isSameMove(real)) {
                PlayerAnimations.playFor(player, real);
            }
        }
    }

    @SubscribeEvent
    static void onMovementInput(MovementInputUpdateEvent event) {
        CombatState state = Combat.get(event.getEntity());
        var input = event.getInput();
        if (state.isSliding() && input.jumping && event.getEntity() instanceof LocalPlayer player) {
            tryStart(player, CombatAction.RELEASE);
        }
        if (CombatRules.isRooted(state)) {
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
            // Sneaking would hold a thrown player back at the edge of a block.
            input.shiftKeyDown &= !Knockdowns.isDown(event.getEntity());
        }
    }
}
