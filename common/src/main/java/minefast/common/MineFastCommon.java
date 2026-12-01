package minefast.common;

import java.nio.file.Path;
import java.sql.SQLException;
import org.bukkit.plugin.java.JavaPlugin;
import minefast.common.database.Database;

/**
 * Общий плагин-библиотека.
 *
 * <p>Он не делает игровых функций. Его задача — один раз открыть SQLite-базу и отдать
 * её другим плагинам через {@link #database()}.
 */
public final class MineFastCommon extends JavaPlugin {
  private static MineFastCommon instance;

  private Database database;

  /** Удобная точка входа для других плагинов. */
  public static MineFastCommon get() {
    if (instance == null) {
      throw new IllegalStateException("MineFastCommon ещё не загружен. Добавь depend: [MineFastCommon] в plugin.yml.");
    }
    return instance;
  }

  /**
   * Возвращает общую базу данных.
   *
   * @throws IllegalStateException если плагин ещё не включён
   */
  public static Database database() {
    return get().getDatabase();
  }

  @Override
  public void onEnable() {
    instance = this;

    Path databaseFile = getDataFolder().toPath().resolve("minefast.db");
    try {
      database = Database.open(databaseFile);
    } catch (SQLException exception) {
      getLogger().severe("Не удалось открыть базу данных: " + exception.getMessage());
      getServer().getPluginManager().disablePlugin(this);
      return;
    }

    getLogger().info("MineFastCommon включён. Файл базы: " + databaseFile.toAbsolutePath());
  }

  @Override
  public void onDisable() {
    if (database != null) {
      database.close();
      database = null;
    }
    instance = null;
    getLogger().info("MineFastCommon выключен.");
  }

  public Database getDatabase() {
    if (database == null) {
      throw new IllegalStateException("База данных ещё не готова. Проверь, что MineFastCommon включён без ошибок.");
    }
    return database;
  }
}
