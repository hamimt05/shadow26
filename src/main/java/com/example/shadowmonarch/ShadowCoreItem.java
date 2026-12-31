package com.example.shadowmonarch;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Use: arise (near a fresh kill) or summon. Sneak + use: dismiss. */
public class ShadowCoreItem extends Item {
    public ShadowCoreItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            if (p.isShiftKeyDown()) {
                Shadows.dismissAll(p);
                Hunter.say(p, "Shadows dismissed");
            } else if (!Shadows.arise(p)) {
                Shadows.summonAll(p);
            }
            p.getCooldowns().addCooldown(p.getItemInHand(hand), 20);
        }
        return InteractionResult.SUCCESS;
    }
}
