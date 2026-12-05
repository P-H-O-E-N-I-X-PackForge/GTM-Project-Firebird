package com.gregtechceu.gtceu.integration.recipeviewer;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import org.jetbrains.annotations.Nullable;

/**
 * Opens the recipe viewer on an item, for the places that show blocks outside of the viewer's own slots, like the
 * multiblock preview.
 */
@EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT)
public final class GTViewerLookup {

    /** What to do once the viewer has been closed out to the game: bring back the screen the lookup came from. */
    private static @Nullable Runnable returnTo;
    private static boolean viewerSeen;
    private static int waited;

    private GTViewerLookup() {}

    /** Shows the recipes that make the item (or its uses, with {@code uses}). Returns false if no viewer took it. */
    public static boolean show(ItemStack stack, boolean uses) {
        return show(stack, uses, null);
    }

    /**
     * As {@link #show(ItemStack, boolean)}, and when the viewer is then closed out to the game, {@code back} is run to
     * bring back what was open before. With no {@code back}, the screen that was open is shown again as it was.
     */
    public static boolean show(ItemStack stack, boolean uses, @Nullable Runnable back) {
        if (stack.isEmpty()) return false;
        Screen before = Minecraft.getInstance().screen;
        boolean shown = false;
        if (GTCEu.Mods.isEMILoaded()) shown = Emi.show(stack, uses);
        else if (GTCEu.Mods.isJEILoaded()) shown = Jei.show(stack, uses);
        if (shown) {
            returnTo = back != null ? back : before == null ? null : () -> Minecraft.getInstance().setScreen(before);
            viewerSeen = false;
            waited = 0;
        }
        return shown;
    }

    private static boolean isViewer(Screen screen) {
        String name = screen.getClass().getName();
        return name.startsWith("dev.emi.emi.") || name.startsWith("mezz.jei.");
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (returnTo == null) return;
        Screen current = Minecraft.getInstance().screen;
        if (current != null && isViewer(current)) {
            viewerSeen = true;
            return;
        }
        if (!viewerSeen) {
            // the viewer never opened, or has not yet
            if (++waited > 20) returnTo = null;
            return;
        }
        Runnable back = returnTo;
        returnTo = null;
        // the viewer went back to a screen of its own accord: nothing to do. Closed out to the game: go back.
        if (current == null) back.run();
    }

    private static final class Emi {

        static boolean show(ItemStack stack, boolean uses) {
            var emi = dev.emi.emi.api.stack.EmiStack.of(stack);
            if (uses) dev.emi.emi.api.EmiApi.displayUses(emi);
            else dev.emi.emi.api.EmiApi.displayRecipes(emi);
            return true;
        }
    }

    private static final class Jei {

        static boolean show(ItemStack stack, boolean uses) {
            var runtime = com.gregtechceu.gtceu.integration.recipeviewer.jei.GTJEIPlugin.getRuntime();
            if (runtime == null) return false;
            var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(
                    uses ? mezz.jei.api.recipe.RecipeIngredientRole.INPUT : mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                    mezz.jei.api.constants.VanillaTypes.ITEM_STACK, stack);
            runtime.getRecipesGui().show(focus);
            return true;
        }
    }
}
