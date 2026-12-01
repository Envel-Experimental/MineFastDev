package minefast.example.welcome;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Пример 2: приветствие в чат через 5 секунд после входа.
 *
 * <p>Что здесь важно:
 * <ul>
 *   <li>MiniMessage умеет hex-цвета: {@code <#FF55FF>} и градиенты.</li>
 *   <li>Имя игрока подставляем через {@link Placeholder}, а не склейкой строк —
 *       так ник нельзя «сломать» тегами MiniMessage.</li>
 *   <li>Мы не спим в главном потоке — используем {@code runTaskLater}.</li>
 *   <li>Перед отправкой проверяем, что игрок ещё онлайн.</li>
 * </ul>
 */
public final class ExampleWelcomePlugin extends JavaPlugin implements Listener {

  private static final long DELAY_TICKS = 5 * 20L; // 5 секунд: в секунде 20 тиков

  private static final String WELCOME =
      "<gradient:#55FFFF:#FF55FF><b>Привет, <player>!</b></gradient> "
          + "<#AAAAAA>Добро пожаловать на сервер!";

  private final MiniMessage miniMessage = MiniMessage.miniMessage();

  @Override
  public void onEnable() {
    Bukkit.getPluginManager().registerEvents(this, this);
    getLogger().info("ExampleWelcome включён.");
  }

  @EventHandler
  public void onJoin(PlayerJoinEvent event) {
    Player player = event.getPlayer();

    // Задача выполнится в главном потоке сервера через DELAY_TICKS тиков.
    Bukkit.getScheduler()
        .runTaskLater(
            this,
            () -> {
              // Игрок мог выйти за эти 5 секунд — обязательно проверяем.
              if (!player.isOnline()) {
                return;
              }

              Component message =
                  miniMessage.deserialize(WELCOME, Placeholder.unparsed("player", player.getName()));
              player.sendMessage(message);
            },
            DELAY_TICKS);
  }
}
