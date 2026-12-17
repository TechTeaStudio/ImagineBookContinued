package io.github.jumperonjava.imaginebook.compat;

import io.github.jumperonjava.imaginebook.Config;
import io.github.jumperonjava.imaginebook.util.ImageWriter;
import io.github.jumperonjava.imaginebook.util.PageCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;

import java.util.List;
import java.util.Optional;

/**
 * The game side of {@link PageCommand}: writes the page into the book and quill in the main hand and
 * sends the same packet the book editor sends when it saves, so the server sees an ordinary edit.
 * The command never reaches the server.
 */
public final class BookCommand {
    private BookCommand() {}

    public static void run(String command) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        try {
            PageCommand.Request request = PageCommand.parse(command);
            ItemStack stack = player.getMainHandItem();
            if (!stack.is(Items.WRITABLE_BOOK)) {
                say(player, "imaginebook.command.no_book");
                return;
            }
            WritableBookContent content = stack.getOrDefault(DataComponents.WRITABLE_BOOK_CONTENT, WritableBookContent.EMPTY);
            List<String> pages = content.getPages(false).toList();
            Config.Data settings = Config.INSTANCE.data();
            String text = ImageWriter.write(request.image(), false, settings.compatLinks, I18n.get("imaginebook.hidden.caption"));
            List<String> next = PageCommand.setPage(pages, request.page(), text);
            stack.set(DataComponents.WRITABLE_BOOK_CONTENT, content.withReplacedPages(next.stream().map(Filterable::passThrough).toList()));
            player.connection.send(new ServerboundEditBookPacket(player.getInventory().getSelectedSlot(), next, Optional.empty()));
            player.sendSystemMessage(Component.translatable("imaginebook.command.done", request.page()));
        } catch (IllegalArgumentException e) {
            String key = "page".equals(e.getMessage()) ? "imaginebook.command.bad_page" : "imaginebook.command.usage";
            player.sendSystemMessage(Component.translatable(key, PageCommand.USAGE));
        }
    }

    private static void say(LocalPlayer player, String key) {
        player.sendSystemMessage(Component.translatable(key));
    }
}
