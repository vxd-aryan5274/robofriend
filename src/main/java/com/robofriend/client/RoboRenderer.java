package com.robofriend.client;

import com.robofriend.RoboEntity;
import com.robofriend.RoboFriendMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public class RoboRenderer extends HumanoidMobRenderer<RoboEntity, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
	private static final Identifier TEXTURE = RoboFriendMod.id("textures/entity/robo_friend.png");

	public RoboRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new HumanoidRenderState();
	}

	@Override
	public void extractRenderState(RoboEntity entity, HumanoidRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.isPassenger = entity.isInSittingPose(); // bent legs while staying
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return TEXTURE;
	}
}
