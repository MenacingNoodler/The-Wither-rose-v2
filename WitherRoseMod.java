package com.example.witherose;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DeathProtectionComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class WitherRoseMod implements ModInitializer {
	public static final String ID = "witherose";
	public static Item ROSE;
	public static EntityType<CorruptedEntity> CORRUPTED;

	public static Identifier id(String path) {
		return Identifier.of(ID, path);
	}

	@Override
	public void onInitialize() {
		// A plain Item (not a block item), so it can never be placed.
		RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, id("corrupted_rose"));
		ROSE = Registry.register(Registries.ITEM, itemKey, new Item(new Item.Settings()
				.registryKey(itemKey)
				.maxCount(1)
				.rarity(Rarity.EPIC)
				// Vanilla totem behaviour: hold it in either hand and it pops instead of you dying.
				.component(DataComponentTypes.DEATH_PROTECTION, DeathProtectionComponent.TOTEM_OF_UNDYING)));

		RegistryKey<EntityType<?>> entityKey = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("corrupted"));
		CORRUPTED = Registry.register(Registries.ENTITY_TYPE, entityKey,
				EntityType.Builder.create(CorruptedEntity::new, SpawnGroup.MISC)
						.dimensions(0.6f, 1.95f)
						.maxTrackingRange(10)
						.build(entityKey));
		FabricDefaultAttributeRegistry.register(CORRUPTED, CorruptedEntity.attributes());

		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> RoseCommand.register(dispatcher));
		ServerTickEvents.END_SERVER_TICK.register(RosePowers::tick);

		// No friendly fire between an owner and their own army.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			Entity attacker = source.getAttacker();
			return attacker == null || attacker == victim || !sameTeam(attacker, victim);
		});

		// Remember the gear you died with, for the "echo" ally.
		ServerLivingEntityEvents.ALLOW_DEATH.register((victim, source, amount) -> {
			if (victim instanceof ServerPlayerEntity player) {
				Kits.rememberDeath(player);
			}
			return true;
		});
	}

	/** The UUID of whoever this entity belongs to. Players belong to themselves. */
	public static String ownerOf(Entity entity) {
		if (entity instanceof ServerPlayerEntity) {
			return entity.getUuidAsString();
		}
		for (String tag : entity.getCommandTags()) {
			if (tag.startsWith("wr_owner:")) {
				return tag.substring("wr_owner:".length());
			}
		}
		return "";
	}

	public static boolean sameTeam(Entity a, LivingEntity b) {
		String owner = ownerOf(a);
		return !owner.isEmpty() && owner.equals(ownerOf(b));
	}
}
