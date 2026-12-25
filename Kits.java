package com.example.witherose;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;

public class Kits {
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	// Kept in memory only: cleared when the game or server restarts.
	private static final Map<UUID, Map<EquipmentSlot, ItemStack>> DEATH_KITS = new HashMap<>();

	public static void rememberDeath(ServerPlayerEntity player) {
		Map<EquipmentSlot, ItemStack> kit = new HashMap<>();
		for (EquipmentSlot slot : ARMOR) {
			kit.put(slot, player.getEquippedStack(slot).copy());
		}
		ItemStack weapon = player.getMainHandStack().copy();
		for (int i = 0; i < player.getInventory().size(); i++) {
			ItemStack stack = player.getInventory().getStack(i);
			if (stack.isOf(Items.MACE)) {
				weapon = stack.copy();
				break;
			}
			if (stack.isIn(ItemTags.SWORDS)) {
				weapon = stack.copy();
			}
		}
		kit.put(EquipmentSlot.MAINHAND, weapon);
		DEATH_KITS.put(player.getUuid(), kit);
	}

	/** Dresses an ally. Returns false if there is no saved death kit for "echo". */
	public static boolean equip(CorruptedEntity ally, ServerPlayerEntity owner, String kit) {
		if (kit.equals("echo")) {
			Map<EquipmentSlot, ItemStack> saved = DEATH_KITS.get(owner.getUuid());
			if (saved == null) {
				return false;
			}
			saved.forEach((slot, stack) -> ally.equipStack(slot, stack.copy()));
			return true;
		}
		ally.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
		ally.equipStack(EquipmentSlot.CHEST, new ItemStack(kit.equals("mace") ? Items.ELYTRA : Items.NETHERITE_CHESTPLATE));
		ally.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
		ally.equipStack(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
		ally.equipStack(EquipmentSlot.MAINHAND, new ItemStack(switch (kit) {
			case "mace" -> Items.MACE;
			case "cart" -> Items.TNT_MINECART;
			default -> Items.NETHERITE_SWORD;
		}));
		ally.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		return true;
	}
}
