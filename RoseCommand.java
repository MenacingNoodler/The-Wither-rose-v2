package com.example.witherose;

import static net.minecraft.server.command.CommandManager.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

public class RoseCommand {
	private interface Action {
		String run(ServerPlayerEntity player, ServerWorld world);
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		var root = literal("witherose")
				// /witherose gives the rose. Needs cheats / operator.
				.then(literal("give").requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
						.executes(c -> give(c.getSource())))
				.executes(c -> {
					if (!CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK).test(c.getSource())) {
						c.getSource().sendError(Text.literal("You need cheats or operator to get the rose."));
						return 0;
					}
					return give(c.getSource());
				});

		for (String kit : new String[] {"sword", "mace", "cart", "echo"}) {
			root.then(literal("summon_" + kit).executes(c -> run(c.getSource(), (p, w) -> summon(p, w, kit))));
		}
		for (String order : new String[] {"follow", "attack", "defend", "stay"}) {
			root.then(literal(order).executes(c -> run(c.getSource(), (p, w) -> {
				for (Entity e : army(p, w)) {
					if (e instanceof CorruptedEntity ally) ally.write("wr_order:", order);
				}
				return "Order: " + order;
			})));
		}
		root.then(literal("horde").executes(c -> run(c.getSource(), RoseCommand::horde)));
		root.then(literal("vines").executes(c -> run(c.getSource(),
				(p, w) -> RosePowers.vines(p) ? "Vines unleashed!" : "Vines are recharging.")));
		root.then(literal("dismiss").executes(c -> run(c.getSource(), (p, w) -> {
			army(p, w).forEach(Entity::discard);
			return "Army dismissed.";
		})));
		dispatcher.register(root);
	}

	private static int give(ServerCommandSource source) throws CommandSyntaxException {
		source.getPlayerOrThrow().getInventory().offerOrDrop(new ItemStack(WitherRoseMod.ROSE));
		source.sendFeedback(() -> Text.literal("The corrupted rose is yours. Right-click it to open the menu."), false);
		return 1;
	}

	/** Everything except "give" only needs you to be carrying the rose. */
	private static int run(ServerCommandSource source, Action action) throws CommandSyntaxException {
		ServerPlayerEntity player = source.getPlayerOrThrow();
		if (!RosePowers.hasRose(player)) {
			source.sendError(Text.literal("You need the corrupted wither rose."));
			return 0;
		}
		String message = action.run(player, (ServerWorld) player.getEntityWorld());
		player.sendMessage(Text.literal(message), true);
		return 1;
	}

	private static List<Entity> army(ServerPlayerEntity player, ServerWorld world) {
		List<Entity> list = new ArrayList<>();
		for (Entity e : world.iterateEntities()) {
			if (!(e instanceof ServerPlayerEntity) && WitherRoseMod.ownerOf(e).equals(player.getUuidAsString())) list.add(e);
		}
		return list;
	}

	private static String summon(ServerPlayerEntity player, ServerWorld world, String kit) {
		if (army(player, world).stream().filter(e -> e instanceof CorruptedEntity).count() >= 4) {
			return "You already have 4 allies.";
		}
		CorruptedEntity ally = WitherRoseMod.CORRUPTED.create(world, SpawnReason.MOB_SUMMONED);
		if (ally == null) return "Summoning failed.";
		if (!Kits.equip(ally, player, kit)) return "No echo yet: die once while carrying gear.";
		ally.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ(), 0, 0);
		ally.addCommandTag("wr_owner:" + player.getUuidAsString());
		ally.write("wr_kit:", kit);
		ally.write("wr_order:", "follow");
		ally.setCustomName(Text.literal("§5Corrupted " + kit));
		ally.setCustomNameVisible(true);
		world.spawnEntity(ally);
		effect(world, ally);
		return "A corrupted " + kit + " fighter rises.";
	}

	private static String horde(ServerPlayerEntity player, ServerWorld world) {
		if (army(player, world).stream().filter(e -> e.getCommandTags().contains("wr_horde")).count() >= 10) {
			return "Your horde is full.";
		}
		List<EntityType<? extends MobEntity>> types = List.of(EntityType.ZOMBIE, EntityType.ZOMBIE,
				EntityType.SKELETON, EntityType.SKELETON, EntityType.WITHER_SKELETON);
		for (int i = 0; i < types.size(); i++) {
			MobEntity mob = types.get(i).create(world, SpawnReason.MOB_SUMMONED);
			if (mob == null) continue;
			double a = i * Math.PI * 2 / types.size();
			mob.refreshPositionAndAngles(player.getX() + Math.cos(a) * 2, player.getY(), player.getZ() + Math.sin(a) * 2, 0, 0);
			mob.addCommandTag("wr_horde");
			mob.addCommandTag("wr_owner:" + player.getUuidAsString());
			// Helmets stop them burning in daylight.
			mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
			if (types.get(i) == EntityType.SKELETON) mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
			if (types.get(i) == EntityType.WITHER_SKELETON) mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
			mob.setPersistent();
			world.spawnEntity(mob);
			effect(world, mob);
		}
		return "The horde rises.";
	}

	private static void effect(ServerWorld world, Entity e) {
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, e.getX(), e.getY() + 0.2, e.getZ(), 30, 0.5, 0.1, 0.5, 0.05);
		world.spawnParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1, e.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
	}
}
