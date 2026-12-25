package com.example.witherose.client;

import com.example.witherose.CorruptedEntity;
import com.example.witherose.WitherRoseMod;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.EquipmentModelData;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.Identifier;

public class CorruptedRenderer extends BipedEntityRenderer<CorruptedEntity, BipedEntityRenderState, BipedEntityModel<BipedEntityRenderState>> {
	private static final Identifier SKIN = WitherRoseMod.id("textures/entity/corrupted.png");

	public CorruptedRenderer(EntityRendererFactory.Context context) {
		super(context, new BipedEntityModel<>(context.getPart(EntityModelLayers.ZOMBIE)), 0.5f);
		addFeature(new ArmorFeatureRenderer<>(this,
				EquipmentModelData.mapToEntityModel(EntityModelLayers.ZOMBIE_EQUIPMENT, context.getEntityModels(), BipedEntityModel::new),
				context.getEquipmentRenderer()));
	}

	@Override
	public BipedEntityRenderState createRenderState() {
		return new BipedEntityRenderState();
	}

	@Override
	public Identifier getTexture(BipedEntityRenderState state) {
		return SKIN;
	}
}
