package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import ru.shokydo.cuttguns.placeholder.CuttGunsExpansion;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class CuttGuns extends JavaPlugin {
    final Map<UUID, PlayerWeaponData> playerData = new HashMap<>();
    private PlayerDataManager playerDataManager;
    private WeaponManager weaponManager;
    private ProtectionHandler protectionHandler;
    private LangManager langManager;
    // single shared ShootHandler instance
    private ShootHandler shootHandler;
    private MovementListener movementListener;
    private CrossbowAnimationHandler crossbowAnimationHandler;
    private String emptyPlaceholder;
    private boolean debugMode;

    @Override
    public void onEnable() {
        // Создаем необходимые папки
        createRequiredFolders();

        // Копируем примеры конфигураций, если их нет
        copyExampleConfigs();

        // Загружаем конфиги
        reloadConfig();
        reloadConfigValues();

        // Инициализируем менеджеры
        langManager = new LangManager(this);
        weaponManager = new WeaponManager(this);
        weaponManager.loadWeapons();
        // создаём единственный экземпляр ShootHandler и используем его повсеместно
        shootHandler = new ShootHandler(this);
        movementListener = new MovementListener(this);
        crossbowAnimationHandler = new CrossbowAnimationHandler(this);
        playerDataManager = new PlayerDataManager(this);
        protectionHandler = new ProtectionHandler(this);

        // Регистрируем обработчики
        getServer().getPluginManager().registerEvents(new InteractionListener(this), this);
        getServer().getPluginManager().registerEvents(protectionHandler, this);
        getServer().getPluginManager().registerEvents(new WeaponUpdateHandler(this), this);
        new KeyBindManager(this);

        // Регистрируем команды
        getCommand("cgun").setExecutor(new CgunCommand(this));

        // Регистрируем плейсхолдеры
        registerPlaceholders();

        // Логируем загруженные элементы
        weaponManager.logLoadedItems();

        // Логируем информацию о языке
        getLogger().info("Language set to: " + langManager.getCurrentLang());

        if (debugMode) {
            getLogger().info("CuttGuns debug mode is ENABLED");
        }
    }

    private void registerPlaceholders() {
        // Регистрируем расширение для PlaceholderAPI, если он установлен
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            CuttGunsExpansion expansion = new CuttGunsExpansion(this, emptyPlaceholder);

            // Если расширение уже зарегистрировано, удаляем его
            try {
                Class.forName("me.clip.placeholderapi.PlaceholderAPI");
                me.clip.placeholderapi.PlaceholderAPI.unregisterExpansion(expansion);
            } catch (Exception e) {
                // Расширение не было зарегистрировано
            }

            // Регистрируем новое расширение
            boolean registered = expansion.register();
            if (registered) {
                getLogger().info("Registered CuttGuns placeholders with PlaceholderAPI");
            } else {
                getLogger().warning("Failed to register CuttGuns placeholders with PlaceholderAPI");
            }
        } else {
            getLogger().info("PlaceholderAPI not found. CuttGuns placeholders will not be available.");
        }
    }

    private void createRequiredFolders() {
        File dataFolder = getDataFolder();

        // Создаем основные папки
        new File(dataFolder, "guns").mkdirs();
        new File(dataFolder, "ammo").mkdirs();
        new File(dataFolder, "reload_anims").mkdirs();
        new File(dataFolder, "lang").mkdirs();
    }

    private void copyExampleConfigs() {
        File dataFolder = getDataFolder();

        // Проверяем и копируем примеры оружия
        File gunsFolder = new File(dataFolder, "guns");
        if (gunsFolder.exists() && gunsFolder.list().length == 0) {
            copyResource("./guns/ak47.yml", new File(gunsFolder, "ak47.yml"));
            copyResource("./guns/m16.yml", new File(gunsFolder, "m16.yml"));
            copyResource("./guns/shotgun.yml", new File(gunsFolder, "shotgun.yml"));
            copyResource("./guns/sniper.yml", new File(gunsFolder, "sniper.yml"));
            copyResource("./guns/charge_rifle.yml", new File(gunsFolder, "charge_rifle.yml"));
        }

        // Проверяем и копируем примеры патронов
        File ammoFolder = new File(dataFolder, "ammo");
        if (ammoFolder.exists() && ammoFolder.list().length == 0) {
            copyResource("./ammo/ammo_762.yml", new File(ammoFolder, "ammo_762.yml"));
            copyResource("./ammo/ammo_556.yml", new File(ammoFolder, "ammo_556.yml"));
            copyResource("./ammo/ammo_shotgun.yml", new File(ammoFolder, "ammo_shotgun.yml"));
            copyResource("./ammo/ammo_sniper.yml", new File(ammoFolder, "ammo_sniper.yml"));
            copyResource("./ammo/ammo_charge.yml", new File(ammoFolder, "ammo_charge.yml"));
        }

        // Проверяем и копируем примеры анимаций
        File reloadFolder = new File(dataFolder, "reload_anims");
        if (reloadFolder.exists() && reloadFolder.list().length == 0) {
            copyResource("./reload_anims/ak47_reload.yml", new File(reloadFolder, "ak47_reload.yml"));
            copyResource("./reload_anims/m16_reload.yml", new File(reloadFolder, "m16_reload.yml"));
            copyResource("./reload_anims/shotgun_reload.yml", new File(reloadFolder, "shotgun_reload.yml"));
            copyResource("./reload_anims/sniper_reload.yml", new File(reloadFolder, "sniper_reload.yml"));
            copyResource("./reload_anims/charge_reload.yml", new File(reloadFolder, "charge_reload.yml"));
        }
    }

    private void copyResource(String resourcePath, File target) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null) {
                getLogger().warning("Resource not found: " + resourcePath);
                return;
            }

            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            getLogger().info("Copied example config: " + target.getName());
        } catch (IOException e) {
            getLogger().log(Level.WARNING, "Failed to copy resource " + resourcePath, e);
        }
    }

    @Override
    public void onDisable() {
        // Очистка ресурсов
        if (playerDataManager != null) {
            playerDataManager.saveAll();
        }
        if (crossbowAnimationHandler != null) {
            crossbowAnimationHandler.cleanup();
        }
    }

    private void reloadConfigValues() {
        // Загрузка значений конфига
        this.emptyPlaceholder = getConfig().getString("empty-placeholder", "---");
        this.debugMode = getConfig().getBoolean("debug", false);
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public WeaponManager getWeaponManager() {
        return weaponManager;
    }

    public LangManager getLangManager() {
        return langManager;
    }

    public String getEmptyPlaceholder() {
        return emptyPlaceholder;
    }

    public boolean isDebugMode() {
        return debugMode;
    }

    public void debug(String message) {
        if (debugMode) {
            getLogger().info("[DEBUG] " + message);
        }
    }

    public void reloadAll() {
        reloadConfig();
        reloadConfigValues();
        langManager.reload();
        weaponManager.loadWeapons();
        weaponManager.logLoadedItems();

        // Перерегистрируем плейсхолдеры
        registerPlaceholders();
    }

    public ShootHandler getShootHandler() {
        return shootHandler;
    }

    public MovementListener getMovementListener() {
        return movementListener;
    }

    public CrossbowAnimationHandler getCrossbowAnimationHandler() {
        return crossbowAnimationHandler;
    }
}