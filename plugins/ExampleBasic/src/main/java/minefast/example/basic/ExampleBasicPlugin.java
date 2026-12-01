package minefast.example.basic;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Самый простой плагин: только включается и выключается.
 *
 * <p>С него удобно начинать новый проект — скопируй папку, переименуй
 * класс и plugin.yml, и пиши свой код.
 */
public final class ExampleBasicPlugin extends JavaPlugin {

  @Override
  public void onEnable() {
    getLogger().info("ExampleBasic включён! Я живой :)");
  }

  @Override
  public void onDisable() {
    getLogger().info("ExampleBasic выключен. Пока!");
  }
}
