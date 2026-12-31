package com.example.shadowmonarch;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(ShadowMonarch.MODID)
public class ShadowMonarch {
    public static final String MODID = "shadowmonarch";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final RegistryObject<Item> CORE = ITEMS.register("shadow_core",
            () -> new ShadowCoreItem(new Item.Properties().setId(ITEMS.key("shadow_core")).stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> FANG = ITEMS.register("shadow_fang",
            () -> new ShadowFangItem(new Item.Properties().setId(ITEMS.key("shadow_fang")).stacksTo(1).fireResistant()));

    public ShadowMonarch(FMLJavaModLoadingContext context) {
        ITEMS.register(context.getModBusGroup());
        BuildCreativeModeTabContentsEvent.BUS.addListener(ShadowMonarch::addToTabs);
        new ShadowEvents().register();
    }

    private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(CORE);
            event.accept(FANG);
        }
    }
}
