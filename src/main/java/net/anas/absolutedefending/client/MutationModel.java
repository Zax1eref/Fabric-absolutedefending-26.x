package net.anas.absolutedefending.client;

import net.anas.absolutedefending.AbsoluteDefending;
import net.anas.absolutedefending.Threat;
import net.anas.absolutedefending.client.Armory.Piece;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** A player of whom only the armor can be seen. */
public final class MutationModel extends PlayerModel {
    /** What a player looks like at the moment, or nothing for one without mutations. */
    public static final RenderStateDataKey<Growth> GROWTH = RenderStateDataKey.create(() -> "absolute-defending:growth");

    /**
     * @param levels how far every mutation has grown on screen, from 0 to 3
     * @param suit   the highest of them
     * @param color  of the light on the suit: that of all mutations, one after the other
     * @param charge from 0 to 1
     */
    public record Growth(float[] levels, float suit, int color, float charge) {
    }

    /** The levels, then the charge, then the time at which that was true. */
    private static final Map<Player, float[]> SEEN = new WeakHashMap<>();
    /** Levels per tick. */
    private static final float SPEED = 0.05F;
    /** Ticks that the suit keeps the color of one mutation. */
    private static final float COLOR_TIME = 30;

    private final List<Piece> pieces;
    private final Shard.Flow flow;

    MutationModel(ModelPart root, boolean slim, List<Piece> pieces, Shard.Flow flow) {
        super(root, slim);
        this.pieces = pieces;
        this.flow = flow;
    }

    /** Lets everything grow and shrink towards what the server says. */
    public static Growth growth(Player player, float partialTicks) {
        Threat[] threats = Threat.values();
        int charge = threats.length;
        float[] seen = SEEN.computeIfAbsent(player, p -> new float[charge + 2]);
        float now = player.tickCount + partialTicks;
        float step = SPEED * Mth.clamp(now - seen[charge + 1], 0, 20);
        seen[charge + 1] = now;
        seen[charge] = Mth.approach(seen[charge], AbsoluteDefending.charge(player) / AbsoluteDefending.MAX_CHARGE, step);
        float suit = 0;
        IntList colors = new IntArrayList();
        for (Threat threat : threats) {
            int i = threat.ordinal();
            seen[i] = Mth.approach(seen[i], AbsoluteDefending.level(player, threat), step);
            suit = Math.max(suit, seen[i]);
            if (seen[i] > 0) {
                colors.add(threat.color);
            }
        }
        if (suit == 0 || ArmorSwitch.hidden()) {
            return null;
        }
        float turn = now / COLOR_TIME;
        int color = ARGB.srgbLerp(Mth.smoothstep(Mth.clamp(Mth.frac(turn) * 3 - 2, 0, 1)), colors.getInt((int) turn % colors.size()), colors.getInt((int) (turn + 1) % colors.size()));
        return new Growth(seen.clone(), suit, ARGB.opaque(color), seen[charge]);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        this.show(state.getData(GROWTH), state.ageInTicks);
    }

    /** Expects every part in its own pose. */
    void show(Growth growth, float time) {
        this.flow.time = time;
        this.flow.color = growth.color;
        this.flow.charge = growth.charge;
        for (int i = 0; i < this.pieces.size(); i++) {
            Piece piece = this.pieces.get(i);
            ModelPart part = piece.links().getFirst();
            float level = piece.threat() == null ? growth.suit : growth.levels[piece.threat().ordinal()];
            // the pieces of a level come one after the other
            float grown = Mth.clamp((level - piece.level() + 1) * 1.75F - i % 6 * 0.15F, 0, 1);
            part.visible = grown > 0;
            if (part.visible) {
                move(piece, part, time);
                float missing = (1 - grown) * (1 - grown);
                part.offsetPos(new Vector3f(piece.away()).mul(16 * missing));
                float size = Math.min(1, grown * 2);
                part.xScale *= size;
                part.yScale *= size;
                part.zScale *= size;
            }
        }
    }

    private static void move(Piece piece, ModelPart part, float time) {
        float phase = piece.phase();
        float side = part.zRot < 0 ? -1 : 1;
        switch (piece.motion()) {
            case SWAY -> {
                for (int i = 0; i < piece.links().size(); i++) {
                    ModelPart link = piece.links().get(i);
                    link.xRot += 0.05F * Mth.sin(time * 0.07F + phase - i * 0.5F);
                    link.zRot += 0.06F * Mth.sin(time * 0.05F + phase - i * 0.5F);
                }
            }
            case FLAP -> { // the whole wing around the shoulder, the feathers one after the other
                float angle = side * 0.11F * Mth.sin(time * 0.09F);
                float x = part.x - side * 1.6F;
                float y = part.y - 3.6F;
                part.x += x * Mth.cos(angle) - y * Mth.sin(angle) - x;
                part.y += x * Mth.sin(angle) + y * Mth.cos(angle) - y;
                part.zRot += angle + side * 0.05F * Mth.sin(time * 0.09F + part.zRot * side * 0.6F);
            }
            case HOVER -> part.offsetPos(new Vector3f(piece.away()).mul(0.9F + 0.9F * Mth.sin(time * 0.08F + Math.abs(part.zRot) * 2)));
            case ORBIT -> { // its place is given as a radius and a part of the circle
                float angle = Mth.TWO_PI * part.z + time * (piece.level() == 2 ? 0.035F : -0.05F);
                float radius = part.x;
                part.x = radius * Mth.sin(angle);
                part.z = radius * Mth.cos(angle);
                part.y += 0.7F * Mth.sin(time * 0.06F + angle * 2);
                part.yRot = angle;
            }
            case FLICKER -> part.yScale = 1 + 0.14F * Mth.sin(time * 0.31F + phase) + 0.08F * Mth.sin(time * 0.53F + phase * 1.7F);
            case RIPPLE -> {
                float way = Mth.frac(time * 0.03F + piece.phase() / 2.4F / 6);
                part.xScale = part.zScale = Mth.sin(way * Mth.PI);
                part.offsetPos(new Vector3f(piece.away()).mul(7 * way));
            }
            case STILL -> {
            }
        }
    }
}
