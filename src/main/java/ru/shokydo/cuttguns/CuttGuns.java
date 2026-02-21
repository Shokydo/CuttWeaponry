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
import java.io.InputStream;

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
    private HitboxConfig hitboxConfig;
    private DamageConfig damageConfig;
    private String emptyPlaceholder;
    private boolean debugMode;

    @Override
    public void onEnable() {
        // Создаем необходимые папки
        createRequiredFolders();

        // Копируем примеры конфигураций, если их нет
        copyExampleConfigs();
        
        // Копируем config.yml если его нет
        copyDefaultConfig();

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
        new File(dataFolder, "animations/reload").mkdirs();
        new File(dataFolder, "animations/shoot").mkdirs();
        new File(dataFolder, "animations/walk").mkdirs();
        new File(dataFolder, "animations/jump").mkdirs();
        new File(dataFolder, "animations/zoom").mkdirs();
        new File(dataFolder, "lang").mkdirs();
    }

    private void copyExampleConfigs() {
        File dataFolder = getDataFolder();

        // Проверяем и копируем примеры оружия
        File gunsFolder = new File(dataFolder, "guns");
        if (gunsFolder.exists() && gunsFolder.list().length == 0) {
            copyResource("guns/ak47.yml", new File(gunsFolder, "ak47.yml"));
            copyResource("guns/m16.yml", new File(gunsFolder, "m16.yml"));
            copyResource("guns/shotgun.yml", new File(gunsFolder, "shotgun.yml"));
            copyResource("guns/sniper.yml", new File(gunsFolder, "sniper.yml"));
            copyResource("guns/charge_rifle_solo.yml", new File(gunsFolder, "charge_rifle_solo.yml"));
            copyResource("guns/charge_rifle_auto.yml", new File(gunsFolder, "charge_rifle_auto.yml"));
            copyResource("guns/charge_shotgun.yml", new File(gunsFolder, "charge_shotgun.yml"));
        }

        // Проверяем и копируем примеры патронов
        File ammoFolder = new File(dataFolder, "ammo");
        if (ammoFolder.exists() && ammoFolder.list().length == 0) {
            copyResource("ammo/ammo_762.yml", new File(ammoFolder, "ammo_762.yml"));
            copyResource("ammo/ammo_556.yml", new File(ammoFolder, "ammo_556.yml"));
            copyResource("ammo/ammo_shotgun.yml", new File(ammoFolder, "ammo_shotgun.yml"));
            copyResource("ammo/ammo_sniper.yml", new File(ammoFolder, "ammo_sniper.yml"));
            copyResource("ammo/ammo_charge.yml", new File(ammoFolder, "ammo_charge.yml"));
        }

        // Проверяем и копируем примеры анимаций
        File reloadFolder = new File(dataFolder, "animations/reload");
        if (reloadFolder.exists() && reloadFolder.list().length == 0) {
            copyResource("animations/reload/ak47_reload.yml", new File(reloadFolder, "ak47_reload.yml"));
            copyResource("animations/reload/m16_reload.yml", new File(reloadFolder, "m16_reload.yml"));
            copyResource("animations/reload/shotgun_reload.yml", new File(reloadFolder, "shotgun_reload.yml"));
            copyResource("animations/reload/sniper_reload.yml", new File(reloadFolder, "sniper_reload.yml"));
            copyResource("animations/reload/charge_reload.yml", new File(reloadFolder, "charge_reload.yml"));
        }

        File shootFolder = new File(dataFolder, "animations/shoot");
        if (shootFolder.exists() && shootFolder.list().length == 0) {
            copyResource("animations/shoot/ak47_shoot.yml", new File(shootFolder, "ak47_shoot.yml"));
            copyResource("animations/shoot/m16_shoot.yml", new File(shootFolder, "m16_shoot.yml"));
            copyResource("animations/shoot/shotgun_shoot.yml", new File(shootFolder, "shotgun_shoot.yml"));
            copyResource("animations/shoot/sniper_shoot.yml", new File(shootFolder, "sniper_shoot.yml"));
            copyResource("animations/shoot/charge_shoot.yml", new File(shootFolder, "charge_shoot.yml"));
        }

        File walkFolder = new File(dataFolder, "animations/walk");
        if (walkFolder.exists() && walkFolder.list().length == 0) {
            copyResource("animations/walk/ak47_walk.yml", new File(walkFolder, "ak47_walk.yml"));
            copyResource("animations/walk/m16_walk.yml", new File(walkFolder, "m16_walk.yml"));
            copyResource("animations/walk/shotgun_walk.yml", new File(walkFolder, "shotgun_walk.yml"));
            copyResource("animations/walk/sniper_walk.yml", new File(walkFolder, "sniper_walk.yml"));
            copyResource("animations/walk/charge_walk.yml", new File(walkFolder, "charge_walk.yml"));
        }

        File jumpFolder = new File(dataFolder, "animations/jump");
        if (jumpFolder.exists() && jumpFolder.list().length == 0) {
            copyResource("animations/jump/ak47_jump.yml", new File(jumpFolder, "ak47_jump.yml"));
            copyResource("animations/jump/m16_jump.yml", new File(jumpFolder, "m16_jump.yml"));
            copyResource("animations/jump/shotgun_jump.yml", new File(jumpFolder, "shotgun_jump.yml"));
            copyResource("animations/jump/sniper_jump.yml", new File(jumpFolder, "sniper_jump.yml"));
            copyResource("animations/jump/charge_jump.yml", new File(jumpFolder, "charge_jump.yml"));
        }

        File zoomFolder = new File(dataFolder, "animations/zoom");
        if (zoomFolder.exists() && zoomFolder.list().length == 0) {
            copyResource("animations/zoom/ak47_zoom.yml", new File(zoomFolder, "ak47_zoom.yml"));
            copyResource("animations/zoom/m16_zoom.yml", new File(zoomFolder, "m16_zoom.yml"));
            copyResource("animations/zoom/shotgun_zoom.yml", new File(zoomFolder, "shotgun_zoom.yml"));
            copyResource("animations/zoom/sniper_zoom.yml", new File(zoomFolder, "sniper_zoom.yml"));
            copyResource("animations/zoom/charge_zoom.yml", new File(zoomFolder, "charge_zoom.yml"));
        }
    }

    private void copyDefaultConfig() {
        File configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            try {
                // Копируем config.yml из ресурсов
                InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml");
                if (in != null) {
                    Files.copy(in, configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    getLogger().info("Copied default config.yml with all comments");
                }
            } catch (IOException e) {
                getLogger().log(Level.WARNING, "Failed to copy config.yml", e);
            }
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
        
        // Загрузка конфигурации хитбоксов
        this.hitboxConfig = new HitboxConfig(getConfig().getConfigurationSection("hitbox"));
        
        // Загрузка конфигурации урона
        this.damageConfig = new DamageConfig(getConfig().getConfigurationSection("damage"));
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

    public HitboxConfig getHitboxConfig() {
        return hitboxConfig;
    }

    public DamageConfig getDamageConfig() {
        return damageConfig;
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