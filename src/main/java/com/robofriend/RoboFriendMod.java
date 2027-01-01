package com.robofriend;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

public class RoboFriendMod implements ModInitializer {
	public static final String MOD_ID = "robofriend";
	public static EntityType<RoboEntity> ROBO_FRIEND;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ResourceKey<EntityType<?>> entityKey = ResourceKey.create(Registries.ENTITY_TYPE, id("robo_friend"));
		EntityType.Builder<RoboEntity> builder = FabricEntityType.Builder.createMob(
				RoboEntity::new, MobCategory.CREATURE,
				mob -> mob
						.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules)
						.defaultAttributes(RoboEntity::createRoboAttributes));
		ROBO_FRIEND = Registry.register(BuiltInRegistries.ENTITY_TYPE, entityKey,
				builder.sized(0.6F, 1.95F).clientTrackingRange(10).build(entityKey));

		ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, id("robo_friend_spawn_egg"));
		Item egg = Registry.register(BuiltInRegistries.ITEM, eggKey,
				new SpawnEggItem(new Item.Properties().spawnEgg(ROBO_FRIEND).setId(eggKey)));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> output.accept(egg));

		// Natural spawning: one at a time, in grassy biomes. Raise the 3 for more robots.
		BiomeModifications.addSpawn(
				BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.MEADOW),
				MobCategory.CREATURE, ROBO_FRIEND, 3, 1, 1);
	}
}
