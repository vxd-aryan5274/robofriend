package com.robofriend.client;

import com.robofriend.RoboFriendMod;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class RoboFriendClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRenderers.register(RoboFriendMod.ROBO_FRIEND, RoboRenderer::new);
	}
}
