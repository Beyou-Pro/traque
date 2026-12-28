package dev.wyverncraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.wyverncraft.hub.VillageGuild;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Lets a village try its guild before its other houses, and only once. */
@Mixin(targets = "net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement$Placer")
abstract class JigsawPlacerMixin {
    @Shadow
    @Final
    private List<? super PoolElementStructurePiece> pieces;

    /** What may come next, in the order in which it is tried: a list of its own each time. */
    @ModifyExpressionValue(method = "tryPlacingChildren", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/pools/StructureTemplatePool;getShuffledTemplates(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private List<StructurePoolElement> wyverncraft$guildFirst(List<StructurePoolElement> next) {
        return VillageGuild.choose(next, pieces);
    }
}
