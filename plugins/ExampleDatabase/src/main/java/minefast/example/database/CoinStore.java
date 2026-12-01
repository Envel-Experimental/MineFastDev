package minefast.example.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import minefast.common.database.Database;

/**
 * Всё, что связано с монетами, живёт здесь.
 *
 * <p>Почему отдельный класс, а не всё в плагине:
 * <ul>
 *   <li>у плагина своя задача — включиться и подключить команды;</li>
 *   <li>у хранилища своя — читать и писать монеты в базу;</li>
 *   <li>такой класс легко тестировать без запуска сервера (см. CoinStoreTest).</li>
 * </ul>
 *
 * <p>Главные правила:
 * <ul>
 *   <li>все методы возвращают {@link CompletableFuture} и работают в фоне;</li>
 *   <li>изменение баланса делается одним SQL-запросом, поэтому два игрока,
 *       которым одновременно начислили монеты, не потеряют данные;</li>
 *   <li>баланс никогда не уходит в минус.</li>
 * </ul>
 */
public final class CoinStore {

  private final Database database;
  private final long defaultBalance;

  public CoinStore(Database database, long defaultBalance) {
    this.database = database;
    this.defaultBalance = Math.max(0, defaultBalance);
  }

  /** Создаёт таблицу, если её ещё нет. Вызывается один раз при включении плагина. */
  public void init() throws SQLException {
    database.execute(
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  """
                  CREATE TABLE IF NOT EXISTS player_coins (
                    uuid TEXT PRIMARY KEY,
                    coins INTEGER NOT NULL DEFAULT 0
                  )
                  """)) {
            statement.executeUpdate();
          }
          return null;
        });
  }

  /**
   * Гарантирует, что у игрока есть счёт, и возвращает баланс.
   *
   * <p>Новому игроку записывается стартовый баланс из конфига.
   */
  public CompletableFuture<Long> ensureAccount(UUID uuid) {
    return database.supplyAsync(
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  "INSERT OR IGNORE INTO player_coins (uuid, coins) VALUES (?, ?)")) {
            statement.setString(1, uuid.toString());
            statement.setLong(2, defaultBalance);
            statement.executeUpdate();
          }
          return readBalance(connection, uuid);
        });
  }

  /** Просто читает баланс. Если счёта нет — вернёт 0. */
  public CompletableFuture<Long> balance(UUID uuid) {
    return database.supplyAsync(connection -> readBalance(connection, uuid));
  }

  /**
   * Прибавляет {@code delta} монет и возвращает новый баланс.
   *
   * <p>{@code delta} может быть отрицательным (списание). Баланс не уходит ниже нуля.
   * Это один SQL-запрос, поэтому он атомарный: даже если два таких запроса
   * придут одновременно, оба изменения сохранятся.
   */
  public CompletableFuture<Long> add(UUID uuid, long delta) {
    return database.supplyAsync(
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  """
                  INSERT INTO player_coins (uuid, coins) VALUES (?, MAX(0, ?))
                  ON CONFLICT(uuid) DO UPDATE SET coins = MAX(0, player_coins.coins + ?)
                  RETURNING coins
                  """)) {
            statement.setString(1, uuid.toString());
            statement.setLong(2, delta);
            statement.setLong(3, delta);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? result.getLong("coins") : 0L;
            }
          }
        });
  }

  /** Устанавливает точный баланс (не меньше нуля) и возвращает его. */
  public CompletableFuture<Long> set(UUID uuid, long value) {
    long safeValue = Math.max(0, value);
    return database.supplyAsync(
        connection -> {
          try (PreparedStatement statement =
              connection.prepareStatement(
                  """
                  INSERT INTO player_coins (uuid, coins) VALUES (?, ?)
                  ON CONFLICT(uuid) DO UPDATE SET coins = excluded.coins
                  RETURNING coins
                  """)) {
            statement.setString(1, uuid.toString());
            statement.setLong(2, safeValue);
            try (ResultSet result = statement.executeQuery()) {
              return result.next() ? result.getLong("coins") : safeValue;
            }
          }
        });
  }

  /** Сколько монет давать новому игроку. */
  public long defaultBalance() {
    return defaultBalance;
  }

  private long readBalance(Connection connection, UUID uuid) throws SQLException {
    try (PreparedStatement statement =
        connection.prepareStatement("SELECT coins FROM player_coins WHERE uuid = ?")) {
      statement.setString(1, uuid.toString());
      try (ResultSet result = statement.executeQuery()) {
        return result.next() ? result.getLong("coins") : 0L;
      }
    }
  }
}
