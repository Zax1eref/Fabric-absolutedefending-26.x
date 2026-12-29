package net.anas.absolutedefending;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a body can adapt to and what armor it forms against it. The damage type tag of the same name says what belongs to a
 * threat. The names are written into saves.
 */
public enum Threat implements StringRepresentable {
    BLOWS("Bastion plates", 0xEAF2FF, Attributes.KNOCKBACK_RESISTANCE, 0.2,
            "Blows, falling blocks and thorns", "Blows push you up to 60% less far", null),
    PROJECTILES("Guardian shields", 0xFF2440, null, 0,
            "Arrows and everything else that flies at you", "At level 3 they fly back to whoever shot them", null),
    FIRE("Flame thrusters", 0xFF7300, Attributes.BURNING_TIME, -1 / 3.0,
            "Fire, lava and hot ground", "You stop burning sooner, at level 3 at once", "Sets the enemy on fire"),
    COLD("Ice spines", 0xA8F0FF, null, 0,
            "Powder snow and frost", null, "Freezes the enemy and slows it down"),
    BLASTS("Blast shell", 0xFFB800, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1 / 3.0,
            "Everything that explodes", "Blasts push you less, at level 3 not at all", "Explodes, without breaking blocks"),
    FALLS("Recoil blades", 0x2BFF76, Attributes.JUMP_STRENGTH, 0.05,
            "Falls and flying into walls", "You jump higher", "Throws the enemy into the air"),
    AIRLESSNESS("Breather and fins", 0x00E0D0, Attributes.WATER_MOVEMENT_EFFICIENCY, 1 / 3.0,
            "Drowning and suffocation", "You swim faster", "Weakens the enemy"),
    TOXINS("Venom blades", 0xA8FF1A, null, 0,
            "Poison, wither and magic", null, "Withers the enemy"),
    LIGHTNING("Storm rods", 0x3D8CFF, Attributes.MOVEMENT_SPEED, 0.01,
            "Lightning", "You run faster", "Calls lightning onto the enemy"),
    SOUND("Resonators", 0xFF4FD0, null, 0,
            "The boom of a warden", null, "Blows the enemy away with a sonic boom"),
    HUNGER("Reactor core", 0xE8123C, null, 0,
            "Hunger", null, "Feeds you"),
    VOID("Wings of light", 0x9B42FF, null, 0,
            "The void below the world", "It lifts you out and lets you glide", "Lifts the enemy up"),
    UNKNOWN("Crown of blades", 0xFFE08A, null, 0,
            "Everything else, also from other mods", null, null);

    public static final Codec<Threat> CODEC = StringRepresentable.fromEnum(Threat::values);
    static final StreamCodec<ByteBuf, Threat> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[id], Threat::ordinal);
    private static final TagKey<DamageType> IGNORED = tag("ignored");

    private final String id = this.name().toLowerCase(Locale.ROOT);
    private final TagKey<DamageType> tag = tag(this.id);
    /** What it forms. */
    public final String armor;
    /** Of its light, as RGB. */
    public final int color;
    /** Changes by {@code perLevel} for every level of the defence. */
    final @Nullable Holder<Attribute> attribute;
    final double perLevel;
    /** What belongs to it, what else its armor does, and what a hit does once it is mastered. */
    public final String about;
    public final @Nullable String also;
    public final @Nullable String strike;

    Threat(String armor, int color, @Nullable Holder<Attribute> attribute, double perLevel, String about, @Nullable String also, @Nullable String strike) {
        this.armor = armor;
        this.color = color;
        this.attribute = attribute;
        this.perLevel = perLevel;
        this.about = about;
        this.also = also;
        this.strike = strike;
    }

    /** Null for /kill: that is not a threat but an order. */
    public static @Nullable Threat of(DamageSource source) {
        if (source.is(IGNORED)) {
            return null;
        }
        for (Threat threat : values()) {
            if (source.is(threat.tag)) {
                return threat;
            }
        }
        // a damage type of another mod that nobody has put into a tag
        return source.getDirectEntity() instanceof Projectile ? PROJECTILES : source.isDirect() && source.getDirectEntity() instanceof LivingEntity ? BLOWS : UNKNOWN;
    }

    public String label() {
        return this.name().charAt(0) + this.id.substring(1);
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    private static TagKey<DamageType> tag(String name) {
        return TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("absolute-defending", name));
    }
}
