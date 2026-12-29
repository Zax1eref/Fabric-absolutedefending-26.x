package net.anas.absolutedefending.client;

import net.anas.absolutedefending.AbsoluteDefending;
import net.anas.absolutedefending.Threat;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

import java.util.Locale;

/** What the body is adapting to, in the corner of the screen, a banner for new armor, and the absorbed damage around the crosshair. */
final class BodyMonitor implements HudElement {
    /** Ticks that a threat stays after it has changed, and that it needs to slide in or out. */
    private static final float STAY = 60, SLIDE = 8;
    private static final int CHARGE = 0xFFD27A;

    private final int[] level = new int[Threat.values().length];
    private final float[] progress = new float[this.level.length];
    /** Runs after the progress. */
    private final float[] shown = new float[this.level.length];
    private final float[] appeared = new float[this.level.length];
    private final float[] changed = new float[this.level.length];
    private final Banner banner = new Banner();
    private LocalPlayer player;
    private float last;
    private float charge;
    private float shownCharge;
    private float absorbed;
    private float struck;

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float now = player.tickCount + delta.getGameTimeDeltaPartialTick(false);
        boolean arrived = this.player != player || player.tickCount < 20; // joined or died: nothing was formed
        if (arrived) {
            this.player = player;
            this.banner.clear();
            this.absorbed = this.struck = -STAY;
        }
        float follow = 1 - (float) Math.exp((this.last - now) * 0.25F);
        this.last = now;
        float row = FabricLoader.getInstance().getObjectShare().get("absolute-mastery:rows") instanceof Float rows ? rows : 0;
        for (Threat threat : Threat.values()) {
            int i = threat.ordinal();
            int level = AbsoluteDefending.level(player, threat);
            float progress = level == AbsoluteDefending.MASTERED ? 1 : AbsoluteDefending.progress(player, threat);
            if (arrived) {
                this.changed[i] = -STAY;
            } else if (level != this.level[i] || progress > this.progress[i]) {
                if (now - this.changed[i] >= STAY) {
                    this.appeared[i] = now;
                    this.shown[i] = 0;
                }
                this.changed[i] = now;
                if (level > this.level[i] && level != 2) {
                    this.announce(threat, level);
                }
            }
            this.level[i] = level;
            this.progress[i] = progress;
            this.shown[i] = Mth.lerp(follow, this.shown[i], progress);
            float age = now - this.changed[i];
            if (age < STAY) {
                float in = Math.min(Holo.ease((now - this.appeared[i]) / SLIDE), Holo.ease((STAY - age) / SLIDE));
                String state = switch (level) {
                    case 0 -> progress == 0 ? "Shed, but remembered" : (AbsoluteDefending.remembered(player, threat) > 0 ? "Remembering " : "Studying ") + (int) (this.shown[i] * 100) + "%";
                    case 1 -> "50% blocked";
                    case 2 -> "80% blocked";
                    default -> "Immune";
                };
                draw(graphics, font, threat, level, this.shown[i], state, 6 - 160 * (1 - in), 6 + 32 * row, Math.max(0, 1 - age / 10), now);
                row += in;
            }
        }
        this.charge(graphics, AbsoluteDefending.charge(player) / AbsoluteDefending.MAX_CHARGE, follow, now);
        this.banner.draw(graphics, font, now);
    }

    private void announce(Threat threat, int level) {
        if (level == AbsoluteDefending.MASTERED) {
            this.banner.add(threat.getSerializedName(), "Immune", threat.label() + " can never hurt you again. Your next hit gives it back.", threat.color);
        } else {
            this.banner.add(threat.getSerializedName(), threat.armor, threat.label() + " can only do half as much", threat.color);
        }
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, Threat threat, int level, float part, String state, float x, float y, float glow, float now) {
        part = part > 0.995F ? 1 : part;
        Holo.art(graphics, "card", x + 79, y + 15, 150, 29, 0, Holo.fade(Holo.DARK, 0.75F));
        Holo.art(graphics, "card_edge", x + 79, y + 15, 150, 29, 0, Holo.fade(threat.color, 0.7F + 0.3F * glow));
        Holo.medallion(graphics, threat.getSerializedName(), x + 15, y + 15, 25, part, threat.color, glow, 1, now);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.text(font, threat.label().toUpperCase(Locale.ROOT), 36, 6, -1);
        graphics.text(font, state, 36, 17, Holo.bright(threat.color, 0.25F + 0.5F * glow));
        graphics.pose().popMatrix();
        for (int i = 0; i < AbsoluteDefending.MASTERED; i++) {
            Holo.art(graphics, "hex", x + 113 + 8 * i, y + 9.5F, 8, 0, i < level ? Holo.bright(threat.color, 0.3F) : 0x60FFFFFF);
        }
    }

    /** Under the crosshair, until a hit lets it out. */
    private void charge(GuiGraphicsExtractor graphics, float charge, float follow, float now) {
        if (charge > this.charge) {
            this.absorbed = now;
        } else if (charge == 0 && this.charge > 0) {
            this.struck = now;
        }
        this.charge = charge;
        this.shownCharge = Mth.lerp(follow, this.shownCharge, charge);
        float x = graphics.guiWidth() / 2F, y = graphics.guiHeight() / 2F;
        float pulse = 1 - Mth.clamp((now - this.absorbed) / 10, 0, 1);
        Holo.art(graphics, "edges", x, y, graphics.guiWidth(), graphics.guiHeight(), 0, Holo.fade(CHARGE, 0.35F * pulse));
        if (this.shownCharge > 0.01F) {
            float full = charge == 1 ? 0.5F + 0.5F * Mth.sin(now * 0.25F) : 0;
            Holo.gauge(graphics, x, y, 21 + 2 * pulse, Mth.PI * 1.36F, -Mth.PI * 0.72F, 20, this.shownCharge, Holo.bright(CHARGE, 0.6F * Math.max(pulse, full)), Math.min(1, this.shownCharge * 8));
        }
        float burst = (now - this.struck) / 12;
        if (burst < 1) {
            Holo.art(graphics, "ring", x, y, 44 + 130 * Holo.ease(burst), now * 0.05F, Holo.fade(Holo.bright(CHARGE, 0.4F), 1 - burst));
        }
    }
}
