package com.hollingsworth.arsnouveau.client.renderer.item;

import com.hollingsworth.arsnouveau.client.renderer.tile.GenericModel;
import com.hollingsworth.arsnouveau.common.block.tile.MobJarTile;
import com.hollingsworth.arsnouveau.common.items.MobJarItem;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class MobJarItemRenderer extends FixedGeoItemRenderer<MobJarItem> {

    public MobJarItemRenderer() {
        super(new GenericModel("mob_jar"));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight, int pPackedOverlay) {
        if(transformType == ItemDisplayContext.GUI){
            pPackedLight = LightTexture.FULL_BRIGHT;
            pPackedOverlay = LightTexture.FULL_BRIGHT;
        }
        super.renderByItem(stack, transformType, pPoseStack, pBuffer, pPackedLight, pPackedOverlay);

        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Entity entity = MobJarItem.fromItem(stack, mc.level);
        if (entity == null) return;

        var pos = mc.player.getOnPos().above();
        var jarTile = new MobJarTile(pos, BlockRegistry.MOB_JAR.defaultBlockState());
        jarTile.setLevel(mc.level);
        jarTile.cachedEntity = entity;
        entity.setPos(pos.getX(), pos.getY(), pos.getZ());
        pPoseStack.pushPose();
        pPoseStack.translate(0, .5, 0);
        mc.getBlockEntityRenderDispatcher().renderItem(jarTile, pPoseStack, pBuffer, pPackedLight, pPackedOverlay);
        pPoseStack.popPose();
    }
}
