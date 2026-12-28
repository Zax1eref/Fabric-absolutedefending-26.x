package net.anas.absolutedefending.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.anas.absolutedefending.AbsoluteDefending;
import net.anas.absolutedefending.Threat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityMixin {
    @ModifyReturnValue(method = "deflection", at = @At("RETURN"))
    private ProjectileDeflection absolutedefending$throwBack(ProjectileDeflection deflection) {
        return (Object) this instanceof Player player && AbsoluteDefending.level(player, Threat.PROJECTILES) == AbsoluteDefending.MASTERED ? AbsoluteDefending::throwBack : deflection;
    }
}
