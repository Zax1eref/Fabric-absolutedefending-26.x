package net.anas.absolutedefending;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AbsoluteDefending implements ModInitializer {
    /** The level at which a threat does nothing any more. */
    public static final int MASTERED = 3;

    /** The mutations that a player has right now, from 1 to 3. Leaving the game and dying shed those that are not mastered. */
    private static final AttachmentType<Map<Threat, Integer>> GROWN = AttachmentRegistry.create(id("grown"), builder -> builder
            .syncWith(ByteBufCodecs.map(size -> new EnumMap<>(Threat.class), Threat.STREAM_CODEC, ByteBufCodecs.VAR_INT), AttachmentSyncPredicate.all()));

    /** The highest level that was ever reached against a threat. Not even death takes it away. */
    private static final AttachmentType<Map<Threat, Integer>> REMEMBERED = AttachmentRegistry.create(id("remembered"), builder -> builder
            .persistent(Codec.unboundedMap(Threat.CODEC, Codec.intRange(1, MASTERED))).copyOnDeath()
            .syncWith(ByteBufCodecs.map(size -> new EnumMap<>(Threat.class), Threat.STREAM_CODEC, ByteBufCodecs.VAR_INT), AttachmentSyncPredicate.targetOnly()));

    /** How far the body is on the way to the next level, from 0 to 1, for every threat that it is dealing with. */
    private static final AttachmentType<Map<Threat, Float>> PROGRESS = AttachmentRegistry.create(id("progress"), builder -> builder
            .syncWith(ByteBufCodecs.map(size -> new EnumMap<>(Threat.class), Threat.STREAM_CODEC, ByteBufCodecs.FLOAT), AttachmentSyncPredicate.targetOnly()));

    /** Damage that was absorbed and goes into the next hit. */
    private static final AttachmentType<Float> CHARGE = AttachmentRegistry.create(id("charge"), builder -> builder.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.all()));
    public static final float MAX_CHARGE = 20;

    private static final AttachmentType<Body> BODY = AttachmentRegistry.create(id("body"));

    @Override
    public void onInitialize() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, damage) -> {
            Threat threat = entity instanceof ServerPlayer ? Threat.of(source) : null;
            if (threat == null || level((ServerPlayer) entity, threat) < MASTERED) {
                return true;
            }
            body((ServerPlayer) entity).absorb((ServerPlayer) entity, threat, damage);
            return false;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, before, damage, blocked) -> {
            if (source.isDirect() && source.getEntity() instanceof ServerPlayer player && player != entity) {
                body(player).strike(player, entity);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            Threat threat = entity instanceof ServerPlayer ? Threat.of(source) : null;
            if (threat != null) {
                remember((ServerPlayer) entity, threat, 1);
            }
        });
        // Fabric copies the attachments to the new body in the same event
        Identifier copied = id("copied");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, copied);
        ServerPlayerEvents.AFTER_RESPAWN.register(copied, (old, player, alive) -> keepMastered(player));
        ServerPlayerEvents.JOIN.register(AbsoluteDefending::keepMastered);
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(player -> {
            if (player.isAlive() && player.hasAttached(BODY)) {
                body(player).tick(player);
            }
        }));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(Commands.literal("absolute")
                .executes(context -> show(context.getSource(), context.getSource().getPlayerOrException()))
                .then(Commands.literal("grow").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("threat", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(Threat.values()).map(Threat::getSerializedName), builder))
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, MASTERED))
                                        .executes(context -> grow(context.getSource(), StringArgumentType.getString(context, "threat"), IntegerArgumentType.getInteger(context, "level"))))))
                .then(Commands.literal("reset")
                        .executes(context -> reset(context.getSource(), List.of(context.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players()).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> reset(context.getSource(), EntityArgument.getPlayers(context, "players")))))));
    }

    /** Works on both sides. */
    public static int level(Player player, Threat threat) {
        return player.getAttachedOrElse(GROWN, Map.of()).getOrDefault(threat, 0);
    }

    /** Works on both sides, but a client only knows it about its own player. */
    public static int remembered(Player player, Threat threat) {
        return player.getAttachedOrElse(REMEMBERED, Map.of()).getOrDefault(threat, 0);
    }

    /** Works on both sides, but a client only knows it about its own player. */
    public static float progress(Player player, Threat threat) {
        return player.getAttachedOrElse(PROGRESS, Map.of()).getOrDefault(threat, 0F);
    }

    static void setProgress(ServerPlayer player, Map<Threat, Float> progress) {
        if (!progress.equals(player.getAttachedOrElse(PROGRESS, Map.of()))) {
            player.setAttached(PROGRESS, progress);
        }
    }

    /** Works on both sides. */
    public static float charge(Player player) {
        return player.getAttachedOrElse(CHARGE, 0F);
    }

    static void setCharge(ServerPlayer player, float charge) {
        player.setAttached(CHARGE, charge);
    }

    static void remember(ServerPlayer player, Threat threat, int level) {
        if (level > remembered(player, threat)) {
            player.setAttached(REMEMBERED, with(player.getAttached(REMEMBERED), threat, level));
        }
    }

    /** Whoever comes back into the world has a new body. */
    private static void keepMastered(ServerPlayer player) {
        for (Threat threat : Threat.values()) {
            if (remembered(player, threat) == MASTERED) {
                player.setAttached(GROWN, with(player.getAttached(GROWN), threat, MASTERED));
            }
        }
        applyModifiers(player);
    }

    static void setLevel(ServerPlayer player, Threat threat, int level) {
        player.setAttached(GROWN, with(player.getAttached(GROWN), threat, level));
        applyModifiers(player);
    }

    /** What is left of the damage after the body has dealt with it. */
    public static float face(ServerPlayer player, DamageSource source, float damage) {
        Threat threat = Threat.of(source);
        return threat == null || !(damage > 0) ? damage : body(player).face(player, threat, damage);
    }

    /** A projectile that is seen coming flies back to where it came from. */
    public static void throwBack(Projectile projectile, Entity player, RandomSource random, Vec3 power) {
        Entity shooter = projectile.getOwner();
        Vec3 flight = projectile.getDeltaMovement();
        if (shooter == null || shooter == player) {
            projectile.setDeltaMovement(flight.reverse());
        } else {
            // the way skeletons aim
            Vec3 way = new Vec3(shooter.getX(), shooter.getY(1 / 3.0), shooter.getZ()).subtract(projectile.position());
            projectile.setDeltaMovement(way.add(0, projectile.getGravity() > 0 ? way.horizontalDistance() * 0.2 : 0, 0).normalize().scale(flight.length()));
        }
        projectile.needsSync = true;
        if (player instanceof ServerPlayer target) {
            body(target).absorb(target, Threat.PROJECTILES, 0);
        }
    }

    static Body body(ServerPlayer player) {
        return player.getAttachedOrCreate(BODY, Body::new);
    }

    private static void applyModifiers(ServerPlayer player) {
        int bulk = 0;
        for (Threat threat : Threat.values()) {
            int level = level(player, threat);
            bulk += level;
            if (threat.attribute != null) {
                player.getAttribute(threat.attribute).addOrUpdateTransientModifier(
                        new AttributeModifier(id(threat.getSerializedName()), threat.perLevel * level, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        // no more than this, or players would not fit through doors
        player.getAttribute(Attributes.SCALE).addOrUpdateTransientModifier(new AttributeModifier(id("bulk"), Math.min(0.1, 0.02 * bulk), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static Map<Threat, Integer> with(Map<Threat, Integer> old, Threat threat, int level) {
        Map<Threat, Integer> changed = new EnumMap<>(Threat.class);
        if (old != null) {
            changed.putAll(old);
        }
        if (level == 0) {
            changed.remove(threat);
        } else {
            changed.put(threat, level);
        }
        return changed;
    }

    private static int show(CommandSourceStack source, ServerPlayer player) {
        MutableComponent text = Component.empty();
        int known = 0;
        for (Threat threat : Threat.values()) {
            int remembered = remembered(player, threat);
            if (remembered > 0) {
                int level = level(player, threat);
                text.append(known++ == 0 ? "" : "\n").append(Component.literal(threat.label() + ": ").withStyle(ChatFormatting.WHITE))
                        .append(level > 0 ? Component.literal(threat.armor.toLowerCase(Locale.ROOT) + ", level " + level + " of " + MASTERED).withStyle(ChatFormatting.GREEN)
                                : Component.literal("remembered, level " + remembered + " of " + MASTERED).withStyle(ChatFormatting.GRAY));
            }
        }
        source.sendSuccess(() -> text.getSiblings().isEmpty() ? Component.literal("Your body has not adapted to anything yet") : text, false);
        return known;
    }

    private static int grow(CommandSourceStack source, String name, int level) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        for (Threat threat : Threat.values()) {
            if (threat.getSerializedName().equals(name)) {
                body(player).grow(player, threat, level);
                return 1;
            }
        }
        source.sendFailure(Component.literal("There is no threat called " + name));
        return 0;
    }

    private static int reset(CommandSourceStack source, Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            player.removeAttached(BODY);
            player.removeAttached(GROWN);
            player.removeAttached(CHARGE);
            player.removeAttached(PROGRESS);
            player.removeAttached(REMEMBERED);
            applyModifiers(player);
        }
        source.sendSuccess(() -> Component.literal(players.size() == 1 ? "This body starts again" : players.size() + " bodies start again"), true);
        return players.size();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("absolute-defending", path);
    }
}
