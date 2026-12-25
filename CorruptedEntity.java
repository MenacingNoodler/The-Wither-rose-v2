package com.example.witherose;

import java.util.List;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class CorruptedEntity extends PathAwareEntity {
	// Cooldowns, counted down in ticks (20 ticks = 1 second).
	private int attackCooldown, healCooldown, abilityCooldown, diveTicks, bombTicks;
	private Vec3d bombPos;

	public CorruptedEntity(EntityType<? extends CorruptedEntity> type, World world) {
		super(type, world);
		setPersistent();
	}

	public static DefaultAttributeContainer.Builder attributes() {
		return MobEntity.createMobAttributes()
				.add(EntityAttributes.MAX_HEALTH, 40)
				.add(EntityAttributes.MOVEMENT_SPEED, 0.32)
				.add(EntityAttributes.ATTACK_DAMAGE, 2)
				.add(EntityAttributes.FOLLOW_RANGE, 32);
	}

	@Override
	protected void initGoals() {
		goalSelector.add(0, new SwimGoal(this));
	}

	/** Allies never drop gear, so nobody can duplicate items with them. */
	@Override
	protected void dropEquipment(ServerWorld world, DamageSource source, boolean causedByPlayer) {
	}

	/** Kit and order are stored as command tags, which the game saves for us. */
	public String read(String key, String fallback) {
		for (String tag : getCommandTags()) {
			if (tag.startsWith(key)) {
				return tag.substring(key.length());
			}
		}
		return fallback;
	}

	public void write(String key, String value) {
		getCommandTags().removeIf(tag -> tag.startsWith(key));
		addCommandTag(key + value);
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		if (attackCooldown > 0) attackCooldown--;
		if (healCooldown > 0) healCooldown--;
		if (abilityCooldown > 0) abilityCooldown--;

		if (age % 4 == 0) {
			world.spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 3, 0.25, 0.5, 0.25, 0.01);
		}
		heal(world);
		tickBomb(world);

		String ownerId = WitherRoseMod.ownerOf(this);
		List<ServerPlayerEntity> owners = world.getPlayers(p -> p.getUuidAsString().equals(ownerId));
		if (owners.isEmpty()) {
			getNavigation().stop();
			return;
		}
		ServerPlayerEntity owner = owners.get(0);
		String order = read("wr_order:", "follow");
		LivingEntity target = findTarget(world, owner, order);

		if (diveTicks > 0) {
			tickDive(world, target);
		} else if (target != null) {
			fight(world, target, order.equals("stay"));
		} else if (!order.equals("stay")) {
			if (squaredDistanceTo(owner) > 24 * 24 && owner.isOnGround()) {
				requestTeleport(owner.getX(), owner.getY(), owner.getZ());
			} else if (squaredDistanceTo(owner) > 16) {
				getNavigation().startMovingTo(owner, 1.2);
			} else {
				getNavigation().stop();
			}
		} else {
			getNavigation().stop();
		}
	}

	private boolean valid(LivingEntity e, ServerPlayerEntity owner) {
		if (e == null || e == this || e == owner || !e.isAlive() || WitherRoseMod.sameTeam(this, e)) return false;
		if (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) return false;
		return squaredDistanceTo(e) < 32 * 32;
	}

	private LivingEntity findTarget(ServerWorld world, ServerPlayerEntity owner, String order) {
		// Defend: whoever hurt the owner or this ally.
		if (valid(owner.getAttacker(), owner)) return owner.getAttacker();
		if (valid(getAttacker(), owner)) return getAttacker();
		if (!order.equals("attack")) return null;
		// Attack: whoever the owner is hitting, otherwise the nearest monster.
		if (valid(owner.getAttacking(), owner)) return owner.getAttacking();
		LivingEntity best = null;
		for (HostileEntity mob : world.getEntitiesByClass(HostileEntity.class, getBoundingBox().expand(16), m -> valid(m, owner))) {
			if (best == null || squaredDistanceTo(mob) < squaredDistanceTo(best)) best = mob;
		}
		return best;
	}

	private void fight(ServerWorld world, LivingEntity target, boolean holdPosition) {
		getLookControl().lookAt(target, 30, 30);
		double distance = distanceTo(target);
		String style = read("wr_kit:", "sword");
		if (style.equals("echo")) {
			style = getMainHandStack().isOf(net.minecraft.item.Items.MACE) ? "mace" : "sword";
		}

		if (holdPosition) {
			getNavigation().stop();
		} else if (style.equals("cart") && distance < 6) {
			// Cart fighters back away to stay out of their own blast.
			Vec3d away = new Vec3d(getX() - target.getX(), 0, getZ() - target.getZ()).normalize().multiply(6);
			getNavigation().startMovingTo(getX() + away.x, getY(), getZ() + away.z, 1.3);
		} else {
			getNavigation().startMovingTo(target, 1.3);
		}

		if (abilityCooldown == 0 && !holdPosition) {
			if (style.equals("mace") && distance < 12 && isOnGround()) {
				// Elytra mace: launch high, then dive.
				setVelocity((target.getX() - getX()) * 0.08, 1.35, (target.getZ() - getZ()) * 0.08);
				diveTicks = 80;
				abilityCooldown = 160;
				sound(world, SoundEvents.ENTITY_WITHER_SHOOT, 0.6f, 1.6f);
				return;
			}
			if (style.equals("cart") && distance < 16 && bombTicks == 0) {
				bombPos = new Vec3d(target.getX(), target.getY(), target.getZ());
				bombTicks = 30;
				abilityCooldown = 100;
				swingHand(Hand.MAIN_HAND);
				sound(world, SoundEvents.ENTITY_TNT_PRIMED, 1, 1);
			}
			if (style.equals("sword") && distance > 3 && distance < 12) {
				blinkBehind(world, target);
			}
		}

		if (distance < 3 && attackCooldown == 0) {
			swingHand(Hand.MAIN_HAND);
			tryAttack(world, target);
			// Sword "crit hop" like a player.
			if (style.equals("sword") && isOnGround()) addVelocity(0, 0.3, 0);
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1, target.getZ(), 1, 0, 0, 0, 0);
			attackCooldown = 14;
		}
	}

	private void blinkBehind(ServerWorld world, LivingEntity target) {
		Vec3d look = target.getRotationVector();
		Vec3d spot = new Vec3d(target.getX() - look.x * 1.5, target.getY(), target.getZ() - look.z * 1.5);
		BlockPos pos = BlockPos.ofFloored(spot);
		if (!world.getBlockState(pos).isAir() || !world.getBlockState(pos.up()).isAir()) return;
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 25, 0.3, 0.6, 0.3, 0.02);
		requestTeleport(spot.x, spot.y, spot.z);
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, spot.x, spot.y + 1, spot.z, 25, 0.3, 0.6, 0.3, 0.05);
		sound(world, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1, 0.7f);
		abilityCooldown = 100;
	}

	private void tickDive(ServerWorld world, LivingEntity target) {
		diveTicks--;
		fallDistance = 0;
		// Two particle "wings".
		double side = Math.toRadians(bodyYaw);
		for (int i = 1; i <= 4; i++) {
			double x = Math.cos(side) * i * 0.3, z = Math.sin(side) * i * 0.3;
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + x, getY() + 1.2, getZ() + z, 1, 0, 0, 0, 0);
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() - x, getY() + 1.2, getZ() - z, 1, 0, 0, 0, 0);
		}
		if (target != null && getVelocity().y < 0) {
			setVelocity((target.getX() - getX()) * 0.25, Math.max(getVelocity().y - 0.1, -1.2), (target.getZ() - getZ()) * 0.25);
			if (distanceTo(target) < 3) {
				swingHand(Hand.MAIN_HAND);
				target.damage(world, world.getDamageSources().mobAttack(this), 14);
				target.takeKnockback(1.2, getX() - target.getX(), getZ() - target.getZ());
				world.spawnParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(), target.getZ(), 4, 1, 0.2, 1, 0);
				sound(world, SoundEvents.ITEM_MACE_SMASH_GROUND_HEAVY, 1, 1);
				setVelocity(0, 0.4, 0);
				diveTicks = 0;
			}
		}
		if (diveTicks < 70 && isOnGround()) diveTicks = 0;
	}

	private void tickBomb(ServerWorld world) {
		if (bombTicks <= 0) return;
		bombTicks--;
		// Warning ring so targets can dodge.
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4 + bombTicks * 0.2;
			world.spawnParticles(ParticleTypes.WITCH, bombPos.x + Math.cos(a) * 2, bombPos.y + 0.2, bombPos.z + Math.sin(a) * 2, 1, 0, 0, 0, 0);
		}
		if (bombTicks == 0) {
			// NONE = hurts entities but never breaks blocks.
			world.createExplosion(this, bombPos.x, bombPos.y + 0.5, bombPos.z, 3.0f, World.ExplosionSourceType.NONE);
		}
	}

	private void heal(ServerWorld world) {
		if (healCooldown == 0 && getHealth() < getMaxHealth() * 0.5f) {
			heal(8);
			addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));
			addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 600, 1));
			swingHand(Hand.OFF_HAND);
			world.spawnParticles(ParticleTypes.HEART, getX(), getY() + 2, getZ(), 6, 0.4, 0.3, 0.4, 0);
			sound(world, SoundEvents.ENTITY_PLAYER_BURP, 1, 0.8f);
			healCooldown = 300;
		}
	}

	private void sound(ServerWorld world, net.minecraft.sound.SoundEvent event, float volume, float pitch) {
		world.playSound(null, getX(), getY(), getZ(), event, SoundCategory.PLAYERS, volume, pitch);
	}
}
