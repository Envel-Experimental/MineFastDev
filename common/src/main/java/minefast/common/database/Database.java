package minefast.common.database;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/**
 * Маленькая обёртка над SQLite.
 *
 * <p>Правила:
 * <ul>
 *   <li>Всё, что связано с диском, запускай через {@link #supplyAsync(SqlWork)}.</li>
 *   <li>Никогда не блокируй главный поток сервера запросом к базе.</li>
 *   <li>Всегда закрывай {@link java.sql.PreparedStatement} и {@link java.sql.ResultSet}
 *       (try-with-resources).</li>
 * </ul>
 */
public final class Database {
  @FunctionalInterface
  public interface SqlWork<T> {
    T run(Connection connection) throws SQLException;
  }

  @FunctionalInterface
  public interface AsyncWork {
    void run(Connection connection) throws SQLException;
  }

  private final SQLiteDataSource dataSource;
  private volatile boolean closed;

  private Database(SQLiteDataSource dataSource) {
    this.dataSource = dataSource;
  }

  /**
   * Открывает (или создаёт) файл базы.
   *
   * @param file например {@code plugin.getDataFolder().toPath().resolve("minefast.db")}
   */
  public static Database open(Path file) throws SQLException {
    try {
      Class.forName("org.sqlite.JDBC");
    } catch (ClassNotFoundException exception) {
      throw new SQLException("Не найден драйвер SQLite. Проверь зависимость sqlite-jdbc.", exception);
    }

    Path absolute = file.toAbsolutePath();
    try {
      Files.createDirectories(absolute.getParent());
    } catch (Exception exception) {
      throw new SQLException("Не удалось создать папку для базы: " + absolute.getParent(), exception);
    }

    SQLiteConfig config = new SQLiteConfig();
    config.setJournalMode(SQLiteConfig.JournalMode.WAL);
    config.setBusyTimeout(5000);
    config.enforceForeignKeys(true);

    SQLiteDataSource source = new SQLiteDataSource(config);
    source.setUrl("jdbc:sqlite:" + absolute);

    Database database = new Database(source);
    database.execute(connection -> {
      try (var statement = connection.createStatement()) {
        statement.execute("PRAGMA journal_mode = WAL");
        statement.execute("PRAGMA busy_timeout = 5000");
      }
      return null;
    });
    return database;
  }

  /** Выполнить работу в текущем потоке. Подходит для onEnable/onDisable. */
  public <T> T execute(SqlWork<T> work) throws SQLException {
    if (closed) {
      throw new SQLException("База данных уже закрыта.");
    }
    try (Connection connection = dataSource.getConnection()) {
      return work.run(connection);
    }
  }

  /** Выполнить запрос в фоне и вернуть результат. */
  public <T> CompletableFuture<T> supplyAsync(SqlWork<T> work) {
    return CompletableFuture.supplyAsync(() -> {
      try {
        return execute(work);
      } catch (SQLException exception) {
        throw new CompletionException(exception);
      }
    });
  }

  /** Выполнить изменение в фоне (INSERT, UPDATE, DELETE). */
  public CompletableFuture<Void> runAsync(AsyncWork work) {
    return supplyAsync(connection -> {
      work.run(connection);
      return null;
    });
  }

  /**
   * Транзакция: либо все изменения сохранятся, либо ни одно.
   *
   * <p>Вызывай внутри {@link #supplyAsync(SqlWork)}, чтобы не блокировать сервер.
   */
  public <T> T transaction(SqlWork<T> work) throws SQLException {
    return execute(connection -> {
      boolean oldAutoCommit = connection.getAutoCommit();
      connection.setAutoCommit(false);
      try {
        T result = work.run(connection);
        connection.commit();
        return result;
      } catch (SQLException | RuntimeException exception) {
        connection.rollback();
        throw exception;
      } finally {
        connection.setAutoCommit(oldAutoCommit);
      }
    });
  }

  /** Закрывает базу. Новые запросы после этого запрещены. */
  public void close() {
    closed = true;
  }
}
