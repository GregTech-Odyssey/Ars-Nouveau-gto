package com.hollingsworth.arsnouveau.common.potions;

import com.hollingsworth.arsnouveau.common.network.Networking;
import com.hollingsworth.arsnouveau.common.network.PacketUpdateFlight;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

public class FlightEffect extends MobEffect {

    private static final ResourceLocation CREATIVE_FLIGHT_ID = new ResourceLocation("attributeslib", "creative_flight");
    private static final UUID FLIGHT_MODIFIER_UUID = UUID.fromString("3b2c4e10-8a74-4f5b-9c21-6e8f1a2d4b09");
    private static volatile boolean usingCreativeFlightAttribute;

    public FlightEffect() {
        super(MobEffectCategory.BENEFICIAL, 2039587);
    }

    public static void initCreativeFlightAttribute() {
        Attribute creativeFlight = ForgeRegistries.ATTRIBUTES.getValue(CREATIVE_FLIGHT_ID);
        if (creativeFlight != null && ModPotions.FLIGHT_EFFECT.get() instanceof FlightEffect flightEffect) {
            flightEffect.addAttributeModifier(creativeFlight, FLIGHT_MODIFIER_UUID.toString(), 1.0D, AttributeModifier.Operation.ADDITION);
            usingCreativeFlightAttribute = true;
        }
    }

    public static boolean usesCreativeFlightAttribute() {
        return usingCreativeFlightAttribute;
    }

    @Override
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) {
        return modifier.getAmount();
    }

    @Override
    public boolean isDurationEffectTick(int p_76397_1_, int p_76397_2_) {
        return !usingCreativeFlightAttribute;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int p_76394_2_) {
        if (!usingCreativeFlightAttribute && !entity.level().isClientSide && entity instanceof ServerPlayer player && !player.abilities.mayfly) {
            player.abilities.mayfly = true;
            Networking.sendToPlayerClient(new PacketUpdateFlight(true, player.abilities.flying), player);
        }
    }

    @Override
    public void addAttributeModifiers(LivingEntity entity, AttributeMap pAttributeMap, int pAmplifier) {
        super.addAttributeModifiers(entity, pAttributeMap, pAmplifier);
        if (!usingCreativeFlightAttribute && entity instanceof ServerPlayer player) {
            boolean wasFlying = player.abilities.flying;
            player.abilities.mayfly = true;
            player.abilities.flying = wasFlying;
            Networking.sendToPlayerClient(new PacketUpdateFlight(true, wasFlying), player);
        }
    }

    @Override
    public void removeAttributeModifiers(LivingEntity entity, AttributeMap p_111187_2_, int p_111187_3_) {
        super.removeAttributeModifiers(entity, p_111187_2_, p_111187_3_);
        if (!usingCreativeFlightAttribute && entity instanceof ServerPlayer player) {
            boolean canFly = player.isCreative() || entity.isSpectator();
            boolean wasFlying = canFly && player.abilities.flying;
            player.abilities.mayfly = canFly;
            player.abilities.flying = wasFlying;
            Networking.sendToPlayerClient(new PacketUpdateFlight(canFly, wasFlying), player);
        }
    }

    public int getFlightDuration(LivingEntity entity) {
        MobEffectInstance effect = entity.getEffect(ModPotions.FLIGHT_EFFECT.get());
        return effect != null ? effect.getDuration() : 0;
    }
}
