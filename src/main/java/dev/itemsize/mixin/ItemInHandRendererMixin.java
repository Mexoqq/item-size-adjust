package dev.itemsize.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itemsize.ItemSizeConfig;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Same hook as the Shield Position mod: push first, scale around the item's resting spot, pop at the end. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void itemsize$push(AbstractClientPlayer player, float tickDelta, float pitch, InteractionHand hand,
                               float swing, ItemStack stack, float equip, PoseStack pose,
                               SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        ItemSizeConfig cfg = ItemSizeConfig.INSTANCE;
        if (!cfg.enabled || stack.isEmpty()) return;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        ItemSizeConfig.T t = cfg.t(id, hand == InteractionHand.OFF_HAND, false);
        float s = (t != null && t.scale >= 0 ? t.scale : cfg.globalPercent) / 100f;
        boolean right = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        float side = right ? 1f : -1f;
        if (t != null) pose.translate(t.x * side, t.y, t.z);
        pose.translate(side * 0.56f, -0.52f, -0.72f);
        if (t != null) {
            pose.mulPose(Axis.XP.rotationDegrees(t.rotX));
            pose.mulPose(Axis.YP.rotationDegrees(t.rotY * side));
            pose.mulPose(Axis.ZP.rotationDegrees(t.rotZ * side));
        }
        pose.scale(s, s, s);
        pose.translate(-side * 0.56f, 0.52f, 0.72f);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void itemsize$pop(AbstractClientPlayer player, float tickDelta, float pitch, InteractionHand hand,
                              float swing, ItemStack stack, float equip, PoseStack pose,
                              SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
