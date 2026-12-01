package minefast.example.mobhealth;

import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Пример 4: конфигурация в деле.
 *
 * <p>В {@code config.yml} написано, сколько здоровья давать каждому мобу.
 * Плагин читает настройки при включении и меняет здоровье только что появившимся мобам.
 * Команда {@code /mobhealth reload} перечитывает файл без перезапуска сервера.
 */
public final class ExampleMobHealthPlugin extends JavaPlugin implements Listener {

  private final NamespacedKey appliedKey = new NamespacedKey(this, "health_applied");

  @Override
  public void onEnable() {
    saveDefaultConfig();
    getServer().getPluginManager().registerEvents(this, this);
    getCommand("mobhealth").setExecutor(new MobHealthCommand(this));
    getLogger().info("ExampleMobHealth включён.");
  }

  @EventHandler
  public void onSpawn(CreatureSpawnEvent event) {
    // Ставим здоровье только для естественных спавнов, чтобы не ломать яйца призыва и спавнеры.
    if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) {
      return;
    }

    LivingEntity entity = event.getEntity();

    // Если этого моба уже трогали — второй раз не трогаем.
    if (entity.getPersistentDataContainer().has(appliedKey, PersistentDataType.BYTE)) {
      return;
    }

    String path = "mobs." + entity.getType().name().toLowerCase(Locale.ROOT);
    if (!getConfig().isSet(path + ".health")) {
      return;
    }

    double health = getConfig().getDouble(path + ".health", 20.0);
    AttributeInstance maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
    if (maxHealth == null || health <= 0) {
      return;
    }

    maxHealth.setBaseValue(health);
    entity.setHealth(health);

    // Помечаем моба, чтобы наш код не обработал его повторно.
    entity.getPersistentDataContainer().set(appliedKey, PersistentDataType.BYTE, (byte) 1);
  }

  /** Перечитывает {@code config.yml} без перезапуска сервера. */
  public void reloadMobHealthConfig() {
    reloadConfig();
  }
}
