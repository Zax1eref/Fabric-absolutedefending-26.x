package net.anas.absolutedefending.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.anas.absolutedefending.AbsoluteDefending;
import net.anas.absolutedefending.client.MutationModel.Growth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;

import java.util.stream.IntStream;

/** The armor of a player: a suit on the skin that covers more with every level, and the pieces that sit on it. */
public final class MutationLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final RenderType[] SUIT = IntStream.rangeClosed(1, 3).mapToObj(level -> RenderTypes.entityTranslucent(texture("suit_" + level))).toArray(RenderType[]::new);
    private static final RenderType[] SUIT_LIGHT = IntStream.rangeClosed(1, 3).mapToObj(level -> RenderTypes.eyes(texture("suit_" + level + "_light"))).toArray(RenderType[]::new);
    private static final RenderType ARMOR = RenderTypes.entityCutout(texture("armor"));
    private static final RenderType ARMOR_LIGHT = RenderTypes.eyes(texture("armor_light"));

    /** The armor and its light. */
    private record Models(MutationModel armor, MutationModel light) {
        Models(boolean slim) {
            this(Armory.bake(slim, false), Armory.bake(slim, true));
        }
    }

    /** Of its own, because the hand is drawn at another time than the players in the world. */
    private static Models hand;

    private final Models wide = new Models(false);
    private final Models slim = new Models(true);

    MutationLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Growth growth = state.getData(MutationModel.GROWTH);
        if (growth == null || state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        for (int i = 0; i < SUIT.length && growth.suit() > i; i++) {
            float shown = Mth.clamp(growth.suit() - i, 0, 1);
            collector.order(1).submitModel(this.getParentModel(), state, pose, SUIT[i], light, overlay, ARGB.white(shown), null, state.outlineColor);
            collector.order(2).submitModel(this.getParentModel(), state, pose, SUIT_LIGHT[i], light, OverlayTexture.NO_OVERLAY, ARGB.color(shown, growth.color()), null, state.outlineColor);
        }
        Models models = state.skin.model() == PlayerModelType.SLIM ? this.slim : this.wide;
        collector.order(3).submitModel(models.armor, state, pose, ARMOR, light, overlay, state.outlineColor);
        collector.order(4).submitModel(models.light, state, pose, ARMOR_LIGHT, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    /** The arm of the player at the screen. */
    public static void submitHand(PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right) {
        LocalPlayer player = Minecraft.getInstance().player;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Growth growth = player == null ? null : MutationModel.growth(player, partial);
        if (growth == null) {
            return;
        }
        for (int i = 0; i < SUIT.length && growth.suit() > i; i++) {
            float shown = Mth.clamp(growth.suit() - i, 0, 1);
            collector.order(1).submitModelPart(arm, pose, SUIT[i], light, OverlayTexture.NO_OVERLAY, null, ARGB.white(shown), 0);
            collector.order(2).submitModelPart(arm, pose, SUIT_LIGHT[i], light, OverlayTexture.NO_OVERLAY, null, ARGB.color(shown, growth.color()), 0);
        }
        if (hand == null) {
            hand = new Models(false);
        }
        collector.order(3).submitModelPart(armOf(hand.armor, growth, player.tickCount + partial, arm, right), pose, ARMOR, light, OverlayTexture.NO_OVERLAY, null);
        collector.order(4).submitModelPart(armOf(hand.light, growth, player.tickCount + partial, arm, right), pose, ARMOR_LIGHT, light, OverlayTexture.NO_OVERLAY, null);
    }

    private static ModelPart armOf(MutationModel model, Growth growth, float time, ModelPart arm, boolean right) {
        model.resetPose();
        model.show(growth, time);
        ModelPart pieces = right ? model.rightArm : model.leftArm;
        pieces.loadPose(arm.storePose());
        return pieces;
    }

    private static Identifier texture(String name) {
        return AbsoluteDefending.id("textures/entity/" + name + ".png");
    }
}
