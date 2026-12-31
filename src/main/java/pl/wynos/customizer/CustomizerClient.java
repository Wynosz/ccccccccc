package pl.wynos.customizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.option.KeyBinding;

public class CustomizerClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        KeyBinding open = Keys.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new EditorScreen());
            }
        });
    }
}
