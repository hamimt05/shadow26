package com.example.shadowmonarch;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Shadows {
    public static final String OWNER = "ShadowOwner";

    /** The last extractable mob each player killed. */
    public record Corpse(EntityType<?> type, double x, double y, double z, float health, long time, int[] tries) {}

    public static final Map<UUID, Corpse> CORPSES = new HashMap<>();
    /** Player -> (army slot -> summoned entity). */
    public static final Map<UUID, Map<Integer, UUID>> ACTIVE = new HashMap<>();

    public static boolean canExtract(EntityType<?> type) {
        return Set.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.SKELETON,
                EntityTypes.STRAY, EntityTypes.SPIDER, EntityTypes.CAVE_SPIDER, EntityTypes.WITHER_SKELETON,
                EntityTypes.VINDICATOR, EntityTypes.PILLAGER, EntityTypes.BLAZE).contains(type);
    }

    /** The owner of a shadow, or null if the entity is not a shadow. */
    public static UUID owner(Entity e) {
        String id = e.getPersistentData().getStringOr(OWNER, "");
        return id.isEmpty() ? null : UUID.fromString(id);
    }

    public static boolean isShadow(Entity e) { return owner(e) != null; }

    /** Tries to extract the last corpse. Returns false if there is nothing to extract. */
    public static boolean arise(ServerPlayer p) {
        Corpse c = CORPSES.get(p.getUUID());
        if (c == null) return false;
        long age = p.level().getGameTime() - c.time();
        if (age < 0 || age > 600 || p.distanceToSqr(c.x(), c.y(), c.z()) > 144) return false;
        ListTag army = Hunter.army(p);
        if (army.size() >= Hunter.maxArmy(p)) {
            Hunter.say(p, "Your army is full (" + army.size() + "). Use /shadow release to empty it.");
            CORPSES.remove(p.getUUID());
            return true;
        }
        if (!Hunter.spendMana(p, 15)) return true;

        double chance = Math.max(0.15, Math.min(0.95, 0.6 + Hunter.level(p) * 0.03 - c.health() * 0.005));
        particles(p.level(), c.x(), c.y() + 0.5, c.z(), 60);
        if (p.getRandom().nextDouble() < chance) {
            army.add(StringTag.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(c.type()).toString()));
            CORPSES.remove(p.getUUID());
            p.sendSystemMessage(Component.literal("ARISE. " + c.type().getDescription().getString()
                    + " joined your army (" + army.size() + "/" + Hunter.maxArmy(p) + ")")
                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        } else if (++c.tries()[0] >= 3) {
            CORPSES.remove(p.getUUID());
            Hunter.say(p, "The shadow has faded.");
        } else {
            Hunter.say(p, "Extraction failed (" + c.tries()[0] + "/3)");
        }
        return true;
    }

    public static void summonAll(ServerPlayer p) {
        ListTag army = Hunter.army(p);
        if (army.isEmpty()) {
            Hunter.say(p, "You have no shadows. Kill a mob, then use the core near it.");
            return;
        }
        ServerLevel level = p.level();
        Map<Integer, UUID> out = ACTIVE.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        int summoned = 0;
        for (int i = 0; i < army.size(); i++) {
            UUID existing = out.get(i);
            if (existing != null) {
                Entity e = level.getEntity(existing);
                if (e != null && e.isAlive()) continue;
            }
            if (Hunter.mana(p) < 10) break;
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(army.getStringOr(i, "minecraft:zombie")));
            if (!(type.create(level, EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob)) continue;

            double angle = i * 1.3;
            mob.snapTo(p.getX() + Math.cos(angle) * 1.5, p.getY(), p.getZ() + Math.sin(angle) * 1.5,
                    p.getYRot(), 0);
            if (!level.noCollision(mob)) mob.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            mob.getPersistentData().putString(OWNER, p.getUUID().toString());
            mob.setPersistenceRequired();
            mob.setCustomName(Component.literal("Shadow " + type.getDescription().getString())
                    .withStyle(ChatFormatting.DARK_PURPLE));
            mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1, 0, false, false));
            mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, Hunter.level(p) / 10, false, false));
            mob.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0, false, false));
            equip(mob, type);
            out.put(i, mob.getUUID());
            level.addFreshEntity(mob);
            particles(level, mob.getX(), mob.getY() + 0.5, mob.getZ(), 30);
            Hunter.setMana(p, Hunter.mana(p) - 10);
            summoned++;
        }
        Hunter.say(p, summoned > 0 ? "Summoned " + summoned + " shadows" : "No shadows summoned (already out, or low mana)");
    }

    private static void equip(Mob mob, EntityType<?> type) {
        ItemStack weapon = ItemStack.EMPTY;
        if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY) weapon = new ItemStack(Items.BOW);
        else if (type == EntityTypes.PILLAGER) weapon = new ItemStack(Items.CROSSBOW);
        else if (type == EntityTypes.VINDICATOR) weapon = new ItemStack(Items.IRON_AXE);
        else if (type == EntityTypes.WITHER_SKELETON) weapon = new ItemStack(Items.STONE_SWORD);
        if (!weapon.isEmpty()) mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
    }

    public static void dismissAll(ServerPlayer p) {
        Map<Integer, UUID> out = ACTIVE.remove(p.getUUID());
        if (out == null) return;
        for (ServerLevel level : p.level().getServer().getAllLevels()) {
            for (UUID id : out.values()) {
                Entity e = level.getEntity(id);
                if (e != null) {
                    particles(level, e.getX(), e.getY() + 0.5, e.getZ(), 20);
                    e.discard();
                }
            }
        }
    }

    public static void particles(ServerLevel level, double x, double y, double z, int count) {
        level.sendParticles(ParticleTypes.SQUID_INK, x, y, z, count, 0.3, 0.5, 0.3, 0.02);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, count / 3, 0.3, 0.5, 0.3, 0.02);
    }
}
