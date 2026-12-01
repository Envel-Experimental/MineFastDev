package minefast.example.database;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * Команда {@code /balance [игрок]}.
 *
 * <p>Без аргументов показывает свой баланс, с ником — чужой (если есть право).
 * Ответ приходит из базы асинхронно, поэтому отправляем его в главный поток.
 */
public final class BalanceCommand implements CommandExecutor, TabCompleter {

  private final ExampleDatabasePlugin plugin;

  public BalanceCommand(ExampleDatabasePlugin plugin) {
    this.plugin = plugin;
  }

  @Override
  public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
    if (args.length > 1) {
      sender.sendMessage("Использование: /balance [игрок]");
      return true;
    }

    if (args.length == 1) {
      if (!sender.hasPermission("minefast.balance.others")) {
        sender.sendMessage("У тебя нет права смотреть чужой баланс.");
        return true;
      }
      OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
      showBalance(sender, target.getUniqueId(), target.getName());
      return true;
    }

    if (!(sender instanceof Player player)) {
      sender.sendMessage("Из консоли укажи игрока: /balance <игрок>");
      return true;
    }

    showBalance(sender, player.getUniqueId(), "твой");
    return true;
  }

  private void showBalance(CommandSender sender, java.util.UUID uuid, String who) {
    plugin
        .coins()
        .ensureAccount(uuid)
        .thenAccept(
            balance ->
                reply(sender, "Баланс " + who + ": " + balance + " монет."))
        .exceptionally(
            error -> {
              reply(sender, "Не удалось прочитать баланс: " + error.getMessage());
              return null;
            });
  }

  /** Ответ игроку шлём в главном потоке сервера. */
  private void reply(CommandSender sender, String message) {
    Bukkit.getScheduler().runTask(plugin, () -> sender.sendMessage(message));
  }

  @Override
  public List<String> onTabComplete(
      CommandSender sender, Command command, String alias, String[] args) {
    if (args.length == 1 && sender.hasPermission("minefast.balance.others")) {
      return playerNames(args[0]);
    }
    return List.of();
  }

  private List<String> playerNames(String prefix) {
    List<String> names = new ArrayList<>();
    for (Player online : Bukkit.getOnlinePlayers()) {
      if (online.getName().toLowerCase().startsWith(prefix.toLowerCase())) {
        names.add(online.getName());
      }
    }
    return names;
  }
}
