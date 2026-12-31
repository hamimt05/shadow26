package com.example.shadowmonarch;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Use: Shadow Step (level 3). Sneak + use: Unseen Hand (level 7). */
public class ShadowFangItem extends Item {
    public ShadowFangItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            if (p.isShiftKeyDown()) unseenHand(p, hand);
            else shadowStep(p, hand);
        }
        return InteractionResult.SUCCESS;
    }

    private void shadowStep(ServerPlayer p, InteractionHand hand) {
        if (Hunter.level(p) < 3) { Hunter.say(p, "Shadow Step unlocks at level 3"); return; }
        LivingEntity target = lookedAt(p);
        if (target == null) { Hunter.say(p, "Look at a target"); return; }

        Vec3 facing = Vec3.directionFromRotation(0, target.getYRot());
        Vec3 behind = target.position().subtract(facing.scale(1.5));
        AABB moved = p.getBoundingBox().move(behind.subtract(p.position()));
        if (!p.level().noCollision(p, moved)) { Hunter.say(p, "No room behind the target"); return; }
        if (!Hunter.spendMana(p, 15)) return;

        Shadows.particles(p.level(), p.getX(), p.getY() + 1, p.getZ(), 30);
        p.teleportTo(behind.x, behind.y, behind.z);
        p.getCooldowns().addCooldown(p.getItemInHand(hand), 40);
    }

    /** The closest living thing on the player's line of sight, within 16 blocks. */
    private LivingEntity lookedAt(ServerPlayer p) {
        Vec3 start = p.getEyePosition();
        Vec3 end = p.pick(16, 1.0F, false).getLocation(); // stops at walls
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(17))) {
            if (e == p || !e.isAlive() || p.getUUID().equals(Shadows.owner(e))) continue;
            if (e.getBoundingBox().inflate(0.3).clip(start, end).isEmpty()) continue;
            double distance = e.distanceToSqr(p);
            if (distance < bestDistance) {
                best = e;
                bestDistance = distance;
            }
        }
        return best;
    }

    private void unseenHand(ServerPlayer p, InteractionHand hand) {
        if (Hunter.level(p) < 7) { Hunter.say(p, "Unseen Hand unlocks at level 7"); return; }
        if (!Hunter.spendMana(p, 30)) return;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8))) {
            if (e == p || e instanceof Player || p.getUUID().equals(Shadows.owner(e))) continue;
            Vec3 away = e.position().subtract(p.position()).normalize();
            e.hurtServer(p.level(), p.damageSources().playerAttack(p), 4 + Hunter.level(p) * 0.3F);
            e.push(away.x * 1.6, 0.6, away.z * 1.6);
        }
        Shadows.particles(p.level(), p.getX(), p.getY() + 1, p.getZ(), 80);
        p.getCooldowns().addCooldown(p.getItemInHand(hand), 100);
    }
}
