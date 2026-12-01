package minefast.example.database;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import minefast.common.database.Database;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Тесты хранилища монет.
 *
 * <p>Тесты гоняют настоящий SQLite во временной папке. Сервер для этого не нужен:
 * CoinStore зависит только от общего API базы.
 *
 * <p>Все методы CoinStore асинхронные, поэтому в тестах мы дожидаемся
 * результата через {@code join()} — здесь это безопасно, ведь это не игровой поток.
 */
class CoinStoreTest {

  private static final long START = 100L;

  private Database database;
  private CoinStore coins;
  private UUID player;

  @BeforeEach
  void setUp() throws Exception {
    Path dir = Files.createTempDirectory("minefast-test");
    database = Database.open(dir.resolve("test.db"));
    coins = new CoinStore(database, START);
    coins.init();
    player = UUID.randomUUID();
  }

  @AfterEach
  void tearDown() {
    database.close();
  }

  @Test
  void newPlayerGetsStartBalance() {
    assertEquals(START, coins.ensureAccount(player).join());
  }

  @Test
  void unknownPlayerHasZeroBalance() {
    assertEquals(0L, coins.balance(player).join());
  }

  @Test
  void addCreatesRowAndIncreasesBalance() {
    assertEquals(25L, coins.add(player, 25).join());
    assertEquals(25L, coins.balance(player).join());
  }

  @Test
  void addTwiceAccumulates() {
    coins.add(player, 10).join();
    assertEquals(25L, coins.add(player, 15).join());
  }

  @Test
  void addNegativeSpendsButNeverGoesBelowZero() {
    coins.set(player, 20).join();
    assertEquals(0L, coins.add(player, -50).join());
  }

  @Test
  void setOverwritesBalance() {
    coins.add(player, 100).join();
    assertEquals(7L, coins.set(player, 7).join());
    assertEquals(7L, coins.balance(player).join());
  }

  @Test
  void setToNegativeBecomesZero() {
    assertEquals(0L, coins.set(player, -5).join());
  }

  @Test
  void twoPlayersDoNotMix() {
    UUID other = UUID.randomUUID();
    coins.add(player, 5).join();
    coins.add(other, 9).join();

    assertEquals(5L, coins.balance(player).join());
    assertEquals(9L, coins.balance(other).join());
  }

  @Test
  void defaultBalanceIsNeverNegative() {
    CoinStore guarded = new CoinStore(database, -10);
    assertEquals(0L, guarded.defaultBalance());
  }
}
