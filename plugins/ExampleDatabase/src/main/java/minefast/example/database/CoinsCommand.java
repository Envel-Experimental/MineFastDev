package minefast.example.database;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * Команда {@code /coins give|take|set <игрок> <число>}.
 *
 * <ul>
 *   <li>{@code give} — прибавить монеты;</li>
 *   <li>{@code take} — забрать (не ниже нуля);</li>
 *   <li>{@code set} — поставить точное число.</li>
 * </ul>
 *
 * <p>Меняет балансы только у тех, у кого есть право {@code minefast.coins.admin}.
 */
public final class CoinsCommand implements CommandExecutor, TabCompleter {

  private static final List<String> ACTIONS = List.of("give", "take", "set");

  private final ExampleDatabasePlugin plugin;

  public CoinsCommand(ExampleDatabasePlugin plugin) {
    this.plugin = plugin;
  }

  @Override
  public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
    if (!sender.hasPermission("minefast.coins.admin")) {
      sender.sendMessage("У тебя нет права менять монеты.");
      return true;
    }

    if (args.length != 3) {
      sender.sendMessage("Использование: /coins give|take|set <игрок> <число>");
      return true;
    }

    String action = args[0].toLowerCase(Locale.ROOT);
    if (!ACTIONS.contains(action)) {
      sender.sendMessage("Неизвестное действие: " + action + ". Можно: give, take, set.");
      return true;
    }

    long amount;
    try {
      amount = Long.parseLong(args[2]);
    } catch (NumberFormatException exception) {
      sender.sendMessage("Число должно быть целым, например 50.");
      return true;
    }

    if (amount < 0) {
      sender.sendMessage("Число не может быть отрицательным.");
      return true;
    }
    if (amount == 0 && !action.equals("set")) {
      sender.sendMessage("Ноль менять нечего.");
      return true;
    }

    OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
    UUID uuid = target.getUniqueId();
    String name = target.getName() == null ? args[1] : target.getName();

    CompletableFuture<Long> result =
        switch (action) {
          case "give" -> plugin.coins().add(uuid, amount);
          case "take" -> plugin.coins().add(uuid, -amount);
          default -> plugin.coins().set(uuid, amount);
        };

    result
        .thenAccept(
            balance ->
                reply(
                    sender,
                    "Готово. У " + name + " теперь " + balance + " монет."))
        .exceptionally(
            error -> {
              reply(sender, "Не удалось изменить баланс: " + error.getMessage());
              return null;
            });

    return true;
  }

  private void reply(CommandSender sender, String message) {
    Bukkit.getScheduler().runTask(plugin, () -> sender.sendMessage(message));
  }

  @Override
  public List<String> onTabComplete(
      CommandSender sender, Command command, String alias, String[] args) {
    if (!sender.hasPermission("minefast.coins.admin")) {
      return List.of();
    }
    if (args.length == 1) {
      List<String> matches = new ArrayList<>();
      for (String action : ACTIONS) {
        if (action.startsWith(args[0].toLowerCase(Locale.ROOT))) {
          matches.add(action);
        }
      }
      return matches;
    }
    if (args.length == 2) {
      List<String> names = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
        if (online.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
          names.add(online.getName());
        }
      }
      return names;
    }
    return List.of();
  }
}
