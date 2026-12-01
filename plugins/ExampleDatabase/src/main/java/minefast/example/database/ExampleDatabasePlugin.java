package minefast.example.database;

import java.sql.SQLException;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import minefast.common.MineFastCommon;

/**
 * Пример 3: SQLite и управление монетами игрока.
 *
 * <p>Плагин сам ничего не знает про SQL — за это отвечает {@link CoinStore}.
 * Здесь только:
 * <ol>
 *   <li>включение: читаем конфиг, подключаем хранилище и команды;</li>
 *   <li>вход игрока: создаём счёт со стартовым балансом и показываем его.</li>
 * </ol>
 *
 * <p>Команды:
 * <ul>
 *   <li>{@code /balance [игрок]} — посмотреть баланс;</li>
 *   <li>{@code /coins give|take|set <игрок> <число>} — управлять монетами.</li>
 * </ul>
 */
public final class ExampleDatabasePlugin extends JavaPlugin implements Listener {

  private CoinStore coins;

  @Override
  public void onEnable() {
    saveDefaultConfig();

    long defaultBalance = getConfig().getLong("default_balance", 100L);
    coins = new CoinStore(MineFastCommon.database(), defaultBalance);

    try {
      coins.init();
    } catch (SQLException exception) {
      getLogger().severe("Не удалось создать таблицу монет: " + exception.getMessage());
      getServer().getPluginManager().disablePlugin(this);
      return;
    }

    getServer().getPluginManager().registerEvents(this, this);
    registerCommands();
    getLogger().info("ExampleDatabase включён. Стартовый баланс: " + defaultBalance);
  }

  private void registerCommands() {
    BalanceCommand balance = new BalanceCommand(this);
    var balanceCommand = getCommand("balance");
    if (balanceCommand != null) {
      balanceCommand.setExecutor(balance);
      balanceCommand.setTabCompleter(balance);
    }

    CoinsCommand coinsCommand = new CoinsCommand(this);
    var adminCommand = getCommand("coins");
    if (adminCommand != null) {
      adminCommand.setExecutor(coinsCommand);
      adminCommand.setTabCompleter(coinsCommand);
    }
  }

  @EventHandler
  public void onJoin(PlayerJoinEvent event) {
    var player = event.getPlayer();

    coins
        .ensureAccount(player.getUniqueId())
        .thenAccept(
            balance ->
                // С игроком общаемся только в главном потоке.
                Bukkit.getScheduler()
                    .runTask(
                        this,
                        () -> {
                          if (player.isOnline()) {
                            player.sendMessage("Твой баланс: " + balance + " монет.");
                          }
                        }))
        .exceptionally(
            error -> {
              getLogger().warning("Не смог прочитать баланс: " + error.getMessage());
              return null;
            });
  }

  /** Хранилище монет — им пользуются команды. */
  public CoinStore coins() {
    return coins;
  }
}
