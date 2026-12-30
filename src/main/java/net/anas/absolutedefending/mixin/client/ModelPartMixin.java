package net.anas.absolutedefending.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.anas.absolutedefending.client.Shard;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/** Lunar Client with Sodium draws models in a way of its own that only knows plain boxes, so the armor of this mod would be missing there. */
@Mixin(ModelPart.class)
abstract class ModelPartMixin {
    @Shadow
    public boolean visible;
    @Shadow
    public boolean skipDraw;
    @Shadow
    @Final
    private List<ModelPart.Cube> cubes;
    @Shadow
    @Final
    private Map<String, ModelPart> children;
    /** Null until it is drawn for the first time. */
    @Unique
    private Boolean absolutedefending$own;

    @Shadow
    public abstract void translateAndRotate(PoseStack pose);

    @Unique
    private boolean absolutedefending$hasShards() {
        if (this.absolutedefending$own == null) {
            this.absolutedefending$own = this.cubes.stream().anyMatch(Shard.class::isInstance)
                    || this.children.values().stream().anyMatch(child -> ((ModelPartMixin) (Object) child).absolutedefending$hasShards());
        }
        return this.absolutedefending$own;
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), cancellable = true)
    private void absolutedefending$draw(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        if (!this.visible || !this.absolutedefending$hasShards()) {
            return;
        }
        ci.cancel();
        pose.pushPose();
        this.translateAndRotate(pose);
        if (!this.skipDraw) {
            this.cubes.forEach(cube -> cube.compile(pose.last(), buffer, light, overlay, color));
        }
        this.children.values().forEach(child -> child.render(pose, buffer, light, overlay, color));
        pose.popPose();
    }
}
