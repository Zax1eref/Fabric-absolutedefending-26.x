package net.anas.absolutedefending.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.anas.absolutedefending.AbsoluteDefending;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** After armour, enchantments and effects, before golden hearts. */
    @ModifyExpressionValue(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float absolutedefending$face(float damage, @Local(argsOnly = true) DamageSource source) {
        return (Object) this instanceof ServerPlayer player ? AbsoluteDefending.face(player, source, damage) : damage;
    }
}
