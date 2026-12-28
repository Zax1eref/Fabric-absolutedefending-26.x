package net.anas.absolutedefending;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.EnumMap;
import java.util.Map;

/**
 * What goes on in a player's body right now: every threat is met unprepared, studied, answered with a mutation that grows
 * while the threat goes on, and forgotten by the body, but not by the memory, once it has been gone for a while.
 */
final class Body {
    /** Ticks until a new threat is understood, and one that was met before. */
    static final int STUDY = 100;
    static final int RECALL = 20;
    /** Pain speeds that up: ticks for every health point. */
    private static final int STUDY_PER_HP = 10;
    /** Damage that a mutation has to face before it grows. */
    static final float GROWTH = 10;
    /** Ticks without the threat until the mutation is shed. */
    static final int CALM = 1200;
    private static final float[] TAKEN = {1, 0.5F, 0.2F, 0};

    private static final class Reaction {
        int studied;
        float faced;
        int calm;
        int sinceAbsorbed = 10;
    }

    private final Map<Threat, Reaction> reactions = new EnumMap<>(Threat.class);

    /** Returns what is left of the damage. */
    float face(ServerPlayer player, Threat threat, float damage) {
        Reaction reaction = this.reactions.get(threat);
        if (reaction == null) {
            this.reactions.put(threat, new Reaction());
            player.level().playSound(null, player, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1, 1.4F);
            return damage;
        }
        reaction.calm = 0;
        int level = AbsoluteDefending.level(player, threat);
        if (level == 0) {
            reaction.studied += (int) (damage * STUDY_PER_HP);
        } else if ((reaction.faced += damage) >= GROWTH) {
            reaction.faced = 0;
            this.grow(player, threat, level + 1);
        }
        return damage * TAKEN[level];
    }

    /** For a threat that can no longer hurt. */
    void absorb(ServerPlayer player, Threat threat, float damage) {
        Reaction reaction = this.reactions.computeIfAbsent(threat, t -> new Reaction());
        reaction.calm = 0;
        if (reaction.sinceAbsorbed >= 10 && damage > 0) { // as often as it would have hurt
            reaction.sinceAbsorbed = 0;
            float charge = Math.min(AbsoluteDefending.MAX_CHARGE, AbsoluteDefending.charge(player) + damage);
            AbsoluteDefending.setCharge(player, charge);
            player.level().playSound(null, player, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.4F, 1 + charge / AbsoluteDefending.MAX_CHARGE);
            player.sendOverlayMessage(Component.literal("Absorbed: " + bar(charge / AbsoluteDefending.MAX_CHARGE)).withStyle(ChatFormatting.GOLD));
        }
    }

    void tick(ServerPlayer player) {
        boolean told = false;
        for (var entry : new EnumMap<>(this.reactions).entrySet()) {
            Threat threat = entry.getKey();
            Reaction reaction = entry.getValue();
            reaction.calm++;
            reaction.sinceAbsorbed++;
            if (AbsoluteDefending.level(player, threat) > 0) {
                if (reaction.calm > CALM) {
                    this.reactions.remove(threat);
                    AbsoluteDefending.setLevel(player, threat, 0);
                    sound(player, SoundEvents.BEACON_DEACTIVATE, 1.6F);
                    player.sendOverlayMessage(Component.literal("Your body sheds its " + threat.armor.replaceFirst("^an? ", "") + ", but it remembers"));
                }
                continue;
            }
            int remembered = AbsoluteDefending.remembered(player, threat);
            int needed = remembered > 0 ? RECALL : STUDY;
            if (++reaction.studied >= needed) {
                this.grow(player, threat, Math.max(1, remembered));
            } else if (!told) {
                told = true;
                player.sendOverlayMessage(Component.literal(threat.label() + (remembered > 0 ? ", remembering: " : ", studying: ") + bar(reaction.studied / (float) needed)).withStyle(ChatFormatting.RED));
            }
        }
        if (player.getY() < player.level().getMinY() && AbsoluteDefending.level(player, Threat.VOID) > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 40, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
        }
    }

    void grow(ServerPlayer player, Threat threat, int level) {
        this.reactions.computeIfAbsent(threat, t -> new Reaction());
        AbsoluteDefending.setLevel(player, threat, level);
        AbsoluteDefending.remember(player, threat, level);
        sound(player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 0.7F);
        sound(player, SoundEvents.BEACON_ACTIVATE, 1.2F + 0.3F * level);
        sparks(player, threat, 12 * level);
        player.sendOverlayMessage(Component.literal(switch (level) {
            case 1 -> "You form " + threat.armor + ": " + threat.getSerializedName() + " can only do half as much";
            case 2 -> "Your armor grows: " + threat.getSerializedName() + " can only do a fifth";
            default -> threat.label() + " cannot hurt you any more. Your next hit gives it back.";
        }).withStyle(ChatFormatting.GREEN));
    }

    /** Everything that was absorbed goes into one hit, in the way of every threat that is mastered. */
    void strike(ServerPlayer player, LivingEntity target) {
        float damage = AbsoluteDefending.charge(player);
        if (damage == 0) {
            return;
        }
        AbsoluteDefending.setCharge(player, 0); // the damage below comes back to this method
        ServerLevel level = player.level();
        target.damageCooldownTime = 0;
        target.hurtServer(level, player.damageSources().playerAttack(player), damage);
        sound(player, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1);
        sound(player, SoundEvents.TRIDENT_THUNDER.value(), 1.6F);
        for (Threat threat : Threat.values()) {
            if (AbsoluteDefending.level(player, threat) == AbsoluteDefending.MASTERED) {
                sparks(target, threat, 20);
                strike(level, player, target, threat);
            }
        }
    }

    private static void strike(ServerLevel level, ServerPlayer player, LivingEntity target, Threat threat) {
        switch (threat) {
            case FIRE -> target.igniteForSeconds(8);
            case COLD -> {
                target.setTicksFrozen(target.getTicksRequiredToFreeze() + 200);
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 200, 2), player);
            }
            case BLASTS -> level.explode(player, target.getX(), target.getY(0.5), target.getZ(), 2, Level.ExplosionInteraction.NONE);
            case FALLS -> {
                target.push(0, 0.9, 0);
                target.syncVelocity = true;
            }
            case AIRLESSNESS -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1), player);
            case TOXINS -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 1), player);
            case LIGHTNING -> {
                var bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                bolt.snapTo(target.position());
                bolt.setVisualOnly(true); // the charge has done the damage, and a real one would burn the place down
                level.addFreshEntity(bolt);
            }
            case SOUND -> {
                level.sendParticles(ParticleTypes.SONIC_BOOM, target.getX(), target.getY(0.5), target.getZ(), 1, 0, 0, 0, 0);
                sound(player, SoundEvents.WARDEN_SONIC_BOOM, 1);
                target.push(target.position().subtract(player.position()).normalize().scale(2));
                target.syncVelocity = true;
            }
            case HUNGER -> player.getFoodData().eat(6, 0.6F);
            case VOID -> target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 4), player);
            case BLOWS, PROJECTILES, UNKNOWN -> {
            }
        }
    }

    /** In the color of the threat. */
    private static void sparks(LivingEntity around, Threat threat, int count) {
        ((ServerLevel) around.level()).sendParticles(new DustParticleOptions(threat.color, 1.2F), around.getX(), around.getY(0.5), around.getZ(), count, 0.4, 0.5, 0.4, 0);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player, sound, SoundSource.PLAYERS, 1, pitch);
    }

    private static String bar(float part) {
        int full = Math.min(20, (int) (part * 20));
        return "|".repeat(full) + ".".repeat(20 - full);
    }
}
