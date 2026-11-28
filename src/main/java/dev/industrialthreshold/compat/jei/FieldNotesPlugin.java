package dev.industrialthreshold.compat.jei;

import dev.industrialthreshold.core.IndustrialThreshold;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class FieldNotesPlugin implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "field_notes");
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        BuiltInRegistries.ITEM.entrySet().forEach(entry -> {
            var id = entry.getKey().location();
            if (id.getNamespace().equals(IndustrialThreshold.ID))
                registration.addItemStackInfo(entry.getValue().getDefaultInstance(), Component.translatable(id.toLanguageKey("guide")));
        });
    }
}
