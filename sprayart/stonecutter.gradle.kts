plugins {
    id("dev.kikugie.stonecutter")
}

// The node the IDE shows and runs; switch with the "Set active project to ..." tasks, and back before committing.
stonecutter active "1.21.1-neoforge"

stonecutter parameters {
    // `//? if fabric`, `//? if neoforge` and `//? if forge` in the sources, from the loader half of the node's name.
    val loader = current.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge", "forge")

    fun rename(since: String, from: String, to: String) =
        replacements.string(current.parsed >= since) { replace(from, to) }

    rename("1.21.11", "resources.ResourceLocation;", "resources.Identifier;")
    rename("1.21.11", "ResourceLocation ", "Identifier ")
    rename("1.21.11", "ResourceLocation.", "Identifier.")
    rename("1.21.11", "ResourceLocation,", "Identifier,")
    rename("1.21.11", "ResourceLocation>", "Identifier>")
    rename("26.1", "gui.GuiGraphics;", "gui.GuiGraphicsExtractor;")
    rename("26.1", "GuiGraphics ", "GuiGraphicsExtractor ")
    rename("26.1", ".drawCenteredString(", ".centeredText(")
    rename("26.2", "entity.EntityType;", "entity.EntityTypes;")
    rename("26.2", "EntityType.", "EntityTypes.")
    rename("26.4", "com.mojang.brigadier.arguments.IntegerArgumentType;",
        "net.minecraft.commands.arguments.IntegerArgument;")
    rename("26.4", "IntegerArgumentType.", "IntegerArgument.")
    rename("26.4", "\"renderHand\"", "\"submitHand\"")
}
