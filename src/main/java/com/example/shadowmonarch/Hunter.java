package com.example.shadowmonarch;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** A player's level, XP, mana, army and daily quest. Saved on the player and kept after death. */
public final class Hunter {
    public static final int QUEST_KILLS = 10;

    public static CompoundTag data(Player player) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        CompoundTag mine = persisted.getCompoundOrEmpty(ShadowMonarch.MODID);
        persisted.put(ShadowMonarch.MODID, mine);
        return mine;
    }

    public static int level(Player p) { return Math.max(1, data(p).getIntOr("level", 1)); }
    public static int maxMana(Player p) { return 50 + level(p) * 10; }
    public static int maxArmy(Player p) { return 3 + level(p) / 5; }
    public static double mana(Player p) { return data(p).getDoubleOr("mana", 0); }

    public static void setMana(Player p, double value) {
        data(p).putDouble("mana", Math.max(0, Math.min(maxMana(p), value)));
    }

    public static boolean spendMana(ServerPlayer p, int cost) {
        if (mana(p) < cost) {
            say(p, "Not enough mana (" + (int) mana(p) + "/" + cost + ")");
            return false;
        }
        setMana(p, mana(p) - cost);
        return true;
    }

    public static ListTag army(Player p) {
        CompoundTag data = data(p);
        ListTag list = data.getListOrEmpty("army");
        data.put("army", list);
        return list;
    }

    public static void addXp(ServerPlayer p, int amount) {
        CompoundTag data = data(p);
        int level = level(p);
        int xp = data.getIntOr("xp", 0) + amount;
        boolean levelled = false;
        while (xp >= level * 50 && level < 100) {
            xp -= level * 50;
            level++;
            levelled = true;
        }
        data.putInt("xp", xp);
        data.putInt("level", level);
        if (levelled) {
            applyStats(p);
            p.setHealth(p.getMaxHealth());
            setMana(p, maxMana(p));
            p.sendSystemMessage(Component.literal("[System] Level up! You are now level " + level)
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    /** Counts a kill toward today's quest (one quest per 20 minutes of game time). */
    public static void questKill(ServerPlayer p) {
        CompoundTag data = data(p);
        long day = p.level().getGameTime() / 24000L;
        if (data.getLongOr("questDay", -1) != day) {
            data.putLong("questDay", day);
            data.putInt("questKills", 0);
        }
        int kills = data.getIntOr("questKills", 0) + 1;
        data.putInt("questKills", kills);
        if (kills == QUEST_KILLS) {
            p.sendSystemMessage(Component.literal("[System] Daily quest complete: +100 XP, full recovery")
                    .withStyle(ChatFormatting.GOLD));
            p.setHealth(p.getMaxHealth());
            p.getFoodData().setFoodLevel(20);
            addXp(p, 100);
        }
    }

    public static void applyStats(ServerPlayer p) {
        int extra = level(p) - 1;
        modify(p, Attributes.MAX_HEALTH, "health", Math.min(40, extra));
        modify(p, Attributes.ATTACK_DAMAGE, "damage", Math.min(10, extra * 0.25));
        modify(p, Attributes.MOVEMENT_SPEED, "speed", Math.min(0.04, extra * 0.001));
    }

    private static void modify(ServerPlayer p, Holder<Attribute> attribute, String name, double amount) {
        AttributeInstance instance = p.getAttribute(attribute);
        if (instance == null) return;
        Identifier id = Identifier.fromNamespaceAndPath(ShadowMonarch.MODID, name);
        instance.removeModifier(id);
        instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    public static void say(ServerPlayer p, String text) {
        p.sendOverlayMessage(Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
