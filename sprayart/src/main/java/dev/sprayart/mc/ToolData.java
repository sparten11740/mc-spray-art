package dev.sprayart.mc;

import java.util.function.Consumer;
//? if >=1.21
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
//? if >=1.21
import net.minecraft.world.item.component.CustomData;

/** What a tool is set to is kept on the item, so everyone who sees it knows. */
final class ToolData {
    private ToolData() {
    }

    /** To be read only, as a change to it may be lost. */
    static CompoundTag read(ItemStack stack) {
        //? if >=1.21 {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        //?} else
        /*return stack.hasTag() ? stack.getTag() : new CompoundTag();*/
    }

    static void change(ItemStack stack, Consumer<CompoundTag> change) {
        //? if >=1.21 {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, change);
        //?} else
        /*change.accept(stack.getOrCreateTag());*/
    }
}
