package pl.wynos.customizer;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class Keys {
    public static KeyBinding register() {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.customizer.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.create(Identifier.of("customizer", "main"))));
    }
}
