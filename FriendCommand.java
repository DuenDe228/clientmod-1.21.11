package dev.clientmod.friendinv;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import dev.clientmod.ClientMod;
import dev.clientmod.ModRuntime;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;

import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class FriendCommand {
    private static RequiredArgumentBuilder<FabricClientCommandSource, String> nickOnline() {
        return argument("nick", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(ctx.getSource().getPlayerNames(), b));
    }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        FriendManager fm = ClientMod.FRIENDS;
        ShareManager sm = ClientMod.SHARE;

        dispatcher.register(literal("friendinv")
                .then(literal("add").then(nickOnline().executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    String nick = StringArgumentType.getString(ctx, "nick");
                    ctx.getSource().sendFeedback(Text.literal(fm.add(nick)
                            ? "[FriendInv] Добавлен: " + nick + " (панель в меню Esc; пусть он сделает /friendinv allow <твой ник>)"
                            : "[FriendInv] " + nick + " уже в списке"));
                    return 1;
                })))
                .then(literal("remove").then(argument("nick", StringArgumentType.word())
                        .suggests((ctx, b) -> CommandSource.suggestMatching(fm.names(), b))
                        .executes(ctx -> {
                            if (ModRuntime.isDisabled()) return 0;
                            String nick = StringArgumentType.getString(ctx, "nick");
                            ctx.getSource().sendFeedback(Text.literal(fm.remove(nick)
                                    ? "[FriendInv] Удалён: " + nick
                                    : "[FriendInv] " + nick + " не найден в списке"));
                            return 1;
                        })))
                .then(literal("list").executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    List<String> names = fm.names();
                    ctx.getSource().sendFeedback(Text.literal(names.isEmpty()
                            ? "[FriendInv] Список пуст"
                            : "[FriendInv] Наблюдаю за: " + String.join(", ", names)));
                    return 1;
                }))
                .then(literal("clear").executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    fm.clear();
                    ctx.getSource().sendFeedback(Text.literal("[FriendInv] Список очищен"));
                    return 1;
                }))
                .then(literal("toggle").executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    boolean on = fm.toggle();
                    ctx.getSource().sendFeedback(Text.literal("[FriendInv] Панель " + (on ? "включена" : "выключена")));
                    return 1;
                }))
                .then(literal("events").executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    ClientMod.FRIEND_EVENTS = !ClientMod.FRIEND_EVENTS;
                    ctx.getSource().sendFeedback(Text.literal("[FriendInv] Лента смены экипировки "
                            + (ClientMod.FRIEND_EVENTS ? "включена" : "выключена")));
                    return 1;
                }))
                .then(literal("inv").then(argument("nick", StringArgumentType.word())
                        .suggests((ctx, b) -> CommandSource.suggestMatching(fm.names(), b))
                        .executes(ctx -> {
                            if (ModRuntime.isDisabled()) return 0;
                            String nick = StringArgumentType.getString(ctx, "nick");
                            if (!InvCache.serverHasMod()) {
                                ctx.getSource().sendFeedback(Text.literal(
                                        "[FriendInv] На этом сервере нет мода FriendInv — обмен инвентарём невозможен."));
                                return 0;
                            }
                            InvCache.requestAndPrint(nick);
                            return 1;
                        })))
                .then(literal("allow").then(nickOnline().executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    String nick = StringArgumentType.getString(ctx, "nick");
                    boolean added = sm.add(nick);
                    ClientMod.sendShareList();
                    ctx.getSource().sendFeedback(Text.literal(added
                            ? "[FriendInv] " + nick + " теперь может видеть твой инвентарь"
                            : "[FriendInv] " + nick + " уже имеет доступ"));
                    return 1;
                })))
                .then(literal("deny").then(argument("nick", StringArgumentType.word())
                        .suggests((ctx, b) -> CommandSource.suggestMatching(sm.names(), b))
                        .executes(ctx -> {
                            if (ModRuntime.isDisabled()) return 0;
                            String nick = StringArgumentType.getString(ctx, "nick");
                            boolean removed = sm.remove(nick);
                            ClientMod.sendShareList();
                            ctx.getSource().sendFeedback(Text.literal(removed
                                    ? "[FriendInv] Доступ для " + nick + " отозван"
                                    : "[FriendInv] У " + nick + " не было доступа"));
                            return 1;
                        })))
                .then(literal("allowed").executes(ctx -> {
                    if (ModRuntime.isDisabled()) return 0;
                    List<String> names = sm.names();
                    ctx.getSource().sendFeedback(Text.literal(names.isEmpty()
                            ? "[FriendInv] Твой инвентарь никому не доступен"
                            : "[FriendInv] Твой инвентарь видят: " + String.join(", ", names)));
                    return 1;
                }))
        );
    }
}
