package ru.shokydo.cuttguns;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

public class ShootHandler {
    private final CuttGuns plugin;
    // Храним активные задачи анимаций для каждого игрока
    private final Map<UUID, BukkitRunnable> activeShootAnimations = new HashMap<>();
    private final Map<String, Double> throughBlocks = new HashMap<>();
    private final Map<UUID, Long> lastClickRelease = new HashMap<>();
    private final Map<UUID, Integer> chargeProgress = new HashMap<>();
    private final Map<UUID, BukkitTask> chargeTask = new HashMap<>();
    private final Map<UUID, Long> lastClickTime = new HashMap<>();
    private final Map<UUID, Long> lastShotTime = new HashMap<>();

    public ShootHandler(CuttGuns plugin) {
        this.plugin = plugin;
        reloadConfig();
    }

    /**
     * Получает текущее количество патронов для игрока
     */
    private int getCurrentAmmo(Player player) {
        return plugin.getPlayerDataManager().getCurrentAmmo(player);
    }

    /**
     * Устанавливает количество патронов для игрока
     */
    private void setCurrentAmmo(Player player, int ammo) {
        plugin.getPlayerDataManager().setCurrentAmmo(player, ammo);
    }

    /**
     * Проверяет, есть ли патроны у игрока
     */
    private boolean hasAmmo(Player player) {
        return plugin.getPlayerDataManager().hasAmmo(player);
    }

    public void reloadConfig() {
        throughBlocks.clear();
        List<String> entries = plugin.getConfig().getStringList("through-blocks");
        for (String entry : entries) {
            String[] parts = entry.split(":");
            if (parts.length == 2) {
                String material = parts[0].trim().toLowerCase();
                try {
                    double multiplier = Double.parseDouble(parts[1].trim());
                    throughBlocks.put(material, multiplier);
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    public void handleShoot(Player player, boolean isHeld) {
        plugin.debug("Handling shoot for " + player.getName() + " (held: " + isHeld + ")");

        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());

        plugin.debug("Current weapon ID: " + pwd.getCurrentWeaponId());
        plugin.debug("Weapon object: " + (weapon != null ? "exists" : "null"));

        if (weapon == null) {
            plugin.debug("No weapon found in hand");
            return;
        }

        if (pwd.isReloading() && !weapon.getZoomConfig().isZoomReload()) {
            plugin.debug("Cannot shoot while reloading (zoom reload: " + weapon.getZoomConfig().isZoomReload() + ")");
            return;
        }

        if (weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO && !isHeld) {
            plugin.debug("Cannot handle CHARGE_AUTO without holding the button");
            return;
        }

        if (!isHoldingValidWeapon(player, pwd)) {
            plugin.debug("Weapon in hand is not valid");
            resetPlayerState(pwd, player);
            return;
        }

        plugin.debug("Weapon type: " + weapon.getShootConfig().getType());

        if (weapon.getShootConfig().getType() == ShootType.MULTI) {
            if (isHeld) {
                plugin.debug("MULTI shoot type, but button is held (should not happen)");
                return;
            }
            plugin.debug("Handling MULTI shoot");
            playShootAnimation(player, weapon);
            handleMultiShoot(player, weapon, pwd);
        } else if (weapon.getShootConfig().getType() == ShootType.SOLO ||
                weapon.getShootConfig().getType() == ShootType.CHARGE_SOLO) {
            if (isHeld) {
                plugin.debug("SOLO/CHARGE_SOLO shoot type, but button is held (should not happen)");
                return;
            }
            plugin.debug("Handling SOLO/CHARGE_SOLO shoot");
            playShootAnimation(player, weapon);
            handleSingleShoot(player, weapon, pwd);
        } else if (weapon.getShootConfig().getType() == ShootType.AUTO) {
            if (isHeld) {
                plugin.debug("AUTO shoot type, but button is held (should not happen for single shot)");
                return;
            }

            if (!hasAmmo(player)) {
                plugin.debug("No ammo left, cannot fire AUTO shot");
                return;
            }

            long currentTick = plugin.getServer().getCurrentTick();
            if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
                plugin.debug("Too soon to shoot again (cooldown)");
                return;
            }

            plugin.debug("Handling AUTO shoot");
            handleSingleShoot(player, weapon, pwd);
        } else if (weapon.getShootConfig().getType() == ShootType.CHARGE_AUTO) {
            plugin.debug("Handling CHARGE_AUTO shoot");
            handleChargeWeapon(player, weapon, pwd, isHeld);
        }
    }

    private void handleChargeWeapon(Player player, Weapon weapon, PlayerWeaponData pwd, boolean isHeld) {
        Weapon.ShootConfig shootConfig = weapon.getShootConfig();
        int chargeSize = shootConfig.getChargeSize();
        int chargePerTick = shootConfig.getChargePerTick();
        int chargeDelayToDecay = shootConfig.getChargeDelayToDecay();
        int chargeDecayPerTick = shootConfig.getChargeDecayPerTick();
        boolean autoShoot = shootConfig.isAutoShoot();
        ShootType type = shootConfig.getType();

        plugin.debug("=== CHARGE WEAPON ===");
        plugin.debug("Player: " + player.getName() + ", isHeld: " + isHeld);
        plugin.debug("Current charge: " + pwd.getChargeLevel() + "/" + chargeSize);
        plugin.debug("autoShoot: " + autoShoot + ", type: " + type);

        // Сбрасываем предыдущую задачу спада заряда
        if (pwd.getChargeTask() != null) {
            pwd.getChargeTask().cancel();
            pwd.setChargeTask(null);
        }

        // Если заряд полный
        if (pwd.getChargeLevel() >= chargeSize) {
            plugin.debug("Charge full");
            
            // Для CHARGE_AUTO или CHARGE_SOLO/CHARGE_MULTI с auto-shoot=true - стреляем как AUTO
            if (type == ShootType.CHARGE_AUTO || 
                (type == ShootType.CHARGE_SOLO && autoShoot) ||
                (type == ShootType.CHARGE_MULTI && autoShoot)) {
                plugin.debug("Firing AUTO shot (charge full)");

                if (!hasAmmo(player)) {
                    plugin.debug("No ammo left");
                    pwd.setChargeLevel(0);
                    startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
                    return;
                }

                long currentTick = plugin.getServer().getCurrentTick();
                if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
                    plugin.debug("Too soon (shoot-delay)");
                    return;
                }

                // Для CHARGE_MULTI - мульти выстрел
                if (type == ShootType.CHARGE_MULTI) {
                    handleMultiShoot(player, weapon, pwd);
                } else {
                    handleSingleShoot(player, weapon, pwd);
                }
                
                plugin.debug("Charge remains full for next shot");
                startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
                return;
            }
            
            // Для CHARGE_SOLO с auto-shoot=false - стреляем один раз и сбрасываем заряд
            if (type == ShootType.CHARGE_SOLO && !autoShoot) {
                plugin.debug("CHARGE_SOLO: Full charge, firing single shot");
                
                if (!hasAmmo(player)) {
                    plugin.debug("No ammo left");
                    pwd.setChargeLevel(0);
                    startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
                    return;
                }

                long currentTick = plugin.getServer().getCurrentTick();
                if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
                    plugin.debug("Too soon (shoot-delay)");
                    return;
                }

                handleSingleShoot(player, weapon, pwd);
                pwd.setChargeLevel(0);
                plugin.debug("Charge reset to 0 after shot");
                return;
            }
            
            // Для CHARGE_MULTI с auto-shoot=false - стреляем мульти выстрелом и сбрасываем заряд
            if (type == ShootType.CHARGE_MULTI && !autoShoot) {
                plugin.debug("CHARGE_MULTI: Full charge, firing multi shot");
                
                if (!hasAmmo(player)) {
                    plugin.debug("No ammo left");
                    pwd.setChargeLevel(0);
                    startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
                    return;
                }

                long currentTick = plugin.getServer().getCurrentTick();
                if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
                    plugin.debug("Too soon (shoot-delay)");
                    return;
                }

                handleMultiShoot(player, weapon, pwd);
                pwd.setChargeLevel(0);
                plugin.debug("Charge reset to 0 after multi shot");
                return;
            }
        }

        // Иначе добавляем заряд (как выстрел в AUTO - каждый клик)
        plugin.debug("Adding charge");
        int newCharge = Math.min(chargeSize, pwd.getChargeLevel() + chargePerTick);
        pwd.setChargeLevel(newCharge);
        spawnChargeEffects(player, weapon, newCharge);

        // Запускаем задачу спада заряда если игрок перестанет кликать
        startChargeDecayDelayed(player, weapon, pwd, chargeDelayToDecay, chargeDecayPerTick);
    }

    /**
     * Запускает задачу спада заряда с задержкой
     * Если игрок продолжает кликать/стрелять - заряд не спадает
     * Если перестал - заряд сбрасывается в 0 через chargeDelayToDecay тиков
     */
    private void startChargeDecayDelayed(Player player, Weapon weapon, PlayerWeaponData pwd, int chargeDelayToDecay, int chargeDecayPerTick) {
        // Отменяем предыдущую задачу
        if (pwd.getChargeTask() != null) {
            pwd.getChargeTask().cancel();
        }

        long startTick = plugin.getServer().getCurrentTick();
        long lastShotTickAtStart = pwd.getLastShotTick();
        int chargeAtStart = pwd.getChargeLevel();

        BukkitTask decayTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || !isHoldingValidWeapon(player, pwd)) {
                    pwd.setChargeLevel(0);
                    this.cancel();
                    return;
                }

                long currentTick = plugin.getServer().getCurrentTick();
                long ticksPassed = currentTick - startTick;

                // Проверяем, был ли новый выстрел или добавление заряда
                if (pwd.getLastShotTick() != lastShotTickAtStart || pwd.getChargeLevel() != chargeAtStart) {
                    // Был выстрел или заряд изменился - отменяем спад
                    plugin.debug("Shot/charge detected, canceling decay");
                    this.cancel();
                    return;
                }

                // Проверяем, прошло ли достаточно времени для спада
                if (ticksPassed >= chargeDelayToDecay) {
                    // Время вышло - сбрасываем заряд в 0
                    plugin.debug("Decay timeout - resetting charge to 0");
                    pwd.setChargeLevel(0);
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);

        pwd.setChargeTask(decayTask);
    }

    private void fireChargedShot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        plugin.debug("Firing charged shot");

        Weapon.ShootConfig shootConfig = weapon.getShootConfig();
        AmmoType ammo = getSelectedAmmo(pwd, weapon);

        if (ammo == null) {
            plugin.debug("No ammo selected");
            return;
        }

        if (shootConfig.getType() == ShootType.CHARGE_MULTI) {
            plugin.debug("Firing CHARGE_MULTI shot");
            fireMultiChargeShot(player, weapon, pwd, ammo);
        } else {
            plugin.debug("Firing single charged shot");
            fireSingleShoot(player, weapon, pwd, ammo);
        }
    }

    private void fireAutoChargeShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        if (!hasAmmo(player)) {
            plugin.debug("No ammo left, cannot fire auto charge shot");
            return;
        }

        plugin.debug("Firing auto charge shot (ammo: " + getCurrentAmmo(player) + ")");

        pwd.setLastShotTick(plugin.getServer().getCurrentTick());
        setCurrentAmmo(player, getCurrentAmmo(player) - 1);
        playShootSound(player, weapon);

        Vector direction = player.getEyeLocation().getDirection();
        Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
        Location impact = start.clone().add(direction.clone().multiply(weapon.getRangeConfig().getMaxRange()));

        spawnTraceParticles(player, ammo, direction, weapon.getRangeConfig().getMaxRange(), start, impact);

        fireSingleShot(player, weapon, pwd, ammo);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || !isHoldingValidWeapon(player, pwd) || !hasAmmo(player) || pwd.isReloading()) {
                    plugin.debug("Stopping auto fire (player offline, weapon invalid, no ammo, or reloading)");
                    this.cancel();
                    return;
                }

                plugin.debug("Auto fire tick (ammo: " + getCurrentAmmo(player) + ")");
                pwd.setLastShotTick(plugin.getServer().getCurrentTick());
                setCurrentAmmo(player, getCurrentAmmo(player) - 1);
                playShootSound(player, weapon);

                Vector direction = player.getEyeLocation().getDirection();
                Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
                Location impact = start.clone().add(direction.clone().multiply(weapon.getRangeConfig().getMaxRange()));

                spawnTraceParticles(player, ammo, direction, weapon.getRangeConfig().getMaxRange(), start, impact);

                fireSingleShot(player, weapon, pwd, ammo);
            }
        }.runTaskTimer(plugin, weapon.getShootConfig().getShootDelay(), weapon.getShootConfig().getChargeShootDelay());
    }

    private void fireMultiChargeShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        if (pwd.isReloading()) {
            plugin.debug("Cannot fire multi charge shot while reloading");
            return;
        }

        int shotsToFire = Math.min(weapon.getShootConfig().getMultiShots(), getCurrentAmmo(player));
        if (shotsToFire <= 0) {
            plugin.debug("No ammo to fire multi charge shot");
            return;
        }

        plugin.debug("Firing multi charge shot (" + shotsToFire + " shots)");

        pwd.setLastShotTick(plugin.getServer().getCurrentTick());
        setCurrentAmmo(player, getCurrentAmmo(player) - shotsToFire);
        playShootSound(player, weapon);

        for (int i = 0; i < shotsToFire; i++) {
            final int shotIndex = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline() || !isHoldingValidWeapon(player, pwd) || pwd.isReloading()) {
                        plugin.debug("Cannot fire shot " + (shotIndex + 1) + " (player offline, weapon invalid, or reloading)");
                        return;
                    }

                    plugin.debug("Firing shot " + (shotIndex + 1) + "/" + shotsToFire);

                    Vector direction = player.getEyeLocation().getDirection();
                    Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
                    Location impact = start.clone().add(direction.clone().multiply(weapon.getRangeConfig().getMaxRange()));

                    spawnTraceParticles(player, ammo, direction, weapon.getRangeConfig().getMaxRange(), start, impact);

                    fireSingleShot(player, weapon, pwd, ammo);

                    if (shotIndex == shotsToFire - 1) {
                        applyRecoil(player, ammo.getRecoil());
                    }
                }
            }.runTaskLater(plugin, i * weapon.getShootConfig().getMultiDelay());
        }
    }

    private void fireSingleShoot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        if (pwd.isReloading()) {
            plugin.debug("Cannot fire single shot while reloading");
            return;
        }

        if (!hasAmmo(player)) {
            plugin.debug("No ammo left, cannot fire single shot");
            return;
        }

        plugin.debug("Firing single shot (ammo: " + getCurrentAmmo(player) + ")");

        pwd.setLastShotTick(plugin.getServer().getCurrentTick());
        setCurrentAmmo(player, getCurrentAmmo(player) - 1);
        playShootSound(player, weapon);
        fireSingleShot(player, weapon, pwd, ammo);
    }

    private void fireFractionShot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        if (pwd.isReloading()) {
            plugin.debug("Cannot fire fraction shot while reloading");
            return;
        }

        AmmoType ammo = getSelectedAmmo(pwd, weapon);
        if (ammo == null) {
            plugin.debug("No ammo selected for fraction shot");
            return;
        }
        if (!hasAmmo(player)) {
            plugin.debug("No ammo left for fraction shot");
            return;
        }
        setCurrentAmmo(player, getCurrentAmmo(player) - 1);
        fireSingleShot(player, weapon, pwd, ammo);
    }

    public void handleClick(Player player) {
        UUID uid = player.getUniqueId();
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(uid);

        plugin.debug("=== HANDLE CLICK ===");
        plugin.debug("Player: " + player.getName());
        plugin.debug("Is reloading: " + pwd.isReloading());
        plugin.debug("Current weapon ID: " + pwd.getCurrentWeaponId());

        if (!isHoldingValidWeapon(player, pwd)) {
            plugin.debug("Invalid weapon, resetting state");
            resetPlayerState(pwd, player);
            return;
        }

        // Запрет стрельбы во время перезарядки
        if (pwd.isReloading()) {
            plugin.debug("Cannot shoot while reloading");
            return;
        }

        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
        if (weapon == null) {
            plugin.debug("Weapon is null");
            return;
        }
        
        plugin.debug("Weapon: " + weapon.getId());
        plugin.debug("Weapon type: " + weapon.getShootConfig().getType());

        ShootType type = weapon.getShootConfig().getType();

        // Для SOLO и MULTI - проверяем что кнопка не зажата (требует новых нажатий)
        if (type == ShootType.SOLO || type == ShootType.MULTI || type == ShootType.CHARGE_SOLO) {
            long now = System.currentTimeMillis();
            Long lastClick = lastClickTime.get(uid);
            
            // Если прошло меньше 200ms с последнего клика И кнопка всё ещё зажата - игнорируем
            if (lastClick != null && now - lastClick < 200) {
                if (player.isHandRaised() || player.isBlocking()) {
                    plugin.debug("Button held for " + player.getName() + ", ignoring click (SOLO/MULTI requires tapping)");
                    return;
                }
            }
            lastClickTime.put(uid, now);
        }

        long currentTick = plugin.getServer().getCurrentTick();
        if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
            plugin.debug("Too soon to shoot again (shoot-delay)");
            return;
        }

        if (type == ShootType.MULTI) {
            playShootAnimation(player, weapon);
            handleMultiShoot(player, weapon, pwd);
        } else if (type == ShootType.CHARGE_AUTO) {
            // Для CHARGE_AUTO - каждый клик = заряд, полный заряд = выстрел
            handleChargeWeapon(player, weapon, pwd, false);
        } else if (type == ShootType.CHARGE_SOLO) {
            // Для CHARGE_SOLO - каждый клик = заряд
            // Если полный заряд и auto-shoot=true - автовыстрел
            // Если полный заряд и auto-shoot=false - выстрел по следующему клику
            handleChargeWeapon(player, weapon, pwd, false);
        } else if (type == ShootType.CHARGE_MULTI) {
            // Для CHARGE_MULTI - каждый клик = заряд
            // Если полный заряд и auto-shoot=true - автовыстрел мульти
            // Если полный заряд и auto-shoot=false - мульти выстрел по следующему клику
            handleChargeWeapon(player, weapon, pwd, false);
        } else if (type == ShootType.AUTO || type == ShootType.SOLO) {
            playShootAnimation(player, weapon);
            handleSingleShoot(player, weapon, pwd);
        }
    }

    private void handleMultiShoot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        if (pwd.isReloading()) {
            plugin.debug("Cannot multi shoot while reloading");
            return;
        }

        long currentTick = plugin.getServer().getCurrentTick();
        if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
            plugin.debug("MULTI: Too soon to shoot again (shoot-delay)");
            return;
        }

        int shotsToFire = Math.min(weapon.getShootConfig().getMultiShots(), getCurrentAmmo(player));
        if (shotsToFire <= 0) {
            plugin.debug("No ammo to fire multi shot");
            return;
        }

        plugin.debug("Handling multi shoot (" + shotsToFire + " shots)");

        AmmoType ammo = getSelectedAmmo(pwd, weapon);
        if (ammo == null) {
            plugin.debug("No ammo selected for multi shoot");
            return;
        }

        pwd.setLastShotTick(currentTick);
        playShootSound(player, weapon);

        for (int i = 0; i < shotsToFire; i++) {
            final int shotIndex = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline() || !isHoldingValidWeapon(player, pwd)) {
                        plugin.debug("Cannot fire fraction shot " + (shotIndex + 1) + " (player offline or weapon invalid)");
                        return;
                    }

                    if (!hasAmmo(player)) {
                        plugin.debug("No ammo left for shot " + (shotIndex + 1));
                        return;
                    }

                    plugin.debug("Firing fraction shot " + (shotIndex + 1) + "/" + shotsToFire);
                    fireFractionShot(player, weapon, pwd);

                    if (shotIndex == shotsToFire - 1) {
                        applyRecoil(player, ammo.getRecoil());
                    }
                }
            }.runTaskLater(plugin, i * weapon.getShootConfig().getMultiDelay());
        }
    }

    private void handleSingleShoot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        if (pwd.isReloading()) {
            plugin.debug("Cannot single shoot while reloading");
            return;
        }

        UUID uuid = player.getUniqueId();
        long currentTick = plugin.getServer().getCurrentTick();
        long lastRelease = lastClickRelease.getOrDefault(uuid, 0L);
        if (currentTick - lastRelease < 2) {
            plugin.debug("Too soon to shoot after release");
            return;
        }
        lastClickRelease.put(uuid, currentTick);

        AmmoType ammo = getSelectedAmmo(pwd, weapon);
        if (ammo == null) {
            plugin.debug("No ammo selected for single shoot");
            return;
        }

        if (!hasAmmo(player)) {
            plugin.debug("No ammo left for single shoot");
            return;
        }

        plugin.debug("Handling single shoot");
        pwd.setLastShotTick(currentTick);
        setCurrentAmmo(player, getCurrentAmmo(player) - 1);
        fireSingleShot(player, weapon, pwd, ammo);
    }

    private void fireSingleShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        plugin.debug("Firing single shot with ammo: " + ammo.getId() + " (amount: " + ammo.getAmount() + ")");

        Vector direction = player.getEyeLocation().getDirection();
        
        // Определяем состояние игрока
        boolean isSneaking = player.isSneaking();
        boolean isMoving = plugin.getMovementListener().isPlayerMoving(player.getUniqueId());
        
        // Выбираем базовые значения в зависимости от зума
        double baseSpread;
        double baseRecoil;
        
        if (pwd.isZoomed()) {
            baseSpread = ammo.getZoomSpread();
            baseRecoil = ammo.getZoomRecoil();
        } else {
            baseSpread = ammo.getSpread();
            baseRecoil = ammo.getRecoil();
        }
        
        // Применяем множители в зависимости от состояния
        double spreadMultiplier = 1.0;
        double recoilMultiplier = 1.0;
        
        if (isSneaking) {
            spreadMultiplier = ammo.getSneakSpreadMultiplier();
            recoilMultiplier = ammo.getSneakRecoilMultiplier();
        } else if (isMoving) {
            spreadMultiplier = ammo.getWalkSpreadMultiplier();
            recoilMultiplier = ammo.getWalkRecoilMultiplier();
        }
        
        double spread = baseSpread * spreadMultiplier;
        double recoil = baseRecoil * recoilMultiplier;
        
        plugin.debug("Player state - Sneaking: " + isSneaking + ", Moving: " + isMoving + ", Zoomed: " + pwd.isZoomed());
        plugin.debug("Using spread: " + spread + " (base: " + baseSpread + " * mult: " + spreadMultiplier + ")");
        plugin.debug("Using recoil: " + recoil + " (base: " + baseRecoil + " * mult: " + recoilMultiplier + ")");
        
        double maxRange = weapon.getRangeConfig().getMaxRange();

        if (ammo.getAmount() <= 1) {
            // Одиночная пуля с обычным spread
            if (spread > 0) {
                double angle = Math.random() * spread * Math.PI * 2;
                double radius = Math.random() * spread;
                direction.add(new Vector(Math.cos(angle) * radius, (Math.random() - 0.5) * radius * 2, Math.sin(angle) * radius));
                direction.normalize();
            }

            Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
            fireSingleProjectile(player, weapon, pwd, ammo, direction, start, maxRange);
        } else {
            // Несколько пуль (дробь) с amount-fov разбросом
            double spreadAngle = Math.toRadians(ammo.getAmountFov());

            for (int i = 0; i < ammo.getAmount(); i++) {
                Vector shotDirection = direction.clone();

                if (i > 0) {
                    // Первая пуля летит прямо, остальные с разбросом
                    double angle = Math.random() * Math.PI * 2;
                    double pitchOffset = (Math.random() - 0.5) * spreadAngle;
                    double yawOffset = (Math.random() - 0.5) * spreadAngle * 2;
                    shotDirection.rotateAroundY(yawOffset);
                    Vector cross = shotDirection.clone().crossProduct(new Vector(0, 1, 0)).normalize();
                    shotDirection.rotateAroundAxis(cross, pitchOffset);
                    shotDirection.normalize();
                }

                Location start = player.getEyeLocation().clone().add(shotDirection.clone().multiply(0.3));
                fireSingleProjectile(player, weapon, pwd, ammo, shotDirection, start, maxRange);
            }
        }

        applyRecoil(player, recoil);

        if (!ammo.getShootSound().isEmpty()) {
            player.playSound(player.getLocation(), ammo.getShootSound(), SoundCategory.PLAYERS, 1.0f, 1.0f);
        }
        
        // Обновляем анимацию арбалета при выстреле
        plugin.getCrossbowAnimationHandler().onShoot(player);
    }

    private void fireSingleProjectile(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo,
                                       Vector direction, Location start, double maxRange) {
        plugin.debug("=== FIRE PROJECTILE ===");
        plugin.debug("Start: " + start.getX() + ", " + start.getY() + ", " + start.getZ());
        plugin.debug("Direction: " + direction.getX() + ", " + direction.getY() + ", " + direction.getZ());
        plugin.debug("Max range: " + maxRange);

        RayTraceResult entityHit = rayTraceEntities(start, direction, maxRange, player);
        
        plugin.debug("Entity raytrace result: " + (entityHit != null ? "HIT" : "MISS"));
        if (entityHit != null) {
            plugin.debug("Hit entity: " + entityHit.getHitEntity().getType().getName());
            plugin.debug("Hit position: " + entityHit.getHitPosition());
        }

        Location impact = null;
        double distance = 0;
        boolean hitBlockFirst = false;
        double damageMultiplier = 1.0;
        boolean stoppedByBlock = false;

        // Проверяем все блоки по очереди (цепочка простреливаемых блоков)
        Location currentStart = start.clone();
        double remainingRange = maxRange;
        RayTraceResult blockHit = rayTraceBlocks(currentStart, direction, remainingRange);
        
        while (blockHit != null) {
            double blockDistance = blockHit.getHitPosition().distance(currentStart.toVector());
            if (blockDistance > remainingRange) {
                break;
            }
            
            Block block = blockHit.getHitBlock();
            if (block != null) {
                String blockType = block.getType().name().toLowerCase();
                double totalDistance = maxRange - remainingRange + blockDistance;
                
                if (throughBlocks.containsKey(blockType)) {
                    // Блок простреливаемый - применяем множитель и идём дальше
                    damageMultiplier *= throughBlocks.get(blockType);
                    plugin.debug("Hit shoot-through block: " + blockType + " (multiplier: " + throughBlocks.get(blockType) + ")");

                    // Проверяем следующий блок за этим
                    currentStart = blockHit.getHitPosition().toLocation(player.getWorld()).add(direction.clone().multiply(0.1));
                    remainingRange -= blockDistance;
                    blockHit = rayTraceBlocks(currentStart, direction, remainingRange);
                } else {
                    // Блок не простреливаемый - проверяем не сущность ли это
                    stoppedByBlock = true;
                    impact = blockHit.getHitPosition().toLocation(player.getWorld());
                    distance = totalDistance;
                    hitBlockFirst = true;
                    plugin.debug("Hit solid block: " + blockType + " at distance " + totalDistance);
                    
                    // Проверяем, не попали ли в сущность раньше чем в блок
                    RayTraceResult earlyEntityHit = rayTraceEntities(start, direction, totalDistance, player);
                    if (earlyEntityHit != null && earlyEntityHit.getHitEntity() instanceof LivingEntity) {
                        double entityDistance = earlyEntityHit.getHitPosition().distance(start.toVector());
                        if (entityDistance < totalDistance) {
                            // Сущность ближе - приоритет сущности
                            impact = earlyEntityHit.getHitPosition().toLocation(player.getWorld());
                            distance = entityDistance;
                            hitBlockFirst = false;
                            stoppedByBlock = false;
                            plugin.debug("Entity is closer than block (" + entityDistance + " < " + totalDistance + "), dealing damage");
                        }
                    }
                    break;
                }
            } else {
                break;
            }
        }
        
        // Если не остановились на блоке, проверяем сущности
        if (!stoppedByBlock) {
            plugin.debug("Checking entity hit...");
            // Перепроверяем сущности с оригинальной точки (сквозь все стёкла)
            entityHit = rayTraceEntities(start, direction, maxRange, player);

            plugin.debug("Entity hit result: " + (entityHit != null ? "HIT" : "MISS"));

            if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity) {
                double entityDistance = entityHit.getHitPosition().distance(start.toVector());
                plugin.debug("Entity distance: " + entityDistance + " / Max range: " + maxRange);

                if (entityDistance <= maxRange) {
                    impact = entityHit.getHitPosition().toLocation(player.getWorld());
                    distance = entityDistance;
                    hitBlockFirst = false; // Приоритет сущности
                    plugin.debug("Entity hit confirmed at distance " + distance);
                }
            }

            // Если нет сущности - трейсер на максимальную дальность
            if (impact == null) {
                plugin.debug("No entity hit, using max range impact");
                impact = start.clone().add(direction.clone().multiply(maxRange));
                distance = maxRange;
            }
        }

        if (distance > maxRange) {
            plugin.debug("Distance > maxRange, no damage");
            spawnTraceParticles(player, ammo, direction, maxRange, start, impact);
            return;
        }

        plugin.debug("=== CHECK DAMAGE CONDITIONS ===");
        plugin.debug("entityHit != null: " + (entityHit != null));
        plugin.debug("entityHit.getHitEntity() instanceof LivingEntity: " + (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity));
        plugin.debug("!hitBlockFirst: " + !hitBlockFirst);

        // Наносим урон только если попали в сущность и блок не блокирует
        if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity && !hitBlockFirst) {
            LivingEntity target = (LivingEntity) entityHit.getHitEntity();
            
            plugin.debug("=== HIT ENTITY ===");
            plugin.debug("Entity: " + target.getType().getName() + " | Name: " + target.getCustomName());
            plugin.debug("Hit position: " + entityHit.getHitPosition());
            plugin.debug("Distance: " + distance + " / MaxRange: " + maxRange);
            plugin.debug("HitBlockFirst: " + hitBlockFirst);
            plugin.debug("DamageMultiplier: " + damageMultiplier);

            double baseDamage = ammo.getDamage();
            double damage = calculateDamage(weapon, distance, baseDamage) * damageMultiplier;

            plugin.debug("Base ammo damage: " + baseDamage);
            plugin.debug("Calculated damage (with range): " + damage);
            
            // Разделение урона между пулями/дробинками
            int ammoAmount = ammo.getAmount();
            if (ammoAmount > 1) {
                damage = damage / ammoAmount;
                plugin.debug("Damage split between " + ammoAmount + " pellets: " + damage + " per pellet");
            }

            // Применяем множитель хитбокса
            String bodyPart = detectBodyPart(target, entityHit.getHitPosition());
            double hitboxMultiplier = getHitboxMultiplier(bodyPart);
            damage *= hitboxMultiplier;
            
            plugin.debug("Body part: " + bodyPart + " | Hitbox multiplier: " + hitboxMultiplier);
            plugin.debug("Damage after hitbox: " + damage);
            
            // Лог попадания в хитбокс
            plugin.debug("[HITBOX] Hit " + bodyPart.toUpperCase() + " for " + damage + " damage");

            // Применяем настройки урона
            damage = applyDamageSettings(damage);
            
            plugin.debug("Damage after settings: " + damage);

            // Наносим урон с учётом настроек
            applyDamage(target, player, damage, entityHit.getHitPosition());

            // Показываем эффекты попадания
            spawnHitParticles(target, bodyPart, entityHit.getHitPosition());
            
            plugin.debug("==================");
        }

        // Рисуем трейсер до реальной точки удара
        spawnTraceParticles(player, ammo, direction, distance, start, impact);
    }
    private void fireMultiShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        plugin.debug("Firing multi shot with ammo: " + ammo.getId() + " (amount: " + ammo.getAmount() + ")");

        Vector direction = player.getEyeLocation().getDirection();
        double spreadAngle = Math.toRadians(ammo.getAmountFov());
        double maxRange = weapon.getRangeConfig().getMaxRange();

        for (int i = 0; i < ammo.getAmount(); i++) {
            double angle = Math.random() * Math.PI * 2;
            double pitchOffset = (Math.random() - 0.5) * spreadAngle;
            double yawOffset = (Math.random() - 0.5) * spreadAngle * 2;
            Vector shotDirection = direction.clone();
            shotDirection.rotateAroundY(yawOffset);
            Vector cross = shotDirection.clone().crossProduct(new Vector(0, 1, 0)).normalize();
            shotDirection.rotateAroundAxis(cross, pitchOffset);
            shotDirection.normalize();

            Location start = player.getEyeLocation().clone().add(shotDirection.clone().multiply(0.3));

            RayTraceResult blockHit = rayTraceBlocks(start, shotDirection, maxRange);
            RayTraceResult entityHit = rayTraceEntities(start, shotDirection, maxRange, player);

            Location impact;
            double distance;
            boolean hitBlockFirst = false;
            double damageMultiplier = 1.0;

            if (blockHit != null) {
                double blockDistance = blockHit.getHitPosition().distance(start.toVector());
                if (blockDistance > maxRange) {
                    blockHit = null;
                }
            }

            if (entityHit != null) {
                double entityDistance = entityHit.getHitPosition().distance(start.toVector());
                if (entityDistance > maxRange) {
                    entityHit = null;
                }
            }

            if (blockHit != null && entityHit != null) {
                double distToBlock = blockHit.getHitPosition().distance(start.toVector());
                double distToEntity = entityHit.getHitPosition().distance(start.toVector());

                if (distToBlock < distToEntity) {
                    impact = blockHit.getHitPosition().toLocation(player.getWorld());
                    distance = distToBlock;
                    hitBlockFirst = true;

                    Block block = blockHit.getHitBlock();
                    if (block != null) {
                        String blockType = block.getType().name().toLowerCase();
                        if (throughBlocks.containsKey(blockType)) {
                            damageMultiplier *= throughBlocks.get(blockType);
                            hitBlockFirst = false;
                        }
                    }
                } else {
                    impact = entityHit.getHitPosition().toLocation(player.getWorld());
                    distance = distToEntity;
                }
            } else if (blockHit != null) {
                impact = blockHit.getHitPosition().toLocation(player.getWorld());
                distance = blockHit.getHitPosition().distance(start.toVector());
                hitBlockFirst = true;

                Block block = blockHit.getHitBlock();
                if (block != null) {
                    String blockType = block.getType().name().toLowerCase();
                    if (throughBlocks.containsKey(blockType)) {
                        damageMultiplier *= throughBlocks.get(blockType);
                        hitBlockFirst = false;
                    }
                }
            } else if (entityHit != null) {
                impact = entityHit.getHitPosition().toLocation(player.getWorld());
                distance = entityHit.getHitPosition().distance(start.toVector());
            } else {
                impact = start.clone().add(shotDirection.clone().multiply(maxRange));
                distance = maxRange;
            }

            if (distance > maxRange) {
                plugin.debug("Target is out of range (" + distance + " > " + maxRange + "), no damage");

                spawnTraceParticles(player, ammo, shotDirection, maxRange, start, impact);
                continue;
            }

            if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity && !hitBlockFirst) {
                LivingEntity target = (LivingEntity) entityHit.getHitEntity();

                double baseDamage = ammo.getDamage();
                double damage = calculateDamage(weapon, distance, baseDamage) * damageMultiplier;

                plugin.debug("Hit entity " + target.getName() + " for " + damage + " damage at distance " + distance);
                target.damage(damage, player);
            }

            spawnTraceParticles(player, ammo, shotDirection, distance, start, impact);
        }
    }

    private void spawnTraceParticles(Player player, AmmoType ammo, Vector direction, double trajectoryLength, Location start, Location impact) {
        plugin.debug("Spawning trace particles along trajectory (length: " + trajectoryLength + ")");

        for (AmmoType.TraceParticle particleConfig : ammo.getTraceParticles()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                double maxDistance = trajectoryLength;

                double step = maxDistance / particleConfig.getAmount();

                Particle particle = getValidParticle(particleConfig.getParticle());
                if (particle == null) {
                    return;
                }

                for (int i = 0; i < particleConfig.getAmount(); i++) {
                    double distance = step * i;
                    Location particleLocation = start.clone().add(direction.clone().multiply(distance + 0.3));

                    particleLocation.add(particleConfig.getOffset());

                    try {
                        Collection<Player> nearbyPlayers = player.getWorld().getPlayers().stream()
                                .filter(p -> p.getLocation().distance(particleLocation) <= 50)
                                .collect(Collectors.toList());

                        if (isColorParticle(particle)) {
                            for (String color : particleConfig.getColors()) {
                                Color colorRGB = Color.fromRGB(
                                        Integer.parseInt(color.substring(0, 2), 16),
                                        Integer.parseInt(color.substring(2, 4), 16),
                                        Integer.parseInt(color.substring(4, 6), 16)
                                );

                                Particle.DustOptions dustOptions = new Particle.DustOptions(
                                        colorRGB,
                                        particleConfig.getSize()
                                );

                                for (Player p : nearbyPlayers) {
                                    p.spawnParticle(particle, particleLocation, 1,
                                            0, 0, 0, 0, dustOptions);
                                }
                            }
                        } else {
                            for (Player p : nearbyPlayers) {
                                p.spawnParticle(particle, particleLocation, 1,
                                        0, 0, 0, (float)particleConfig.getSpeed());
                            }
                        }
                    } catch (Exception e) {
                        plugin.getLogger().warning("Error spawning particle: " + particleConfig.getParticle() + " - " + e.getMessage());
                    }
                }

                if (particleConfig.getSpeed() > 0 && isColorParticle(particle)) {
                    createBulletTrailEffect(player, direction, maxDistance, start, impact,
                            particleConfig, trajectoryLength);
                }
            }, particleConfig.getDelay());
        }
    }

    private Particle getValidParticle(String particleName) {
        String normalized = particleName.trim().toUpperCase();

        try {
            return Particle.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            switch (normalized) {
                case "DUST":
                case "REDSTONE":
                    return Particle.valueOf("DUST");
                case "ITEM_CRACK":
                    return Particle.valueOf("ITEM");
                case "BLOCK_CRACK":
                case "BLOCK_DUST":
                    return Particle.valueOf("BLOCK");
                case "FIREWORKS_SPARK":
                    return Particle.valueOf("FIREWORK");
                case "SMOKE":
                    return Particle.valueOf("SMOKE");
                case "LAVA":
                    return Particle.valueOf("LAVA");
                default:
                    plugin.getLogger().warning("Invalid particle type: " + particleName);
                    return null;
            }
        }
    }

    private boolean isColorParticle(Particle particle) {
        return particle == Particle.valueOf("DUST");
    }

    private void createBulletTrailEffect(Player player, Vector direction, double maxDistance,
                                         Location start, Location impact, AmmoType.TraceParticle particleConfig,
                                         double trajectoryLength) {
        double actualDistance = Math.min(trajectoryLength, maxDistance);

        int flightTicks = (int) (actualDistance / particleConfig.getSpeed());

        new BukkitRunnable() {
            int currentTick = 0;

            @Override
            public void run() {
                if (currentTick >= flightTicks) {
                    this.cancel();
                    return;
                }

                double distance = (actualDistance * currentTick) / flightTicks;
                Location bulletLocation = start.clone().add(direction.clone().multiply(distance + 0.3));

                bulletLocation.add(particleConfig.getOffset());

                try {
                    Particle particle = getValidParticle(particleConfig.getParticle());
                    if (particle == null) return;

                    Collection<Player> nearbyPlayers = player.getWorld().getPlayers().stream()
                            .filter(p -> p.getLocation().distance(bulletLocation) <= 50)
                            .collect(Collectors.toList());

                    if (isColorParticle(particle)) {
                        for (String color : particleConfig.getColors()) {
                            Color colorRGB = Color.fromRGB(
                                    Integer.parseInt(color.substring(0, 2), 16),
                                    Integer.parseInt(color.substring(2, 4), 16),
                                    Integer.parseInt(color.substring(4, 6), 16)
                            );

                            Particle.DustOptions dustOptions = new Particle.DustOptions(
                                    colorRGB,
                                    particleConfig.getSize()
                            );

                            for (Player p : nearbyPlayers) {
                                p.spawnParticle(particle, bulletLocation, 1,
                                        0, 0, 0, 0, dustOptions);
                            }
                        }
                    } else {
                        for (Player p : nearbyPlayers) {
                            p.spawnParticle(particle, bulletLocation, 1,
                                    0, 0, 0, (float)particleConfig.getSpeed());
                        }
                    }
                } catch (Exception ignored) {
                    plugin.getLogger().warning("Invalid particle type: " + particleConfig.getParticle());
                }

                currentTick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void spawnChargeEffects(Player player, Weapon weapon, int progress) {
        plugin.debug("Spawning charge effects (progress: " + progress + ")");

        for (Weapon.ChargeEffect effect : weapon.getShootConfig().getChargeEffects()) {
            // Проверяем, находится ли прогресс в диапазоне эффекта
            if (progress < effect.getMinCharge() || progress > effect.getMaxCharge()) {
                continue;
            }

            Location start = player.getEyeLocation();
            Vector direction = start.getDirection().normalize();
            
            // Длина линии
            double lineLength = effect.getLength();
            if (lineLength <= 0) lineLength = 1;
            
            // amount - это общее количество партиклов на всю линию
            int totalParticles = effect.getAmount();
            if (totalParticles < 1) totalParticles = 1;
            
            for (int i = 0; i < totalParticles; i++) {
                // Равномерно распределяем партиклы вдоль линии
                double distanceAlongLine = (i / (double) (totalParticles - 1)) * lineLength;
                Location point = start.clone().add(direction.clone().multiply(distanceAlongLine));
                
                // Добавляем смещение из конфига
                point.add(effect.getOffset());

                // Небольшой случайный разброс вокруг точки линии
                double offsetX = (Math.random() - 0.5) * effect.getSize();
                double offsetY = (Math.random() - 0.5) * effect.getSize();
                double offsetZ = (Math.random() - 0.5) * effect.getSize();
                Location particleLoc = point.clone().add(offsetX, offsetY, offsetZ);

                try {
                    Particle particle = Particle.valueOf(effect.getParticle().toUpperCase());
                    for (String color : effect.getColors()) {
                        if ("REDSTONE".equalsIgnoreCase(particle.name()) || "DUST".equalsIgnoreCase(particle.name())) {
                            float r = Integer.parseInt(color.substring(0, 2), 16) / 255f;
                            float g = Integer.parseInt(color.substring(2, 4), 16) / 255f;
                            float b = Integer.parseInt(color.substring(4, 6), 16) / 255f;
                            player.spawnParticle(particle, particleLoc, 1, r, g, b, 0, null, true);
                        } else {
                            player.spawnParticle(particle, particleLoc, 1, 0, 0, 0, 0, null, true);
                        }
                    }
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    private void playShootSound(Player player, Weapon weapon) {
        plugin.debug("Playing shoot sound");

        String sound = "minecraft:entity.generic.explode";
        if (weapon.getShootConfig().getType() == ShootType.FRACTION) {
            sound = "minecraft:entity.snowball.throw";
        }
        player.playSound(player.getLocation(), sound, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    private AmmoType getSelectedAmmo(PlayerWeaponData pwd, Weapon weapon) {
        plugin.debug("Getting selected ammo");

        for (String ammoType : weapon.getAmmoConfig().getAmmoTypes()) {
            AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoType);
            if (ammo != null) {
                plugin.debug("Found ammo type: " + ammo.getId());
                return ammo;
            }
        }
        return null;
    }

    private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
        plugin.debug("Checking if holding valid weapon");

        if (pwd.getCurrentWeaponId().isEmpty()) {
            plugin.debug("No weapon ID set");
            return false;
        }

        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || !hand.hasItemMeta()) {
            plugin.debug("No item in hand or no meta");
            return false;
        }

        // Проверяем gun_id через PersistentDataContainer — это надёжнее чем CMD
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        String itemId = hand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        
        if (itemId == null) {
            plugin.debug("No gun_id in item");
            return false;
        }

        boolean isValid = itemId.equals(pwd.getCurrentWeaponId());
        plugin.debug("Item gun_id: " + itemId + ", Current weapon: " + pwd.getCurrentWeaponId() + ", Valid: " + isValid);
        
        return isValid;
    }

    private void resetPlayerState(PlayerWeaponData pwd, Player player) {
        plugin.debug("Resetting player state");

        pwd.setCurrentWeaponId("");
        // Не сбрасываем патроны — они сохраняются за UUID оружия
        pwd.setReloading(false);
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(player);
        }
    }

    private double calculateDamage(Weapon weapon, double distance, double baseDamage) {
        plugin.debug("Calculating damage (distance: " + distance + ", base: " + baseDamage + ")");

        List<Weapon.RangeConfig.DebuffRange> debuffRanges = weapon.getRangeConfig().getDebuffRanges();

        debuffRanges.sort(Comparator.comparingDouble(Weapon.RangeConfig.DebuffRange::getRange));

        double damageMultiplier = 1.0;

        boolean found = false;
        for (Weapon.RangeConfig.DebuffRange debuff : debuffRanges) {
            if (distance <= debuff.getRange()) {
                damageMultiplier = debuff.getMultiplier();
                plugin.debug("Applied damage debuff: " + damageMultiplier + " at range " + debuff.getRange());
                found = true;
                break;
            }
        }

        if (!found && !debuffRanges.isEmpty()) {
            damageMultiplier = debuffRanges.get(debuffRanges.size() - 1).getMultiplier();
            plugin.debug("Using last damage debuff: " + damageMultiplier);
        }

        double damage = baseDamage * damageMultiplier;
        plugin.debug("Calculated damage: " + damage + " (base: " + baseDamage + " * multiplier: " + damageMultiplier + ")");
        return damage;
    }

    private void applyRecoil(Player player, double recoil) {
        plugin.debug("Applying recoil (" + recoil + ")");

        Location loc = player.getLocation().clone();
        float currentPitch = loc.getPitch();
        float currentYaw = loc.getYaw();

        double vertical = -recoil * 8.0;
        double horizontal = (Math.random() - 0.5) * recoil * 4.0;

        float newPitch = currentPitch + (float) vertical;
        float newYaw = currentYaw + (float) horizontal;

        newPitch = Math.max(-90.0f, Math.min(90.0f, newPitch));

        loc.setPitch(newPitch);
        loc.setYaw(newYaw);

        player.teleport(loc, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    private RayTraceResult rayTraceBlocks(Location start, Vector direction, double maxDistance) {
        try {
            return start.getWorld().rayTraceBlocks(start, direction, maxDistance,
                    FluidCollisionMode.NEVER, true);
        } catch (NoSuchMethodError | NoSuchFieldError e) {
            return start.getWorld().rayTraceBlocks(start, direction, maxDistance);
        }
    }

    private RayTraceResult rayTraceEntities(Location start, Vector direction, double maxDistance, Player exclude) {
        plugin.debug("RayTraceEntities: start=" + start.getX() + "," + start.getY() + "," + start.getZ());
        plugin.debug("RayTraceEntities: direction=" + direction.getX() + "," + direction.getY() + "," + direction.getZ());
        plugin.debug("RayTraceEntities: maxDistance=" + maxDistance);
        plugin.debug("RayTraceEntities: exclude=" + exclude.getName());
        
        try {
            RayTraceResult result = start.getWorld().rayTraceEntities(start, direction, maxDistance, 0.0,
                    entity -> entity != exclude && entity instanceof LivingEntity);
            plugin.debug("RayTraceEntities result: " + (result != null ? "HIT" : "MISS"));
            return result;
        } catch (NoSuchMethodError | NoSuchFieldError e) {
            RayTraceResult result = start.getWorld().rayTraceEntities(start, direction, maxDistance,
                    entity -> entity != exclude && entity instanceof LivingEntity);
            plugin.debug("RayTraceEntities result (fallback): " + (result != null ? "HIT" : "MISS"));
            return result;
        }
    }

    private void playShootAnimation(Player player, Weapon weapon) {
        String shootAnimId = weapon.getAnimationConfig().getShoot();
        if (shootAnimId == null || shootAnimId.isEmpty()) return;

        ShootAnimation anim = plugin.getWeaponManager().getShootAnimation(shootAnimId);
        if (anim == null || anim.getFrames().isEmpty()) return;

        int baseCMD = weapon.getCustomModelData();
        Integer zoomCMD = weapon.getZoomCustomModelData();
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        boolean isZoomed = pwd != null && pwd.isZoomed();

        // Сохраняем исходный CMD для возврата после анимации
        int originalCMD = isZoomed && zoomCMD != null ? zoomCMD : baseCMD;

        // Отменяем предыдущую анимацию если она есть
        BukkitRunnable prevAnim = activeShootAnimations.get(player.getUniqueId());
        if (prevAnim != null) {
            prevAnim.cancel();
            activeShootAnimations.remove(player.getUniqueId());
        }

        // Запускаем анимацию
        BukkitRunnable animTask = new BukkitRunnable() {
            int frameIndex = 0;
            int tickCounter = 0;
            final int totalFrames = anim.getFrames().size();

            @Override
            public void run() {
                if (!player.isOnline()) {
                    resetModel();
                    this.cancel();
                    activeShootAnimations.remove(player.getUniqueId());
                    return;
                }
                if (frameIndex >= totalFrames) {
                    resetModel();
                    this.cancel();
                    activeShootAnimations.remove(player.getUniqueId());
                    return;
                }

                try {
                    // Получаем актуальный предмет каждый кадр
                    ItemStack currentHand = player.getInventory().getItemInMainHand();
                    if (currentHand == null || !currentHand.hasItemMeta()) {
                        this.cancel();
                        activeShootAnimations.remove(player.getUniqueId());
                        return;
                    }
                    ItemMeta currentMeta = currentHand.getItemMeta();
                    if (currentMeta == null) {
                        this.cancel();
                        activeShootAnimations.remove(player.getUniqueId());
                        return;
                    }

                    AnimationFrame frame = anim.getFrames().get(frameIndex);
                    currentMeta.setCustomModelData(frame.getCustomModelData());
                    currentHand.setItemMeta(currentMeta);

                    tickCounter++;
                    if (tickCounter >= frame.getDuration()) {
                        frameIndex++;
                        tickCounter = 0;
                    }
                } catch (Exception e) {
                    plugin.debug("Error updating shoot animation: " + e.getMessage());
                    resetModel();
                    this.cancel();
                    activeShootAnimations.remove(player.getUniqueId());
                }
            }

            private void resetModel() {
                if (!player.isOnline()) return;
                ItemStack currentHand = player.getInventory().getItemInMainHand();
                if (currentHand == null || !currentHand.hasItemMeta()) return;
                ItemMeta currentMeta = currentHand.getItemMeta();
                if (currentMeta == null) return;
                currentMeta.setCustomModelData(originalCMD);
                currentHand.setItemMeta(currentMeta);
            }
        };

        activeShootAnimations.put(player.getUniqueId(), animTask);
        animTask.runTaskTimer(plugin, 0L, 1L);
    }

    /**
     * Применяет настройки урона (мин/макс и т.д.)
     */
    private double applyDamageSettings(double damage) {
        DamageConfig dmgConfig = plugin.getDamageConfig();
        
        if (!dmgConfig.isEnabled()) {
            return damage;
        }

        // Ограничиваем урон мин/макс значениями
        if (damage < dmgConfig.getMinDamage()) {
            damage = dmgConfig.getMinDamage();
        }
        if (damage > dmgConfig.getMaxDamage()) {
            damage = dmgConfig.getMaxDamage();
        }

        return damage;
    }

    /**
     * Наносит урон с учётом всех настроек и обходом защ��т
     */
    private void applyDamage(LivingEntity target, Player attacker, double damage, org.bukkit.util.Vector hitPosition) {
        DamageConfig dmgConfig = plugin.getDamageConfig();
        
        plugin.debug("=== APPLY DAMAGE ===");
        plugin.debug("Target: " + target.getType().getName() + " (" + target.getCustomName() + ")");
        plugin.debug("Target UUID: " + target.getUniqueId());
        plugin.debug("Attacker: " + attacker.getName());
        plugin.debug("Base damage: " + damage);
        plugin.debug("Target health before: " + target.getHealth() + " / " + target.getMaxHealth());
        plugin.debug("Target isDead: " + target.isDead());
        plugin.debug("NoDamageTicks: " + target.getNoDamageTicks() + " / " + target.getMaximumNoDamageTicks());
        plugin.debug("Invulnerable: " + target.isInvulnerable());
        
        // Сбрасываем неуязвимость для г��рантированного урона
        target.setNoDamageTicks(0);
        
        // Наносим урон через damage() — правил��но вызывает события
        plugin.debug("Calling target.damage(" + damage + ", " + attacker.getName() + ")");
        target.damage(damage, attacker);
        
        plugin.debug("Target health after: " + target.getHealth());
        plugin.debug("==================");
    }

    /**
     * Определяет часть тела по точке попадания
     */
    private String detectBodyPart(LivingEntity entity, org.bukkit.util.Vector hitPosition) {
        if (!plugin.getHitboxConfig().isEnabled()) {
            plugin.debug("Hitbox system disabled, returning torso");
            return "torso"; // По умолчанию тело
        }

        Location entityLoc = entity.getLocation();
        double relativeY = hitPosition.getY() - entityLoc.getY();
        double relativeX = hitPosition.getX() - entityLoc.getX();
        double relativeZ = hitPosition.getZ() - entityLoc.getZ();
        
        plugin.debug("=== DETECT BODY PART ===");
        plugin.debug("Hit position: " + hitPosition.getX() + ", " + hitPosition.getY() + ", " + hitPosition.getZ());
        plugin.debug("Entity location: " + entityLoc.getX() + ", " + entityLoc.getY() + ", " + entityLoc.getZ());
        plugin.debug("Relative position: X=" + relativeX + ", Y=" + relativeY + ", Z=" + relativeZ);

        // Проверяем хитбоксы от выше к ниже
        Map<String, HitboxConfig.Hitbox> boxes = plugin.getHitboxConfig().getBoxes();

        // Голова
        HitboxConfig.Hitbox headBox = boxes.get("head");
        if (headBox != null && isInBox(relativeX, relativeY, relativeZ, headBox)) {
            plugin.debug("Hit HEAD");
            return "head";
        }

        // Шея
        HitboxConfig.Hitbox neckBox = boxes.get("neck");
        if (neckBox != null && isInBox(relativeX, relativeY, relativeZ, neckBox)) {
            plugin.debug("Hit NECK");
            return "neck";
        }

        // Тело
        HitboxConfig.Hitbox torsoBox = boxes.get("torso");
        if (torsoBox != null && isInBox(relativeX, relativeY, relativeZ, torsoBox)) {
            plugin.debug("Hit TORSO");
            return "torso";
        }

        // Руки
        HitboxConfig.Hitbox leftArmBox = boxes.get("left_arm");
        if (leftArmBox != null && isInBox(relativeX, relativeY, relativeZ, leftArmBox)) {
            plugin.debug("Hit LEFT ARM");
            return "left_arm";
        }

        HitboxConfig.Hitbox rightArmBox = boxes.get("right_arm");
        if (rightArmBox != null && isInBox(relativeX, relativeY, relativeZ, rightArmBox)) {
            plugin.debug("Hit RIGHT ARM");
            return "right_arm";
        }

        // Ноги
        HitboxConfig.Hitbox leftLegBox = boxes.get("left_leg");
        if (leftLegBox != null && isInBox(relativeX, relativeY, relativeZ, leftLegBox)) {
            plugin.debug("Hit LEFT LEG");
            return "left_leg";
        }

        HitboxConfig.Hitbox rightLegBox = boxes.get("right_leg");
        if (rightLegBox != null && isInBox(relativeX, relativeY, relativeZ, rightLegBox)) {
            plugin.debug("Hit RIGHT LEG");
            return "right_leg";
        }

        plugin.debug("No body part matched, returning TORSO");
        return "torso"; // По умолчанию
    }

    /**
     * Проверяет, находится ли точка внутри хитбокса
     */
    private boolean isInBox(double relativeX, double relativeY, double relativeZ, HitboxConfig.Hitbox box) {
        double halfWidth = box.getWidth() / 2.0;
        double halfDepth = box.getDepth() / 2.0;

        return relativeX >= box.getOffsetX() - halfWidth &&
               relativeX <= box.getOffsetX() + halfWidth &&
               relativeY >= box.getOffsetY() &&
               relativeY <= box.getOffsetY() + box.getHeight() &&
               relativeZ >= box.getOffsetZ() - halfDepth &&
               relativeZ <= box.getOffsetZ() + halfDepth;
    }

    /**
     * Получает множитель урона для части тела
     */
    private double getHitboxMultiplier(String bodyPart) {
        return plugin.getHitboxConfig().getMultiplier(bodyPart);
    }

    /**
     * Показывает эффекты при попадании
     */
    private void spawnHitParticles(LivingEntity target, String bodyPart, org.bukkit.util.Vector hitPosition) {
        HitboxConfig.HitParticle hitParticle = plugin.getHitboxConfig().getHitParticle(bodyPart);
        if (hitParticle == null || !hitParticle.isEnabled()) {
            // Если для части тела нет эффектов, пробуем показать дебаг партиклы
            if (plugin.getHitboxConfig().isDebug()) {
                spawnHitboxDebugParticles(target, bodyPart);
            }
            return;
        }

        // Применяем смещение из конфига
        Location hitLoc = hitPosition.toLocation(target.getWorld());
        hitLoc.add(hitParticle.getOffsetX(), hitParticle.getOffsetY(), hitParticle.getOffsetZ());
        
        org.bukkit.Particle particle;
        try {
            particle = org.bukkit.Particle.valueOf(hitParticle.getParticleType());
        } catch (IllegalArgumentException e) {
            particle = org.bukkit.Particle.DUST;
        }
        
        if (particle == org.bukkit.Particle.DUST) {
            // Для REDSTONE/DUST используем DustOptions с цветом
            target.getWorld().spawnParticle(
                org.bukkit.Particle.DUST,
                hitLoc,
                hitParticle.getAmount(),
                0.3, 0.3, 0.3, // spread
                hitParticle.getSpeed(),
                new org.bukkit.Particle.DustOptions(hitParticle.getColor(), (float) hitParticle.getSize())
            );
        } else {
            // Для остальных партиклов
            target.getWorld().spawnParticle(
                particle,
                hitLoc,
                hitParticle.getAmount(),
                0.3, 0.3, 0.3, // spread
                hitParticle.getSpeed()
            );
        }
    }

    /**
     * Показывает партиклы при попадании в отладочном режиме
     */
    private void spawnHitboxDebugParticles(LivingEntity target, String bodyPart) {
        Location loc = target.getLocation().clone();
        
        // Цвет партикла в зависимости от части тела
        org.bukkit.Color color;
        switch (bodyPart) {
            case "head": color = org.bukkit.Color.RED; break;
            case "neck": color = org.bukkit.Color.ORANGE; break;
            case "torso": color = org.bukkit.Color.YELLOW; break;
            case "left_arm":
            case "right_arm": color = org.bukkit.Color.GREEN; break;
            case "left_leg":
            case "right_leg": color = org.bukkit.Color.BLUE; break;
            default: color = org.bukkit.Color.WHITE;
        }

        // Спавним партиклы
        for (int i = 0; i < 10; i++) {
            double offsetX = (Math.random() - 0.5) * 0.5;
            double offsetY = (Math.random() - 0.5) * 0.5;
            double offsetZ = (Math.random() - 0.5) * 0.5;
            
            Location particleLoc = loc.clone().add(offsetX, offsetY, offsetZ);
            particleLoc.getWorld().spawnParticle(org.bukkit.Particle.DUST, particleLoc, 1, 
                new org.bukkit.Particle.DustOptions(color, 1.0f));
        }
    }
}