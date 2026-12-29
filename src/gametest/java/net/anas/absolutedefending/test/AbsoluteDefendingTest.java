package net.anas.absolutedefending.test;

import net.anas.absolutedefending.AbsoluteDefending;
import net.anas.absolutedefending.Threat;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.stream.Collectors;

import static net.anas.absolutedefending.Threat.*;

public class AbsoluteDefendingTest {
    /** A damage type that is added to the game and forgotten in the tags fails here. */
    @GameTest
    public void everyDamageTypeIsSorted(GameTestHelper helper) {
        equal(helper, helper.getLevel().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).listElements().filter(type -> {
            Threat threat = Threat.of(new DamageSource(type));
            return threat == null || threat == UNKNOWN;
        }).map(type -> type.key().identifier().getPath()).sorted().collect(Collectors.joining(" ")), "generic generic_kill outside_border");
        helper.succeed();
    }

    /** All four stages, that the second time is faster, and that what is mastered stays. */
    @GameTest(maxTicks = 1700)
    public void bodyAdaptsAndReverts(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var cactus = player.damageSources().cactus();
        equal(helper, hurt(player, cactus, 4), 4F);
        equal(helper, hurt(player, cactus, 4), 4F); // pain counts for 40 of 100 ticks
        equal(helper, level(player, BLOWS), 0);
        helper.runAfterDelay(50, () -> equal(helper, level(player, BLOWS), 0));
        helper.runAfterDelay(65, () -> {
            equal(helper, level(player, BLOWS), 1);
            equal(helper, hurt(player, player.damageSources().fall(), 4), 4F); // no help against anything else
            equal(helper, hurt(player, cactus, 10), 5F);
            equal(helper, level(player, BLOWS), 2);
            equal(helper, hurt(player, cactus, 10), 2F);
            equal(helper, level(player, BLOWS), 3);
            equal(helper, hurt(player, cactus, 1000), 0F);
            near(helper, player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.6);
            near(helper, player.getAttributeValue(Attributes.SCALE), 1.06);
            equal(helper, hurt(player, player.damageSources().genericKill(), 10), 10F);

            // the 20 that were absorbed come back with the next hit
            Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 1, 1, 1);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            zombie.setHealth(100);
            zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
            zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            equal(helper, zombie.getHealth(), 79F);
            zombie.damageCooldownTime = 0;
            zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
            equal(helper, zombie.getHealth(), 78F);
        });
        helper.runAfterDelay(1200, () -> equal(helper, level(player, FALLS), 1));
        helper.runAfterDelay(1300, () -> {
            equal(helper, level(player, FALLS), 0);
            near(helper, player.getAttributeValue(Attributes.JUMP_STRENGTH), 0.42);
            equal(helper, hurt(player, player.damageSources().fall(), 4), 4F);
            equal(helper, level(player, BLOWS), 3);
            equal(helper, hurt(player, cactus, 1000), 0F);
        });
        helper.runAfterDelay(1325, () -> {
            equal(helper, level(player, FALLS), 1);
            done(helper, player);
        });
    }

    @GameTest
    public void deathTeaches(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(helper, player, "fire");
        hurt(player, player.damageSources().explosion(null), 1000);
        equal(helper, player.isDeadOrDying(), true);
        ServerPlayer next = helper.getLevel().getServer().getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        equal(helper, AbsoluteDefending.remembered(next, BLASTS), 1);
        equal(helper, level(next, BLASTS), 0);
        equal(helper, level(next, FIRE), 3); // mastered for ever
        near(helper, next.getAttributeValue(Attributes.BURNING_TIME), 0);
        equal(helper, run(helper, next, "absolute grow falls 2"), 1);
        double jump = next.getAttributeValue(Attributes.JUMP_STRENGTH);
        // the way back from the End
        ServerPlayer back = helper.getLevel().getServer().getPlayerList().respawn(next, true, net.minecraft.world.entity.Entity.RemovalReason.CHANGED_DIMENSION);
        equal(helper, level(back, FALLS), 2);
        near(helper, back.getAttributeValue(Attributes.JUMP_STRENGTH), jump);
        done(helper, back);
    }

    @GameTest
    public void arrowsFlyBack(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(helper, player, "projectiles");
        Vec3 here = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
        player.snapTo(here);
        Zombie shooter = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 1, 1, 6);
        Arrow arrow = new Arrow(helper.getLevel(), shooter, new ItemStack(Items.ARROW), null);
        arrow.setPos(here.add(0, 1, 2));
        arrow.setDeltaMovement(0, 0, -1.5);
        helper.getLevel().addFreshEntity(arrow);
        helper.succeedWhen(() -> {
            equal(helper, player.getHealth(), player.getMaxHealth());
            equal(helper, shooter.getHealth() < shooter.getMaxHealth(), true);
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    @GameTest
    public void theVoidLetsGo(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        master(helper, player, "void");
        player.snapTo(player.getX(), helper.getLevel().getMinY() - 100, player.getZ());
        helper.runAfterDelay(2, () -> {
            equal(helper, player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION), true);
            equal(helper, player.getHealth(), player.getMaxHealth());
            done(helper, player);
        });
    }

    @GameTest
    public void commandsAnswer(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        equal(helper, run(helper, player, "absolute"), 0);
        master(helper, player, "fire");
        near(helper, player.getAttributeValue(Attributes.BURNING_TIME), 0);
        equal(helper, run(helper, player, "absolute"), 1);
        equal(helper, run(helper, player, "absolute reset"), 1);
        equal(helper, run(helper, player, "absolute"), 0);
        near(helper, player.getAttributeValue(Attributes.BURNING_TIME), 1);
        near(helper, player.getAttributeValue(Attributes.SCALE), 1);
        done(helper, player);
    }

    private static void master(GameTestHelper helper, ServerPlayer player, String threat) {
        equal(helper, run(helper, player, "absolute grow " + threat + " 3"), 1);
    }

    private static int run(GameTestHelper helper, ServerPlayer player, String command) {
        try {
            var source = player.createCommandSourceStack().withPermission(helper.getLevel().getServer().createCommandSourceStack().permissions());
            return helper.getLevel().getServer().getCommands().getDispatcher().execute(command, source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw helper.assertionException(e.getMessage());
        }
    }

    private static int level(ServerPlayer player, Threat threat) {
        return AbsoluteDefending.level(player, threat);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().invulnerable = false;
        player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** The health that this costs a player who is well and not protected by an earlier blow. */
    private static float hurt(ServerPlayer player, DamageSource source, float damage) {
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), source, damage);
        return player.getMaxHealth() - player.getHealth();
    }

    private static void near(GameTestHelper helper, double found, double wanted) {
        if (Math.abs(found - wanted) > 1e-3) {
            throw helper.assertionException(Component.literal("found " + found + ", wanted " + wanted));
        }
    }

    private static void equal(GameTestHelper helper, Object found, Object wanted) {
        if (found instanceof Float a && wanted instanceof Float b ? Math.abs(a - b) > 1e-3 : !found.equals(wanted)) {
            throw helper.assertionException(Component.literal("found " + found + ", wanted " + wanted));
        }
    }
}
