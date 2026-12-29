package net.anas.absolutedefending.client;

import net.anas.absolutedefending.AbsoluteDefending;
import net.anas.absolutedefending.Threat;
import net.anas.absolutedefending.client.MutationModel.Growth;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.ARGB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** What the body has adapted to, and the armor against the chosen threat. */
final class ThreatScreen extends Wheel {
    private static final Threat[] THREATS = Threat.values();

    ThreatScreen(KeyMapping key, LocalPlayer player) {
        super("The Absolute Defending", "Shown: level 3", key,
                Arrays.stream(THREATS).max(Comparator.comparing(threat -> AbsoluteDefending.level(player, threat))).orElseThrow().ordinal());
    }

    @Override
    int size() {
        return THREATS.length;
    }

    @Override
    Entry entry(int index) {
        Threat threat = THREATS[index];
        LocalPlayer player = this.minecraft.player;
        int level = AbsoluteDefending.level(player, threat);
        int remembered = AbsoluteDefending.remembered(player, threat);
        boolean mastered = level == AbsoluteDefending.MASTERED;
        List<Section> sections = new ArrayList<>();
        sections.add(new Section("Threat", threat.about, level > 0));
        sections.add(new Section(threat.armor, switch (level) {
            case 0 -> "Level 1 halves the damage, level 2 leaves a fifth, level 3 nothing";
            case 1 -> "Only half of the damage comes through";
            case 2 -> "Only a fifth of the damage comes through";
            default -> "Nothing comes through, for ever. What it absorbs goes into your next hit.";
        }, level > 0));
        if (threat.also != null) {
            sections.add(new Section("Also", threat.also, level > 0));
        }
        if (threat.strike != null) {
            sections.add(new Section("Your hit" + (mastered ? "" : " at level 3"), threat.strike, mastered));
        }
        return new Entry(threat.getSerializedName(), threat.label(), threat.color, Math.min(1, (level + AbsoluteDefending.progress(player, threat)) / AbsoluteDefending.MASTERED),
                mastered ? "Immune" : level > 0 ? "Level " + level + " of " + AbsoluteDefending.MASTERED : remembered > 0 ? "Remembered: level " + remembered : "Never met", sections);
    }

    @Override
    String summary() {
        return "Immune to " + Arrays.stream(THREATS).filter(threat -> AbsoluteDefending.level(this.minecraft.player, threat) == AbsoluteDefending.MASTERED).count() + " of " + THREATS.length;
    }

    @Override
    void dress(AvatarRenderState state, int chosen, float age) {
        float[] levels = new float[THREATS.length];
        levels[chosen] = Math.min(AbsoluteDefending.MASTERED, age * 0.12F);
        state.setData(MutationModel.GROWTH, new Growth(levels, levels[chosen], ARGB.opaque(THREATS[chosen].color), 0));
    }
}
