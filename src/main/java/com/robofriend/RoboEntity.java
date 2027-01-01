package com.robofriend;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class RoboEntity extends TamableAnimal {
	private final SimpleContainer backpack = new SimpleContainer(27);

	public RoboEntity(EntityType<? extends RoboEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createRoboAttributes() {
		return Animal.createAnimalAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
		this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
		this.goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 8.0F, 3.0F));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

		this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
		this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		boolean iron = stack.is(Items.IRON_INGOT);

		if (!this.isTame()) {
			if (!iron) {
				return super.mobInteract(player, hand);
			}
			if (!this.level().isClientSide()) {
				stack.consume(1, player);
				this.tame(player);
				this.getNavigation().stop();
				this.setTarget(null);
				this.level().broadcastEntityEvent(this, (byte) 7); // hearts
			}
			return InteractionResult.SUCCESS;
		}

		if (!this.isOwnedBy(player)) {
			return super.mobInteract(player, hand);
		}

		// Sneak + right-click: empty hand takes the items, holding a chest stores and sorts.
		if (player.isSecondaryUseActive()) {
			if (!this.level().isClientSide()) {
				if (stack.is(Items.CHEST)) {
					this.storeAndSort();
				} else if (stack.isEmpty()) {
					this.giveItems(player);
				}
			}
			return InteractionResult.SUCCESS;
		}

		if (!this.level().isClientSide()) {
			if (iron && this.getHealth() < this.getMaxHealth()) {
				stack.consume(1, player);
				this.heal(10.0F);
			} else {
				boolean stay = !this.isOrderedToSit();
				this.setOrderedToSit(stay);
				this.setInSittingPose(stay);
				this.getNavigation().stop();
				this.setTarget(null);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level().isClientSide() || !this.isAlive() || !this.isTame()
				|| this.isOrderedToSit() || this.tickCount % 10 != 0) {
			return;
		}
		for (ItemEntity drop : this.level().getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(4.0, 1.0, 4.0))) {
			if (!drop.isAlive() || drop.hasPickUpDelay()) {
				continue;
			}
			ItemStack left = this.backpack.addItem(drop.getItem().copy());
			if (left.isEmpty()) {
				drop.discard();
			} else {
				drop.setItem(left);
			}
		}
	}

	private void giveItems(Player player) {
		for (int i = 0; i < this.backpack.getContainerSize(); i++) {
			ItemStack item = this.backpack.getItem(i);
			if (!item.isEmpty()) {
				player.getInventory().add(item); // whatever does not fit stays with the robot
				if (item.isEmpty()) {
					this.backpack.setItem(i, ItemStack.EMPTY);
				}
			}
		}
	}

	private List<Container> nearbyChests() {
		List<Container> chests = new ArrayList<>();
		BlockPos center = this.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 2, 5))) {
			BlockState state = this.level().getBlockState(pos);
			// Skip the left half so a double chest is only counted once.
			if (state.getBlock() instanceof ChestBlock block && state.getValue(ChestBlock.TYPE) != ChestType.LEFT) {
				Container chest = ChestBlock.getContainer(block, state, this.level(), pos.immutable(), false);
				if (chest != null) {
					chests.add(chest);
				}
			}
		}
		return chests;
	}

	private void storeAndSort() {
		List<Container> chests = this.nearbyChests();
		if (chests.isEmpty()) {
			return;
		}
		// First into chests that already hold the same item, then into any chest.
		for (int i = 0; i < this.backpack.getContainerSize(); i++) {
			ItemStack item = this.backpack.getItem(i);
			for (Container chest : chests) {
				if (!item.isEmpty() && holds(chest, item)) {
					insert(chest, item);
				}
			}
			for (Container chest : chests) {
				if (!item.isEmpty()) {
					insert(chest, item);
				}
			}
			if (item.isEmpty()) {
				this.backpack.setItem(i, ItemStack.EMPTY);
			}
		}
		chests.forEach(RoboEntity::sort);
		this.playSound(SoundEvents.CHEST_CLOSE, 1.0F, 1.0F);
	}

	private static boolean holds(Container chest, ItemStack item) {
		for (int i = 0; i < chest.getContainerSize(); i++) {
			if (ItemStack.isSameItem(chest.getItem(i), item)) {
				return true;
			}
		}
		return false;
	}

	private static void insert(Container chest, ItemStack item) {
		for (int i = 0; i < chest.getContainerSize() && !item.isEmpty(); i++) {
			ItemStack slot = chest.getItem(i);
			if (!slot.isEmpty() && ItemStack.isSameItemSameComponents(slot, item)) {
				int moved = Math.min(item.getCount(), slot.getMaxStackSize() - slot.getCount());
				if (moved > 0) {
					slot.grow(moved);
					item.shrink(moved);
				}
			}
		}
		for (int i = 0; i < chest.getContainerSize() && !item.isEmpty(); i++) {
			if (chest.getItem(i).isEmpty()) {
				chest.setItem(i, item.split(item.getMaxStackSize()));
			}
		}
		chest.setChanged();
	}

	private static void sort(Container chest) {
		List<ItemStack> merged = new ArrayList<>();
		for (int i = 0; i < chest.getContainerSize(); i++) {
			ItemStack item = chest.getItem(i).copy();
			for (ItemStack other : merged) {
				if (!item.isEmpty() && ItemStack.isSameItemSameComponents(other, item)) {
					int moved = Math.max(0, Math.min(item.getCount(), other.getMaxStackSize() - other.getCount()));
					other.grow(moved);
					item.shrink(moved);
				}
			}
			if (!item.isEmpty()) {
				merged.add(item);
			}
		}
		merged.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item.getItem()).toString()));
		for (int i = 0; i < chest.getContainerSize(); i++) {
			chest.setItem(i, i < merged.size() ? merged.get(i) : ItemStack.EMPTY);
		}
		chest.setChanged();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		NonNullList<ItemStack> items = NonNullList.withSize(this.backpack.getContainerSize(), ItemStack.EMPTY);
		for (int i = 0; i < items.size(); i++) {
			items.set(i, this.backpack.getItem(i));
		}
		ContainerHelper.saveAllItems(output, items);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		NonNullList<ItemStack> items = NonNullList.withSize(this.backpack.getContainerSize(), ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, items);
		for (int i = 0; i < items.size(); i++) {
			this.backpack.setItem(i, items.get(i));
		}
	}

	@Override
	protected void dropEquipment(ServerLevel level) {
		super.dropEquipment(level);
		for (ItemStack item : this.backpack.removeAllItems()) {
			this.spawnAtLocation(level, item);
		}
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return false; // robots do not breed
	}

	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}
}
