package net.anas.absolutedefending.client;

import net.anas.absolutedefending.Threat;
import net.anas.absolutedefending.client.Shard.Flow;
import net.anas.absolutedefending.client.Shard.Panel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import static net.anas.absolutedefending.Threat.*;
import static net.anas.absolutedefending.client.Armory.Motion.*;
import static net.anas.absolutedefending.client.Shard.Panel.*;

/** Every piece of armor that a body can grow, and where it sits. */
final class Armory {
    enum Motion {
        STILL, SWAY, FLAP, HOVER, ORBIT, FLICKER, RIPPLE
    }

    /**
     * A piece in the finished model.
     *
     * @param threat null for the suit that comes with every mutation
     * @param away   the direction from which it flies in
     * @param links  the parts that it bends at, the first one being the piece itself
     */
    record Piece(@Nullable Threat threat, int level, Motion motion, Vector3f away, float phase, List<ModelPart> links) {
    }

    private final Flow flow;
    private final boolean glow;
    private final Map<String, Map<String, ModelPart>> bones = new HashMap<>();
    private final List<Piece> pieces = new ArrayList<>();
    private @Nullable Threat threat;
    private int level;

    private Armory(Flow flow, boolean glow) {
        this.flow = flow;
        this.glow = glow;
    }

    /** @param glow whether this is the light on the armor or the armor itself */
    static MutationModel bake(boolean slim, boolean glow) {
        ModelPart player = LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot();
        Flow flow = new Flow();
        Armory armory = new Armory(flow, glow);
        // the skeleton of a player with nothing on it
        Map<String, ModelPart> bones = new HashMap<>();
        Map.of("head", "hat", "body", "jacket", "right_arm", "right_sleeve", "left_arm", "left_sleeve", "right_leg", "right_pants", "left_leg", "left_pants").forEach((bone, cloth) -> {
            Map<String, ModelPart> children = new HashMap<>(Map.of(cloth, new ModelPart(List.of(), Map.of())));
            armory.bones.put(bone, children);
            ModelPart part = new ModelPart(List.of(), children);
            part.setInitialPose(player.getChild(bone).getInitialPose());
            bones.put(bone, part);
        });
        armory.build();
        return new MutationModel(new ModelPart(List.of(), bones), slim, armory.pieces, flow);
    }

    private void build() {
        this.at(null, 1);
        this.one("body", CORE, STILL, 0, 3.4F, -1.8F, 90, 45, 0, 3, 1.1F, 3, 2, 2, 0);
        for (int i = 0; i < 4; i++) {
            this.one("body", PLATE, STILL, 0, 1.2F + 2.8F * i, 1.8F, -78, 0, 0, 2.4F, 1.3F, 2.4F, 1, 1, 0.8F);
        }
        this.at(null, 2);
        this.pair("arm", PLATE, STILL, -2.8F, 6.4F, 0, 0, 0, -90, 6.4F, 1.1F, 4.6F, 4.6F, 2.8F, 0);
        this.pair("leg", PLATE, STILL, 0, 7.6F, -1.8F, 90, 0, 0, 4, 1.1F, 7, 2.5F, 5.2F, 0);
        this.pair("leg", PLATE, STILL, 0, 3.7F, -1.8F, 76, 0, 0, 3.4F, 1.7F, 2.6F, 1.8F, 0.8F, 0);
        this.pair("arm", PLATE, STILL, -1.2F, -1.8F, 0, 0, 0, -12, 5.6F, 1.5F, 5.4F, 3.4F, 3.6F, 0);
        this.pair("arm", PLATE, STILL, -2.8F, 0.4F, 0, 0, 0, -72, 3.4F, 1.1F, 5, 2, 3, 0);
        this.at(null, 3);
        this.one("head", PLATE, STILL, 0, -7.9F, 0, 0, 0, 0, 9.4F, 1.2F, 9.4F, 5.6F, 6.6F, 0.4F);
        this.pair("head", PLATE, STILL, -4.2F, -4, 0.9F, 0, 0, -90, 7.6F, 1, 6.6F, 4.6F, 4, 0.6F);
        this.one("head", PLATE, STILL, 0, -1, -4.3F, 96, 0, 0, 5.4F, 1.2F, 2.4F, 3.6F, 1.4F, 0);
        this.pair("head", BLADE, STILL, -0.5F, -6.3F, -4.8F, -8, 0, -52, 1.7F, 7, 0.9F, 0.2F, 0.3F, 0);
        this.one("head", CORE, STILL, 0, -6.4F, -4.4F, 90, 45, 0, 1.8F, 1, 1.8F, 1.1F, 1.1F, 0);
        for (int i = 0; i < 3; i++) {
            this.one("head", BLADE, STILL, 0, -8.6F, -2.8F + 2.8F * i, -40 - 12 * i, 0, 0, 1, 4.6F - 0.5F * i, 3.6F, 0.2F, 0.6F, 1.6F);
        }
        this.pair("head", BLADE, STILL, -4.9F, -4.8F, 1.6F, -52, 0, -16, 0.9F, 7.4F, 2.6F, 0.2F, 0.3F, 0.6F);

        this.at(BLOWS, 1);
        this.pair("arm", PLATE, STILL, -1.6F, -1.9F, 0, 0, 0, -16, 6.6F, 1.8F, 6.4F, 4.4F, 4.2F, 0);
        this.at(BLOWS, 2);
        this.pair("arm", PLATE, STILL, -3, -0.6F, 0, 0, 0, -58, 5.6F, 1.8F, 6.8F, 3.4F, 4.6F, 0);
        this.pair("arm", PLATE, STILL, -3, 2.2F, 0, 0, 0, -76, 4, 1.4F, 5.6F, 2.4F, 3.8F, 0);
        this.at(BLOWS, 3);
        for (int i = -1; i <= 1; i++) {
            this.bent("arm", BLADE, STILL, -3.6F, -1.8F, 1.9F * i, -14 * i, 90, -48, 1.8F - 0.3F * Math.abs(i), 9.5F - 2.6F * Math.abs(i), 1.5F, 3, -13);
        }

        this.at(PROJECTILES, 1);
        this.pair("head", PLATE, STILL, -4.4F, -4.4F, -2, 0, 0, -90, 2.6F, 1.6F, 4.6F, 1.6F, 2.6F, 0);
        this.pair("head", LIGHT, STILL, -5.2F, -4.4F, -4.2F, 90, 0, 0, 1.2F, 1, 1.2F, 0.7F, 0.7F, 0);
        this.at(PROJECTILES, 2);
        this.kites(3, 12, 5, 5.4F, 7.4F, 0);
        this.at(PROJECTILES, 3);
        this.kites(6, 15.5F, 7, 3.6F, 5.2F, 0.5F);

        this.at(FIRE, 1);
        this.pair("body", VENT, STILL, -2.5F, 3.4F, 1.8F, -118, 0, 26, 4, 4, 4, 2.6F, 2.6F, 0);
        this.flames("body", -3.4F, 5, 5, -124, 28, 2.4F, 11);
        this.at(FIRE, 2);
        this.pair("body", VENT, STILL, -2.1F, 6.6F, -1.8F, 84, 0, 0, 3.6F, 1, 3.8F, 2.6F, 2.6F, 0);
        this.pair("arm", VENT, STILL, -2.6F, 0, 0.6F, -40, 0, -42, 3, 2.6F, 3, 2, 2, 0);
        this.flames("arm", -3.8F, -1.4F, 1.8F, -40, -42, 1.9F, 8);
        this.at(FIRE, 3);
        for (int i = 0; i < 5; i++) {
            this.flame("head", 0, -8 + 1.7F * i, -2.6F + 1.7F * i, -16 - 16 * i, 0, 3.8F, 10.5F - i);
        }
        this.flames("head", -2.6F, -7.6F, 2, -46, -26, 2.6F, 8);

        this.at(COLD, 1);
        this.pair("arm", CRYSTAL, STILL, -1.8F, -1.8F, 0, 0, 45, -26, 2.6F, 6, 2.6F, 0.1F, 0.1F, 0);
        this.pair("arm", CRYSTAL, STILL, -2.8F, -1.2F, -1.4F, 14, 45, -56, 2, 4.4F, 2, 0.1F, 0.1F, 0);
        this.pair("arm", CRYSTAL, STILL, -2.8F, -1.2F, 1.4F, -14, 45, -50, 2, 4.8F, 2, 0.1F, 0.1F, 0);
        this.at(COLD, 2);
        this.pair("arm", CRYSTAL, STILL, -2.9F, 5, 0, 0, 45, -38, 1.8F, 5, 1.8F, 0.1F, 0.1F, 0);
        this.pair("arm", CRYSTAL, STILL, -2.9F, 7.4F, 0, 0, 45, -52, 1.5F, 4, 1.5F, 0.1F, 0.1F, 0);
        this.pair("leg", CRYSTAL, STILL, -0.8F, 4.4F, -1.8F, 48, 45, -12, 1.6F, 4, 1.6F, 0.1F, 0.1F, 0);
        this.at(COLD, 3);
        for (int i = 0; i < 4; i++) {
            this.pair("body", CRYSTAL, STILL, -1.4F - 0.4F * i, 2 + 1.7F * i, 1.8F, -30, 45, -16 - 24 * i, 2.8F - 0.3F * i, 14 - 2.4F * i, 2.8F - 0.3F * i, 0.1F, 0.1F, 0);
        }

        this.at(BLASTS, 1);
        this.pair("body", PLATE, STILL, -2.2F, 2.7F, -1.8F, 86, 0, -6, 4.4F, 1.9F, 5.2F, 2.8F, 3.4F, 0);
        this.pair("body", PLATE, STILL, -3.2F, -0.1F, 0, 0, 0, -10, 1.4F, 4, 7, 0.8F, 4.4F, 0);
        this.at(BLASTS, 2);
        for (int i = 0; i < 3; i++) {
            this.one("body", PLATE, STILL, 0, 6.6F + 2.1F * i, -1.8F, 82, 0, 0, 7.6F - 0.7F * i, 1.4F, 2.2F, 5.4F - 0.7F * i, 1.2F, 0);
        }
        this.pair("leg", PLATE, STILL, -1.8F, 3, 0, 0, 0, -86, 6.4F, 1.5F, 5, 4, 3, 0);
        this.at(BLASTS, 3);
        this.pair("body", PLATE, STILL, -2.6F, 3.6F, 1.8F, -84, 0, -8, 5, 3, 8, 3, 5, 0);
        this.pair("body", CORE, STILL, -2.8F, 3.4F, 4.6F, -84, 45, -8, 2.2F, 0.8F, 2.2F, 1.5F, 1.5F, 0);
        this.pair("arm", PLATE, STILL, -2.8F, 1.4F, 0, 0, 0, -86, 7, 2.4F, 6, 4.4F, 4, 0);

        this.at(FALLS, 1);
        this.pair("leg", PLATE, STILL, 0, 6.2F, 1.8F, -84, 0, 0, 3.8F, 1.7F, 7, 2, 4.2F, 0);
        this.pair("leg", LIGHT, STILL, 0, 11.7F, 0, 180, 0, 0, 3.4F, 0.5F, 3.4F, 2.6F, 2.6F, 0);
        this.at(FALLS, 2);
        this.bent("leg", BLADE, STILL, 0, 9.4F, 1.8F, -78, 0, 0, 1.6F, 12, 3.2F, 3, 17);
        this.at(FALLS, 3);
        this.bent("leg", BLADE, STILL, -2, 6.4F, 0.4F, -30, 0, -30, 1.4F, 13, 3, 3, 8);
        this.pair("leg", PLATE, STILL, 0, 11, -1.8F, 96, 0, 0, 3.8F, 3, 2, 1.4F, 0.5F, 0);

        this.at(AIRLESSNESS, 1);
        this.one("head", PLATE, STILL, 0, -1.5F, -4.8F, 98, 0, 0, 4.6F, 2.6F, 3, 2.8F, 2, 0);
        this.pair("head", VENT, STILL, -2.6F, -0.9F, -4.2F, 104, 0, 26, 2, 2.4F, 2, 1.5F, 1.5F, 0);
        this.at(AIRLESSNESS, 2);
        for (int i = 0; i < 3; i++) {
            this.pair("arm", ENERGY, SWAY, -2.4F, 1.6F + 2.4F * i, 1, -36, 0, -46, 0.5F, 10 - 1.6F * i, 3.8F, 0.1F, 0.4F, 2);
        }
        this.at(AIRLESSNESS, 3);
        for (int i = 0; i < 3; i++) {
            this.one("body", ENERGY, SWAY, 0, 1.4F + 3 * i, 1.8F, -34 - 14 * i, 0, 0, 0.6F, 15 - 3 * i, 5.5F, 0.1F, 0.8F, 4);
        }
        this.pair("leg", ENERGY, SWAY, -1.6F, 7, 1.4F, -64, 0, -38, 0.5F, 9, 4, 0.1F, 0.4F, 2);

        this.at(TOXINS, 1);
        this.pair("body", VENT, STILL, -2.4F, 9, 1.8F, -70, 0, -10, 3, 3, 3.4F, 2, 2.4F, 0);
        this.pair("body", CORE, STILL, -2.7F, 8, 4.4F, -70, 0, -10, 1.6F, 0.9F, 1.8F, 1, 1.2F, 0);
        this.at(TOXINS, 2);
        this.pair("arm", BLADE, STILL, -3.4F, 7, 0, 180, 0, 6, 0.9F, 10.5F, 3, 0.15F, 0.3F, -1);
        this.at(TOXINS, 3);
        this.tail();

        this.at(LIGHTNING, 1);
        this.pair("body", BLADE, STILL, -2.6F, 2, 1.8F, -40, 45, -24, 1.6F, 7, 1.6F, 0.2F, 0.2F, 0);
        this.at(LIGHTNING, 2);
        this.rods(2, 34, 74);
        this.at(LIGHTNING, 3);
        this.rods(3, 14, 94);
        this.kite("body", BLADE, HOVER, 0, -6.8F, 6.5F, 0, 0, 0, 2.4F, 9, 3);

        this.at(SOUND, 1);
        this.pair("head", CORE, STILL, -4.4F, -4.2F, 0.4F, 0, 45, -90, 4.6F, 1.8F, 4.6F, 3.4F, 3.4F, 0);
        this.at(SOUND, 2);
        this.bent("head", BLADE, STILL, -5.4F, -5.6F, 0.8F, -38, 0, -22, 1.4F, 12, 2.6F, 4, -9);
        this.at(SOUND, 3);
        for (int i = 0; i < 3; i++) {
            this.one("head", RING, RIPPLE, 0, -4.6F, 5.4F, -90, 0, 0, 24, 0.2F, 24, 24, 24, 0);
        }

        this.at(HUNGER, 1);
        this.one("body", CORE, STILL, 0, 8.4F, -1.8F, 90, 45, 0, 4.4F, 1.4F, 4.4F, 2.8F, 2.8F, 0);
        this.pair("body", PLATE, STILL, -2.9F, 9, -1.8F, 86, 0, 18, 3, 1.4F, 3.6F, 1.6F, 2, 0);
        this.at(HUNGER, 2);
        this.pair("leg", PLATE, STILL, -2, 0.2F, 0, 0, 0, -164, 1.4F, 7.6F, 5.4F, 0.7F, 2.4F, 0);
        this.pair("leg", PLATE, STILL, 0, 0.4F, 1.9F, 0, 90, 180, 1.2F, 8.4F, 4.2F, 0.6F, 1.6F, 0);
        this.at(HUNGER, 3);
        for (int i = 0; i < 3; i++) {
            this.bent("arm", BLADE, STILL, -2.4F, 9.4F, -1.5F + 1.5F * i, 180, 90, 14, 1, 6.5F, 0.9F, 3, 9);
        }

        this.at(VOID, 1);
        this.pair("body", BLADE, FLAP, -1.6F, 3.6F, 2, -16, 0, -40, 2.4F, 15, 1.8F, 1.2F, 0.8F, 0);
        this.feathers(0);
        this.at(VOID, 2);
        this.feathers(2);
        this.at(VOID, 3);
        this.feathers(4);
        this.feathers(6);

        this.at(UNKNOWN, 1);
        this.bent("head", BLADE, STILL, -3, -8.2F, -2, -14, 0, -34, 2.2F, 12, 2.2F, 5, 10);
        this.at(UNKNOWN, 2);
        this.crown(5, 7, -13, 1.8F, 0);
        this.at(UNKNOWN, 3);
        this.crown(8, 11, -11, 2.4F, 0.5F);
    }

    private void at(@Nullable Threat threat, int level) {
        this.threat = threat;
        this.level = level;
    }

    private void one(String bone, Panel panel, Motion motion, float x, float y, float z, float xRot, float yRot, float zRot, float w, float h, float d, float topW, float topD, float lean) {
        this.add(bone, motion, pose(x, y, z, xRot, yRot, zRot), this.shard(panel, 0, w, h, d, topW, topD, lean));
    }

    /** On the right side of the body, and mirrored on the left one. */
    private void pair(String limb, Panel panel, Motion motion, float x, float y, float z, float xRot, float yRot, float zRot, float w, float h, float d, float topW, float topD, float lean) {
        this.one(right(limb), panel, motion, x, y, z, xRot, yRot, zRot, w, h, d, topW, topD, lean);
        this.one(left(limb), panel, motion, -x, y, z, xRot, -yRot, -zRot, w, h, d, topW, topD, lean);
    }

    /** A pair of curved blades of several links that end in a point. */
    private void bent(String limb, Panel panel, Motion motion, float x, float y, float z, float xRot, float yRot, float zRot, float w, float h, float d, int links, float bend) {
        this.curve(right(limb), panel, motion, pose(x, y, z, xRot, yRot, zRot), w, h, d, links, bend);
        this.curve(left(limb), panel, motion, pose(-x, y, z, xRot, -yRot, -zRot), w, h, d, links, bend);
    }

    private void curve(String bone, Panel panel, Motion motion, PartPose pose, float w, float h, float d, int links, float bend) {
        LinkedList<ModelPart> chain = new LinkedList<>();
        for (int i = links - 1; i >= 0; i--) {
            float from = 1 - i / (float) links;
            float to = Math.max(0.08F, 1 - (i + 1F) / links);
            hang(chain, pose(0, -h / links, 0, bend, 0, 0), this.shard(panel, h * i / links, w * from, h / links + 0.05F, d * from, w * to, d * to, 0));
        }
        this.add(bone, motion, pose, chain);
    }

    /** With a hot middle. */
    private void flame(String bone, float x, float y, float z, float xRot, float zRot, float w, float h) {
        this.add(bone, FLICKER, pose(x, y, z, xRot, 0, zRot), this.shard(ENERGY, 0, w, h, w, 0.1F, 0.1F, 0), this.shard(LIGHT, 0, w * 0.5F, h * 0.55F, w * 0.5F, 0.1F, 0.1F, 0));
    }

    private void flames(String limb, float x, float y, float z, float xRot, float zRot, float w, float h) {
        this.flame(right(limb), x, y, z, xRot, zRot, w, h);
        this.flame(left(limb), -x, y, z, xRot, -zRot, w, h);
    }

    /** Two feathers of light on each wing, counted from the body to the end of the wing. */
    private void feathers(int first) {
        for (int i = first; i < first + 2; i++) {
            float along = 2.2F + 1.7F * i; // the bone of the wing leans out by 40 degrees
            float x = -1.6F - along * 0.62F;
            float y = 3.6F - along * 0.74F;
            float angle = -152 + 15.5F * i;
            float length = 13 + 1.6F * i;
            this.pair("body", ENERGY, FLAP, x, y, 2.6F + 0.3F * i, -12, 0, angle, 4.4F, length, 0.4F, 0.5F, 0.2F, 0);
            this.pair("body", BLADE, FLAP, x, y, 2.5F + 0.3F * i, -12, 0, angle, 1.6F, length * 0.6F, 0.8F, 0.2F, 0.2F, 0);
        }
    }

    /** Swings behind the legs and points over the shoulder. */
    private void tail() {
        int links = 11;
        LinkedList<ModelPart> chain = new LinkedList<>();
        hang(chain, PartPose.ZERO, this.shard(BLADE, 2.6F * links, 1.4F, 8, 3.4F, 0.1F, 0.1F, -1.4F), this.shard(LIGHT, 2.6F * links, 1.6F, 0.6F, 2, 1.6F, 2, 0));
        for (int i = links - 1; i >= 0; i--) {
            float w = 2.8F - 0.15F * i;
            hang(chain, pose(0, -2.5F, 0, i < 2 ? 4 : 16, 0, 0), this.shard(i % 2 == 0 ? PLATE : VENT, 2.6F * i, w, 2.6F, w, w * 0.8F, w * 0.8F, 0));
        }
        this.add("body", SWAY, pose(0, 11, 1.8F, -112, 0, 0), chain);
    }

    /** Pointed at both ends. */
    private void kite(String bone, Panel panel, Motion motion, float x, float y, float z, float xRot, float yRot, float zRot, float w, float up, float down) {
        PartPose pose = pose(x, y, z, xRot, yRot, zRot);
        this.add(bone, motion, pose, this.shard(panel, 0, w, up, 0.8F, 0.1F, 0.1F, 0), this.shard(panel, 0, w, -down, 0.8F, 0.1F, 0.1F, 0));
    }

    /** Shields that circle around the body. */
    private void kites(int count, float radius, float y, float w, float h, float shift) {
        for (int i = 0; i < count; i++) {
            this.kite("body", i % 2 == 0 ? PLATE : ENERGY, ORBIT, radius, y, (i + shift) / count, 0, 0, 0, w, h, h * 0.7F);
        }
    }

    /** Blades that circle above the head and lean outwards. */
    private void crown(int count, float radius, float y, float w, float shift) {
        for (int i = 0; i < count; i++) {
            this.kite("head", i % 2 == 0 ? LIGHT : BLADE, ORBIT, radius, y, (i + shift) / count, -18, 0, 0, w, w * 2.6F, w);
        }
    }

    /** A fan of blades that float behind the back. */
    private void rods(int count, float first, float last) {
        for (int i = 0; i < count; i++) {
            float angle = Mth.lerp(count == 1 ? 0 : i / (count - 1F), first, last);
            float x = -11 * Mth.sin(angle * Mth.DEG_TO_RAD);
            float y = 4 - 11 * Mth.cos(angle * Mth.DEG_TO_RAD);
            this.kite("body", BLADE, HOVER, x, y, 6.5F, 0, 0, -angle, 2, 7.5F, 3);
            this.kite("body", BLADE, HOVER, -x, y, 6.5F, 0, 0, angle, 2, 7.5F, 3);
        }
    }

    private void add(String bone, Motion motion, PartPose pose, Shard... shards) {
        this.add(bone, motion, pose, List.of(new ModelPart(List.of(shards), Map.of())));
    }

    private void add(String bone, Motion motion, PartPose pose, List<ModelPart> links) {
        links.getFirst().setInitialPose(pose);
        links.getFirst().resetPose();
        this.bones.get(bone).put("piece" + this.pieces.size(), links.getFirst());
        Vector3f away = new Vector3f(0, -1, 0).rotate(new Quaternionf().rotationZYX(pose.zRot(), pose.yRot(), pose.xRot()));
        this.pieces.add(new Piece(this.threat, this.level, motion, away, this.pieces.size() * 2.4F, links));
    }

    private Shard shard(Panel panel, float from, float w, float h, float d, float topW, float topD, float lean) {
        return new Shard(panel, this.flow, this.glow, this.threat == null ? 0 : this.threat.color, from, w, h, d, topW, topD, lean);
    }

    /** Puts a link in front of the others, which then hang on it in the given pose. */
    private static void hang(LinkedList<ModelPart> chain, PartPose rest, Shard... shards) {
        if (!chain.isEmpty()) {
            chain.getFirst().setInitialPose(rest);
            chain.getFirst().resetPose();
        }
        chain.addFirst(new ModelPart(List.of(shards), chain.isEmpty() ? Map.of() : Map.of("next", chain.getFirst())));
    }

    private static PartPose pose(float x, float y, float z, float xRot, float yRot, float zRot) {
        return PartPose.offsetAndRotation(x, y, z, xRot * Mth.DEG_TO_RAD, yRot * Mth.DEG_TO_RAD, zRot * Mth.DEG_TO_RAD);
    }

    private static String right(String limb) {
        return limb.equals("head") || limb.equals("body") ? limb : "right_" + limb;
    }

    private static String left(String limb) {
        return limb.equals("head") || limb.equals("body") ? limb : "left_" + limb;
    }
}
