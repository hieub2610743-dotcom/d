package com.smp.market.entity;

import com.smp.market.model.NpcRole;
import com.smp.market.network.ModPackets;
import com.smp.market.service.MarketService;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public class MarketNpcEntity extends PathAwareEntity {
    private final NpcRole role;

    public MarketNpcEntity(EntityType<? extends MarketNpcEntity> entityType, World world, NpcRole role) {
        super(entityType, world);
        this.role = role;
        this.setPersistent();
        this.setCustomNameVisible(true);
        if (!this.hasCustomName()) {
            this.setCustomName(Text.literal(role.formattedNameTag));
        }
    }

    public static DefaultAttributeContainer.Builder createNpcAttributes() {
        return PathAwareEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0);
    }

    public NpcRole getRole() {
        return this.role;
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(1, new LookAtEntityGoal(this, PlayerEntity.class, 8.0f, 0.05f));
        this.goalSelector.add(2, new LookAroundGoal(this));
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND) {
            return ActionResult.PASS;
        }
        if (!this.getWorld().isClient() && player instanceof ServerPlayerEntity serverPlayer) {
            this.playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, 0.7f, 1.0f);
            if (this.role == NpcRole.ELENA) {
                ModPackets.sendOpenDialogue(serverPlayer, this);
            } else {
                MarketService.openForPlayer(serverPlayer, this);
            }
        }
        return ActionResult.success(this.getWorld().isClient());
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return true;
    }

    @Override
    public boolean isFireImmune() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushAway(Entity entity) {
        // Stationary NPC
    }

    @Override
    public void pushAwayFrom(Entity entity) {
        // Stationary NPC
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    @Override
    public boolean cannotDespawn() {
        return true;
    }

    @Override
    public boolean canBeLeashedBy(PlayerEntity player) {
        return false;
    }

    @Override
    public boolean isAffectedBySplashPotions() {
        return false;
    }

    @Override
    public boolean canUsePortals() {
        return false;
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        this.setPersistent();
        if (!this.hasCustomName()) {
            this.setCustomName(Text.literal(this.role.formattedNameTag));
        }
        this.setCustomNameVisible(true);
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putString("MarketRole", this.role.id);
    }
}
