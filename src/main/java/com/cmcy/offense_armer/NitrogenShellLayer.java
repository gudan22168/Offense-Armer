package com.cmcy.offense_armer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

// 逐肢体向外扩张，沿用玩家关节的姿势，避免整体缩放造成脚底和头部偏移。
public class NitrogenShellLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final HumanoidModel<AbstractClientPlayer> film;
    private final RenderType renderType;

    public NitrogenShellLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer,
                              boolean slim) {
        super(renderer);
        var mesh = PlayerModel.createMesh(new CubeDeformation(0.58f), slim);
        film = new HumanoidModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot());
        film.hat.visible = false;
        var texture = ResourceLocation.fromNamespaceAndPath(Offense_armer.MODID,
                "textures/entity/nitrogen_film" + (slim ? "_slim" : "") + ".png");
        renderType = RenderType.entityTranslucentEmissive(texture);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isInvisible() || player.isSpectator() || !player.getData(ModAttachments.SHELL_ACTIVE.get())) {
            return;
        }
        getParentModel().copyPropertiesTo(film);
        float hit = Mth.clamp((player.hurtTime - partialTick) / 10f, 0f, 1f);
        int alpha = (int) (143 + 18 * Mth.sin(ageInTicks * 0.10f)
                + (player.getAbilities().flying ? 22 : 0) + 70 * hit);
        film.renderToBuffer(poseStack, buffer.getBuffer(renderType), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, (alpha << 24) | 0x00FFFFFF);
    }
}
