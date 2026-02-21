package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;

public class WeaponManager {
    private final CuttGuns plugin;
    private final Map<String, Weapon> weapons = new HashMap<>();
    private final Map<String, AmmoType> ammoTypes = new HashMap<>();
    private final Map<String, ReloadAnimation> reloadAnimations = new HashMap<>();
    private final Map<String, ShootAnimation> shootAnimations = new HashMap<>();
    private final Map<String, WalkAnimation> walkAnimations = new HashMap<>();
    private final Map<String, JumpAnimation> jumpAnimations = new HashMap<>();
    private final Map<String, ZoomAnimation> zoomAnimations = new HashMap<>();

    public WeaponManager(CuttGuns plugin) {
        this.plugin = plugin;
    }

    public void loadWeapons() {
        weapons.clear();
        ammoTypes.clear();
        reloadAnimations.clear();
        shootAnimations.clear();
        walkAnimations.clear();
        jumpAnimations.clear();
        zoomAnimations.clear();

        loadReloadAnimations();
        loadShootAnimations();
        loadWalkAnimations();
        loadJumpAnimations();
        loadZoomAnimations();
        loadGuns();
        loadAmmo();

        // Логируем краткую сводку по загруженным элементам
        plugin.getLogger().info("Loaded " + weapons.size() + " weapons, " + ammoTypes.size() + " ammo types and " + 
            (reloadAnimations.size() + shootAnimations.size() + walkAnimations.size() + jumpAnimations.size() + zoomAnimations.size()) + " animations");
    }

    private void loadReloadAnimations() {
        File animsFolder = new File(plugin.getDataFolder(), "animations/reload");
        if (!animsFolder.exists()) {
            animsFolder.mkdirs();
            plugin.getLogger().info("Created animations/reload folder");
        }

        File[] files = animsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file == null) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec != null) {
                    reloadAnimations.put(key, new ReloadAnimation(key, sec));
                }
            }
        }
    }

    private void loadShootAnimations() {
        File animsFolder = new File(plugin.getDataFolder(), "animations/shoot");
        if (!animsFolder.exists()) {
            animsFolder.mkdirs();
            plugin.getLogger().info("Created animations/shoot folder");
        }

        File[] files = animsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file == null) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec != null) {
                    shootAnimations.put(key, new ShootAnimation(key, sec));
                }
            }
        }
    }

    private void loadWalkAnimations() {
        File animsFolder = new File(plugin.getDataFolder(), "animations/walk");
        if (!animsFolder.exists()) {
            animsFolder.mkdirs();
            plugin.getLogger().info("Created animations/walk folder");
        }

        File[] files = animsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file == null) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec != null) {
                    walkAnimations.put(key, new WalkAnimation(key, sec));
                }
            }
        }
    }

    private void loadJumpAnimations() {
        File animsFolder = new File(plugin.getDataFolder(), "animations/jump");
        if (!animsFolder.exists()) {
            animsFolder.mkdirs();
            plugin.getLogger().info("Created animations/jump folder");
        }

        File[] files = animsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file == null) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec != null) {
                    jumpAnimations.put(key, new JumpAnimation(key, sec));
                }
            }
        }
    }

    private void loadZoomAnimations() {
        File animsFolder = new File(plugin.getDataFolder(), "animations/zoom");
        if (!animsFolder.exists()) {
            animsFolder.mkdirs();
            plugin.getLogger().info("Created animations/zoom folder");
        }

        File[] files = animsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file == null) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec != null) {
                    zoomAnimations.put(key, new ZoomAnimation(key, sec));
                }
            }
        }
    }

    private void loadGuns() {
        File gunsFolder = new File(plugin.getDataFolder(), "guns");
        if (!gunsFolder.exists()) {
            gunsFolder.mkdirs();
            plugin.getLogger().info("Created guns folder");
        }

        File[] files = gunsFolder.listFiles();
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file == null || !file.getName().endsWith(".yml")) continue;
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec != null) {
                    weapons.put(key, new Weapon(key, sec));
                }
            }
        }
    }

    private void loadAmmo() {
        File ammoFolder = new File(plugin.getDataFolder(), "ammo");
        if (!ammoFolder.exists()) {
            ammoFolder.mkdirs();
            plugin.getLogger().info("Created ammo folder");
        }

        File[] files = ammoFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null || files.length == 0) {
            plugin.getLogger().info("No ammo files found");
            return;
        }

        for (File file : files) {
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

            // Если в файле несколько секций (например 762mm: ...), регистрируем каждую секцию как отдельный AmmoType
            for (String key : cfg.getKeys(false)) {
                ConfigurationSection sec = cfg.getConfigurationSection(key);
                if (sec == null) continue;

                AmmoType ammo = new AmmoType(sec);
                // Регистрируем по id секции (например "762mm"), а не по имени файла
                ammoTypes.put(key, ammo);

                plugin.getLogger().info("Loaded ammo type: " + key);
            }
        }
    }

    public void logLoadedItems() {
        plugin.getLogger().info(plugin.getLangManager().getMessage("loading.header")
                .replace("%version%", plugin.getDescription().getVersion()));
        plugin.getLogger().info("---------------------------------------------");

        plugin.getLogger().info(plugin.getLangManager().getMessage("loading.guns"));
        if (weapons.isEmpty()) {
            plugin.getLogger().info(plugin.getLangManager().getMessage("loading.no_guns"));
        } else {
            for (String id : weapons.keySet()) {
                Weapon w = weapons.get(id);
                // Доп.информация: CMD и zoom-CMD
                String zoom = (w.getZoomCustomModelData() != null) ? String.valueOf(w.getZoomCustomModelData()) : "null";
                plugin.getLogger().info("  - " + id + " (cmd: " + w.getCustomModelData() + ", zoom-cmd: " + zoom + ")");
            }
        }

        plugin.getLogger().info(plugin.getLangManager().getMessage("loading.ammo"));
        if (ammoTypes.isEmpty()) {
            plugin.getLogger().info(plugin.getLangManager().getMessage("loading.no_ammo"));
        } else {
            for (String id : ammoTypes.keySet()) {
                plugin.getLogger().info("  - " + id);
            }
        }

        plugin.getLogger().info(plugin.getLangManager().getMessage("loading.reload"));
        if (reloadAnimations.isEmpty()) {
            plugin.getLogger().info(plugin.getLangManager().getMessage("loading.no_reload"));
        } else {
            for (String id : reloadAnimations.keySet()) {
                plugin.getLogger().info("  - " + id);
            }
        }

        plugin.getLogger().info("  [ ----- SHOOT ANIMATIONS ----- ]");
        if (shootAnimations.isEmpty()) {
            plugin.getLogger().info("  No shoot animations loaded");
        } else {
            for (String id : shootAnimations.keySet()) {
                plugin.getLogger().info("  - " + id);
            }
        }

        plugin.getLogger().info("  [ ----- WALK ANIMATIONS ----- ]");
        if (walkAnimations.isEmpty()) {
            plugin.getLogger().info("  No walk animations loaded");
        } else {
            for (String id : walkAnimations.keySet()) {
                plugin.getLogger().info("  - " + id);
            }
        }

        plugin.getLogger().info("  [ ----- JUMP ANIMATIONS ----- ]");
        if (jumpAnimations.isEmpty()) {
            plugin.getLogger().info("  No jump animations loaded");
        } else {
            for (String id : jumpAnimations.keySet()) {
                plugin.getLogger().info("  - " + id);
            }
        }

        plugin.getLogger().info("  [ ----- ZOOM ANIMATIONS ----- ]");
        if (zoomAnimations.isEmpty()) {
            plugin.getLogger().info("  No zoom animations loaded");
        } else {
            for (String id : zoomAnimations.keySet()) {
                plugin.getLogger().info("  - " + id);
            }
        }
    }

    public Weapon getWeapon(String id) {
        return weapons.get(id);
    }

    public AmmoType getAmmoType(String id) {
        return ammoTypes.get(id);
    }

    public ReloadAnimation getReloadAnimation(String id) {
        return reloadAnimations.get(id);
    }

    public ShootAnimation getShootAnimation(String id) {
        return shootAnimations.get(id);
    }

    public WalkAnimation getWalkAnimation(String id) {
        return walkAnimations.get(id);
    }

    public JumpAnimation getJumpAnimation(String id) {
        return jumpAnimations.get(id);
    }

    public ZoomAnimation getZoomAnimation(String id) {
        return zoomAnimations.get(id);
    }

    public Map<String, Weapon> getWeapons() {
        return weapons;
    }

    public Map<String, AmmoType> getAmmoTypes() {
        return ammoTypes;
    }

    public Map<String, ReloadAnimation> getReloadAnimations() {
        return reloadAnimations;
    }

    public Map<String, ShootAnimation> getShootAnimations() {
        return shootAnimations;
    }

    public Map<String, WalkAnimation> getWalkAnimations() {
        return walkAnimations;
    }

    public Map<String, JumpAnimation> getJumpAnimations() {
        return jumpAnimations;
    }

    public Map<String, ZoomAnimation> getZoomAnimations() {
        return zoomAnimations;
    }
}