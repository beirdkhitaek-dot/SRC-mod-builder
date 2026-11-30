package com.pvpranked.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.pvpranked.FaithfulMace;
import com.pvpranked.PlayerEntityMaceInterface;
import com.pvpranked.enchantments.MaceEnchantmentHelperPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class MaceItem extends Item {
    private final Multimap<Attribute, AttributeModifier> modifiers;

    public MaceItem(Properties properties) {
        super(properties);
        this.modifiers = ImmutableMultimap.<Attribute, AttributeModifier>builder()
                .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", 5.0, AttributeModifier.Operation.ADDITION))
                .put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", -3.4F, AttributeModifier.Operation.ADDITION))
                .build();
    }

    @Override
    @SuppressWarnings("deprecation")
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !player.isCreative();
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        float fallDistance = attacker.fallDistance;
        if (target.level() instanceof ServerLevel level && shouldSmash(attacker)) {
            smash(level, target, attacker);
        }
        if (!attacker.level().isClientSide && !stack.isEmpty()) {
            if (attacker instanceof ServerPlayer player) {
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
            }
            if (shouldSmash(attacker)) {
                attacker.resetFallDistance();
            }
        }
        MaceEnchantmentHelperPort.windBurst(stack, attacker, fallDistance);
        return true;
    }

    private void smash(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        attacker.setDeltaMovement(attacker.getDeltaMovement().with(Direction.Axis.Y, 0.01F));
        if (attacker instanceof ServerPlayer player) {
            PlayerEntityMaceInterface data = (PlayerEntityMaceInterface) player;
            Vec3 old = data.faithfulmace$impactPos();
            boolean keep = data.faithfulmace$ignoreFall() && old != null && old.y <= player.position().y;
            data.faithfulmace$setImpactPos(keep ? old : player.position());
            data.faithfulmace$setIgnoreFall(true);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            if (target.onGround()) {
                data.faithfulmace$setExtraParticles(true);
            }
        }
        SoundEvent sound = !target.onGround() ? FaithfulMace.SMASH_AIR.get()
                : attacker.fallDistance > 5.0F ? FaithfulMace.SMASH_GROUND_HEAVY.get() : FaithfulMace.SMASH_GROUND.get();
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), sound, attacker.getSoundSource(), 1.0F, 1.0F);
        knockback(level, attacker, target);
    }

    private static void knockback(Level level, Entity attacker, Entity attacked) {
        level.levelEvent(FaithfulMace.MACE_SMASH_WORLD_EVENT_ID, attacked.getOnPos(), 750);
        level.getEntitiesOfClass(LivingEntity.class, attacked.getBoundingBox().inflate(3.5), e -> canKnock(attacker, attacked, e)).forEach(e -> {
            Vec3 offset = e.position().subtract(attacked.position());
            double power = (3.5 - offset.length()) * 0.7F * (attacker.fallDistance > 5.0F ? 2 : 1)
                    * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (power > 0.0) {
                Vec3 push = offset.normalize().scale(power);
                e.push(push.x, 0.7F, push.z);
                if (e instanceof ServerPlayer player) {
                    player.connection.send(new ClientboundSetEntityMotionPacket(player));
                }
            }
        });
    }

    private static boolean canKnock(Entity attacker, Entity attacked, LivingEntity e) {
        if (e.isSpectator() || e == attacker || e == attacked || attacker.isAlliedTo(e)) return false;
        if (e instanceof TamableAnimal pet && pet.isTame() && attacker.getUUID().equals(pet.getOwnerUUID())) return false;
        if (e instanceof ArmorStand stand && stand.isMarker()) return false;
        return attacked.distanceToSqr(e) <= 12.25;
    }

    public static boolean shouldSmash(LivingEntity attacker) {
        return attacker.fallDistance > 1.5F && !attacker.isFallFlying();
    }

    public float bonusDamage(LivingEntity attacker, Entity target) {
        if (!shouldSmash(attacker)) return 0.0F;
        float fall = attacker.fallDistance;
        float bonus = fall <= 3.0F ? 4.0F * fall : fall <= 8.0F ? 12.0F + 2.0F * (fall - 3.0F) : 22.0F + fall - 8.0F;
        if (attacker.level() instanceof ServerLevel) {
            bonus += MaceEnchantmentHelperPort.damagePerBlock(attacker.getMainHandItem()) * fall;
        }
        return bonus;
    }
}
