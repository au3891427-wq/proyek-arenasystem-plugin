package id.hadziq.arenasystem.client.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

// $VF: Compiled from KeyBindsScreenAccessor.java
@Mixin(KeyBindsScreen.class)
public interface KeyBindsScreenAccessor {
    @Accessor("selectedKey")
    KeyMapping arenasystem$getSelectedKey();

    @Accessor("resetButton")
    Button arenasystem$getResetButton();

    @Invoker("refreshKeybindLabels")
    void arenasystem$refreshKeybindLabels();
}
