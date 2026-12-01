package minefast.example.mobhealth;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * Команда {@code /mobhealth reload}.
 *
 * <p>Отдельный маленький класс: у команды своя задача, у плагина — своя.
 * Так код проще читать и менять.
 */
public final class MobHealthCommand implements CommandExecutor {

  private static final MiniMessage MINI = MiniMessage.miniMessage();

  private final ExampleMobHealthPlugin plugin;

  public MobHealthCommand(ExampleMobHealthPlugin plugin) {
    this.plugin = plugin;
  }

  @Override
  public boolean onCommand(
      CommandSender sender, Command command, String label, String[] args) {
    if (args.length == 0 || !args[0].equalsIgnoreCase("reload")) {
      sender.sendMessage(MINI.deserialize("<yellow>Использование: <white>/mobhealth reload"));
      return true;
    }

    plugin.reloadMobHealthConfig();
    sender.sendMessage(MINI.deserialize("<green>Конфиг здоровья мобов перечитан."));
    return true;
  }
}
