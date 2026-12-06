package dev.itemsize;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class ItemSizeClient implements ClientModInitializer {
    private static boolean open = false;

    @Override
    public void onInitializeClient() {
        ItemSizeConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (open) { open = false; mc.setScreen(new ItemSizeScreen(null)); }
        });
        ClientCommandRegistrationCallback.EVENT.register((d, r) ->
            d.register(ClientCommandManager.literal("itemsize").executes(c -> { open = true; return 1; })));
    }
}
