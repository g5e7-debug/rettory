package com.rettory.client;

import com.rettory.Rettory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Клиентские события на MOD-шине: регистрация клавиши переключения подсветки.
 */
@Mod.EventBusSubscriber(modid = Rettory.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientModEvents {

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ChestHighlightClient.TOGGLE_KEY);
    }
}
