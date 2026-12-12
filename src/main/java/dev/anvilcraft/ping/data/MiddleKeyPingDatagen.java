package dev.anvilcraft.ping.data;

import dev.anvilcraft.ping.MiddleKeyPing;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = MiddleKeyPing.MOD_ID)
public class MiddleKeyPingDatagen {
    @SubscribeEvent
    public static void gatherData(GatherDataEvent.Client event) {
        event.addProvider(MiddleKeyPingLanguageProvider::new);
    }
}
