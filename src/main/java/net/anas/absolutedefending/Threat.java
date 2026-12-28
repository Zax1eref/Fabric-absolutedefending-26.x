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
    BLOWS("bastion plates", 0xEAF2FF, Attributes.KNOCKBACK_RESISTANCE, 0.2),
    PROJECTILES("guardian shields", 0xFF2440, null, 0),
    FIRE("flame thrusters", 0xFF7300, Attributes.BURNING_TIME, -1 / 3.0),
    COLD("ice spines", 0xA8F0FF, null, 0),
    BLASTS("a blast shell", 0xFFB800, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1 / 3.0),
    FALLS("recoil blades", 0x2BFF76, Attributes.JUMP_STRENGTH, 0.05),
    AIRLESSNESS("a breather and fins", 0x00E0D0, Attributes.WATER_MOVEMENT_EFFICIENCY, 1 / 3.0),
    TOXINS("venom blades", 0xA8FF1A, null, 0),
    LIGHTNING("storm rods", 0x3D8CFF, Attributes.MOVEMENT_SPEED, 0.01),
    SOUND("resonators", 0xFF4FD0, null, 0),
    HUNGER("a reactor core", 0xE8123C, null, 0),
    VOID("wings of light", 0x9B42FF, null, 0),
    UNKNOWN("a crown of blades", 0xFFE08A, null, 0);

    public static final Codec<Threat> CODEC = StringRepresentable.fromEnum(Threat::values);
    static final StreamCodec<ByteBuf, Threat> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[id], Threat::ordinal);
    private static final TagKey<DamageType> IGNORED = tag("ignored");

    private final String id = this.name().toLowerCase(Locale.ROOT);
    private final TagKey<DamageType> tag = tag(this.id);
    /** What it forms, as it is called in messages. */
    final String armor;
    /** Of its light, as RGB. */
    public final int color;
    /** Changes by {@code perLevel} for every level of the defence. */
    final @Nullable Holder<Attribute> attribute;
    final double perLevel;

    Threat(String armor, int color, @Nullable Holder<Attribute> attribute, double perLevel) {
        this.armor = armor;
        this.color = color;
        this.attribute = attribute;
        this.perLevel = perLevel;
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

    String label() {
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
