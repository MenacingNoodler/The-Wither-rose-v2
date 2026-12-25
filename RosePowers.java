package com.example.witherose;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

public class RosePowers {
	private static final Map<UUID, Integer> VINE_READY = new HashMap<>();
	private static int ticks;

	public static boolean hasRose(ServerPlayerEntity player) {
		for (int i = 0; i < player.getInventory().size(); i++) {
			if (player.getInventory().getStack(i).isOf(WitherRoseMod.ROSE)) return true;
		}
		return false;
	}

	public static void tick(MinecraftServer server) {
		ticks++;
		if (ticks % 10 == 0) {
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				updatePlayer(player);
			}
		}
		updateHorde(server);
	}

	private static void updatePlayer(ServerPlayerEntity player) {
		if (!player.isAlive()) return;
		EntityAttributeInstance health = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
		if (health == null) return;
		boolean boosted = health.hasModifier(WitherRoseMod.id("hearts"));
		if (hasRose(player)) {
			if (!boosted) {
				// +60 health points = 30 extra hearts.
				health.addPersistentModifier(new EntityAttributeModifier(WitherRoseMod.id("hearts"), 60,
						EntityAttributeModifier.Operation.ADD_VALUE));
				player.heal(60);
			}
			if (ticks % 100 == 0 || !boosted) {
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 220, 0, true, false, true));
				player.addStatusEffect(new StatusEffectInstance(StatusEffects.SATURATION, 2, 0, true, false, true));
			}
		} else if (boosted) {
			health.removeModifier(WitherRoseMod.id("hearts"));
			if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
		}
	}

	/** Keeps vanilla horde mobs pointed at the owner's enemies instead of the owner. */
	private static void updateHorde(MinecraftServer server) {
		if (ticks % 2 != 0) return;
		for (ServerWorld world : server.getWorlds()) {
			for (var entity : world.iterateEntities()) {
				if (!(entity instanceof MobEntity mob) || !mob.getCommandTags().contains("wr_horde")) continue;
				String ownerId = WitherRoseMod.ownerOf(mob);
				var owners = world.getPlayers(p -> p.getUuidAsString().equals(ownerId));
				LivingEntity target = null;
				if (!owners.isEmpty()) {
					ServerPlayerEntity owner = owners.get(0);
					target = pick(mob, owner.getAttacker());
					if (target == null) target = pick(mob, owner.getAttacking());
					if (target == null) {
						for (HostileEntity other : world.getEntitiesByClass(HostileEntity.class,
								mob.getBoundingBox().expand(12), e -> pick(mob, e) != null)) {
							target = other;
							break;
						}
					}
					if (target == null && mob.squaredDistanceTo(owner) > 36) {
						mob.getNavigation().startMovingTo(owner, 1.2);
					}
				}
				mob.setTarget(target);
			}
		}
	}

	private static LivingEntity pick(MobEntity mob, LivingEntity e) {
		if (e == null || !e.isAlive() || e == mob || WitherRoseMod.sameTeam(mob, e)) return null;
		if (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) return null;
		return mob.squaredDistanceTo(e) < 24 * 24 ? e : null;
	}

	/** Vine burst: particle vines lash every non-allied player and monster within 8 blocks. */
	public static boolean vines(ServerPlayerEntity player) {
		int now = player.age;
		if (Math.abs(now - VINE_READY.getOrDefault(player.getUuid(), -1000)) < 200) return false;
		VINE_READY.put(player.getUuid(), now);
		ServerWorld world = (ServerWorld) player.getEntityWorld();

		for (LivingEntity target : world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(8),
				e -> e != player && e.isAlive() && !WitherRoseMod.sameTeam(player, e)
						&& (e instanceof PlayerEntity || e instanceof HostileEntity))) {
			for (int i = 0; i <= 30; i++) {
				double t = i / 30.0;
				double x = player.getX() + (target.getX() - player.getX()) * t;
				double y = player.getY() + 0.2 + (target.getY() - player.getY()) * t + Math.sin(t * Math.PI) * 1.5;
				double z = player.getZ() + (target.getZ() - player.getZ()) * t;
				world.spawnParticles(ParticleTypes.SQUID_INK, x + Math.sin(t * 18) * 0.3, y, z + Math.cos(t * 18) * 0.3, 1, 0, 0, 0, 0);
				world.spawnParticles(ParticleTypes.WITCH, x, y, z, 1, 0, 0, 0, 0);
			}
			target.damage(world, world.getDamageSources().indirectMagic(player, player), 8);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 80, 1), player);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2), player);
		}
		world.spawnParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 0.2, player.getZ(), 60, 3, 0.1, 3, 0.02);
		world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_WITHER_SHOOT,
				SoundCategory.PLAYERS, 1, 0.5f);
		return true;
	}
}
