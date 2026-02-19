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

import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;

public class ShootHandler {
    private final CuttGuns plugin;
    private final Map<String, Double> throughBlocks = new HashMap<>();
    private final Map<UUID, Long> lastClickRelease = new HashMap<>();
    private final Map<UUID, Integer> chargeProgress = new HashMap<>();
    private final Map<UUID, BukkitTask> chargeTask = new HashMap<>();

    public ShootHandler(CuttGuns plugin) {
        this.plugin = plugin;
        reloadConfig();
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

        if (weapon.getShootConfig().getType() == ShootType.AUTO_CHARGE && !isHeld) {
            plugin.debug("Cannot handle AUTO_CHARGE without holding the button");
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
            handleMultiShoot(player, weapon, pwd);
        } else if (weapon.getShootConfig().getType() == ShootType.SOLO ||
                weapon.getShootConfig().getType() == ShootType.SOLO_CHARGE) {
            if (isHeld) {
                plugin.debug("SOLO/SOLO_CHARGE shoot type, but button is held (should not happen)");
                return;
            }
            plugin.debug("Handling SOLO/SOLO_CHARGE shoot");
            handleSingleShoot(player, weapon, pwd);
        } else if (weapon.getShootConfig().getType() == ShootType.AUTO) {
            // ИСПРАВЛЕНИЕ: Для режима AUTO выстрел происходит при клике (не удержании)
            if (isHeld) {
                plugin.debug("AUTO shoot type, but button is held (should not happen for single shot)");
                return;
            }

            if (pwd.getCurrentAmmo() <= 0) {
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
        } else if (weapon.getShootConfig().getType() == ShootType.AUTO_CHARGE) {
            plugin.debug("Handling AUTO_CHARGE shoot");
            handleChargeWeapon(player, weapon, pwd, isHeld);
        }
    }

    private void handleChargeWeapon(Player player, Weapon weapon, PlayerWeaponData pwd, boolean isHeld) {
        plugin.debug("Handling charge weapon for " + player.getName());

        if (!isHeld) {
            plugin.debug("Charge button released");
            if (chargeProgress.containsKey(player.getUniqueId())) {
                if (chargeProgress.get(player.getUniqueId()) >= weapon.getShootConfig().getChargeDelay()) {
                    plugin.debug("Charge complete, firing charged shot");
                    fireChargedShot(player, weapon, pwd);
                }
                chargeProgress.remove(player.getUniqueId());
                if (chargeTask.containsKey(player.getUniqueId())) {
                    chargeTask.get(player.getUniqueId()).cancel();
                    chargeTask.remove(player.getUniqueId());
                }
            }
            return;
        }

        if (!chargeProgress.containsKey(player.getUniqueId())) {
            plugin.debug("Starting charge progress");
            chargeProgress.put(player.getUniqueId(), 0);

            BukkitTask task = new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline() || !isHoldingValidWeapon(player, pwd)) {
                        plugin.debug("Player is offline or weapon is not valid, canceling charge");
                        chargeProgress.remove(player.getUniqueId());
                        this.cancel();
                        return;
                    }

                    int progress = chargeProgress.get(player.getUniqueId());
                    progress++;
                    chargeProgress.put(player.getUniqueId(), progress);

                    plugin.debug("Charge progress: " + progress + "/" + weapon.getShootConfig().getChargeDelay());

                    if (progress >= weapon.getShootConfig().getChargeDelay()) {
                        plugin.debug("Charge complete, firing charged shot");
                        fireChargedShot(player, weapon, pwd);
                        this.cancel();
                        return;
                    }

                    spawnChargeEffects(player, weapon, progress);
                }
            }.runTaskTimer(plugin, 0L, 1L);

            chargeTask.put(player.getUniqueId(), task);
        }
    }

    private void fireChargedShot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        plugin.debug("Firing charged shot");

        Weapon.ShootConfig shootConfig = weapon.getShootConfig();
        AmmoType ammo = getSelectedAmmo(pwd, weapon);

        if (ammo == null) {
            plugin.debug("No ammo selected");
            return;
        }

        if (shootConfig.getType() == ShootType.AUTO_CHARGE) {
            plugin.debug("Firing AUTO_CHARGE shot");
            fireAutoChargeShot(player, weapon, pwd, ammo);
        } else if (shootConfig.getType() == ShootType.MULTI_CHARGE) {
            plugin.debug("Firing MULTI_CHARGE shot");
            fireMultiChargeShot(player, weapon, pwd, ammo);
        } else {
            plugin.debug("Firing single charged shot");
            fireSingleShoot(player, weapon, pwd, ammo);
        }
    }

    private void fireAutoChargeShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        if (pwd.getCurrentAmmo() <= 0) {
            plugin.debug("No ammo left, cannot fire auto charge shot");
            return;
        }

        plugin.debug("Firing auto charge shot (ammo: " + pwd.getCurrentAmmo() + ")");

        pwd.setLastShotTick(plugin.getServer().getCurrentTick());
        pwd.setCurrentAmmo(pwd.getCurrentAmmo() - 1);
        playShootSound(player, weapon);

        Vector direction = player.getEyeLocation().getDirection();
        Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
        Location impact = start.clone().add(direction.clone().multiply(weapon.getRangeConfig().getMaxRange()));

        spawnTraceParticles(player, ammo, direction, weapon.getRangeConfig().getMaxRange(), start, impact);

        fireSingleShot(player, weapon, pwd, ammo);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || !isHoldingValidWeapon(player, pwd) || pwd.getCurrentAmmo() <= 0) {
                    plugin.debug("Stopping auto fire (player offline, weapon invalid, or no ammo)");
                    this.cancel();
                    return;
                }

                plugin.debug("Auto fire tick (ammo: " + pwd.getCurrentAmmo() + ")");
                pwd.setLastShotTick(plugin.getServer().getCurrentTick());
                pwd.setCurrentAmmo(pwd.getCurrentAmmo() - 1);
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
        int shotsToFire = Math.min(weapon.getShootConfig().getMultiShots(), pwd.getCurrentAmmo());
        if (shotsToFire <= 0) {
            plugin.debug("No ammo to fire multi charge shot");
            return;
        }

        plugin.debug("Firing multi charge shot (" + shotsToFire + " shots)");

        pwd.setLastShotTick(plugin.getServer().getCurrentTick());
        pwd.setCurrentAmmo(pwd.getCurrentAmmo() - shotsToFire);
        playShootSound(player, weapon);

        for (int i = 0; i < shotsToFire; i++) {
            final int shotIndex = i;
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline() || !isHoldingValidWeapon(player, pwd)) {
                        plugin.debug("Cannot fire shot " + (shotIndex + 1) + " (player offline or weapon invalid)");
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
        if (pwd.getCurrentAmmo() <= 0) {
            plugin.debug("No ammo left, cannot fire single shot");
            return;
        }

        plugin.debug("Firing single shot (ammo: " + pwd.getCurrentAmmo() + ")");

        pwd.setLastShotTick(plugin.getServer().getCurrentTick());
        pwd.setCurrentAmmo(pwd.getCurrentAmmo() - 1);
        playShootSound(player, weapon);
        fireSingleShot(player, weapon, pwd, ammo);
    }

    private void fireFractionShot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        AmmoType ammo = getSelectedAmmo(pwd, weapon);
        if (ammo == null) {
            plugin.debug("No ammo selected for fraction shot");
            return;
        }
        fireSingleShot(player, weapon, pwd, ammo);
    }

    public void handleClick(Player player) {
        UUID uid = player.getUniqueId();
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(uid);
        
        if (!isHoldingValidWeapon(player, pwd)) {
            resetPlayerState(pwd, player);
            return;
        }
        
        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
        if (weapon == null) return;
        
        ShootType type = weapon.getShootConfig().getType();
        
        if (type == ShootType.AUTO_CHARGE) {
            int required = Math.max(1, weapon.getShootConfig().getChargeSize());
            int cur = Math.min(required, chargeProgress.getOrDefault(uid, 0) + 1);
            chargeProgress.put(uid, cur);
            plugin.debug("Click added charge for " + player.getName() + " -> " + cur + "/" + required);
            spawnChargeEffects(player, weapon, cur);
            return;
        }
        
        // Проверка на shoot-delay для SOLO и MULTI
        long currentTick = plugin.getServer().getCurrentTick();
        if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
            plugin.debug("Too soon to shoot again (shoot-delay)");
            return;
        }
        
        if (type == ShootType.MULTI) {
            handleMultiShoot(player, weapon, pwd);
        } else if (type == ShootType.AUTO || type == ShootType.SOLO || type == ShootType.SOLO_CHARGE) {
            handleSingleShoot(player, weapon, pwd);
        }
    }

    private void handleMultiShoot(Player player, Weapon weapon, PlayerWeaponData pwd) {
        long currentTick = plugin.getServer().getCurrentTick();
        if (currentTick - pwd.getLastShotTick() < weapon.getShootConfig().getShootDelay()) {
            plugin.debug("MULTI: Too soon to shoot again (shoot-delay)");
            return;
        }
        
        int shotsToFire = Math.min(weapon.getShootConfig().getMultiShots(), pwd.getCurrentAmmo());
        if (shotsToFire <= 0) {
            plugin.debug("No ammo to fire multi shot");
            return;
        }

        plugin.debug("Handling multi shoot (" + shotsToFire + " shots)");

        pwd.setLastShotTick(currentTick);
        pwd.setCurrentAmmo(pwd.getCurrentAmmo() - shotsToFire);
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

                    plugin.debug("Firing fraction shot " + (shotIndex + 1) + "/" + shotsToFire);
                    fireFractionShot(player, weapon, pwd);

                    if (shotIndex == shotsToFire - 1) {
                        applyRecoil(player, weapon.getShootConfig().getRecoil());
                    }
                }
            }.runTaskLater(plugin, i * weapon.getShootConfig().getMultiDelay());
        }
    }

    private void handleSingleShoot(Player player, Weapon weapon, PlayerWeaponData pwd) {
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

        plugin.debug("Handling single shoot");
        // Обновляем lastShotTick ПЕРЕД выстрелом
        pwd.setLastShotTick(currentTick);
        fireSingleShot(player, weapon, pwd, ammo);
    }

    private void fireSingleShot(Player player, Weapon weapon, PlayerWeaponData pwd, AmmoType ammo) {
        plugin.debug("Firing single shot with ammo: " + ammo.getId());

        Vector direction = player.getEyeLocation().getDirection();
        // ИСПРАВЛЕНИЕ: Используем параметры напрямую из AmmoType
        double spread = pwd.isZoomed() ? ammo.getZoomSpread() : ammo.getSpread();

        if (spread > 0) {
            double angle = Math.random() * spread * Math.PI * 2;
            double radius = Math.random() * spread;
            direction.add(new Vector(Math.cos(angle) * radius, (Math.random() - 0.5) * radius * 2, Math.sin(angle) * radius));
            direction.normalize();
        }

        Location start = player.getEyeLocation().clone().add(direction.clone().multiply(0.3));
        double maxRange = weapon.getRangeConfig().getMaxRange();

        plugin.debug("Weapon max-range: " + maxRange);

        // Правильное определение точки удара с учетом максимальной дальности
        RayTraceResult blockHit = rayTraceBlocks(start, direction, maxRange);
        RayTraceResult entityHit = rayTraceEntities(start, direction, maxRange, player);

        Location impact;
        double distance;
        boolean hitBlockFirst = false;
        double damageMultiplier = 1.0;

        // ДОПОЛНИТЕЛЬНАЯ ПРОВЕРКА: убедимся, что результаты rayTrace находятся в пределах maxRange
        if (blockHit != null) {
            double blockDistance = blockHit.getHitPosition().distance(start.toVector());
            if (blockDistance > maxRange) {
                plugin.debug("Block hit is out of range (" + blockDistance + " > " + maxRange + "), ignoring");
                blockHit = null;
            }
        }

        if (entityHit != null) {
            double entityDistance = entityHit.getHitPosition().distance(start.toVector());
            if (entityDistance > maxRange) {
                plugin.debug("Entity hit is out of range (" + entityDistance + " > " + maxRange + "), ignoring");
                entityHit = null;
            }
        }

        // Определяем реальную точку удара
        if (blockHit != null && entityHit != null) {
            double distToBlock = blockHit.getHitPosition().distance(start.toVector());
            double distToEntity = entityHit.getHitPosition().distance(start.toVector());

            plugin.debug("Block hit at: " + distToBlock + ", Entity hit at: " + distToEntity);

            if (distToBlock < distToEntity) {
                impact = blockHit.getHitPosition().toLocation(player.getWorld());
                distance = distToBlock;
                hitBlockFirst = true;

                // Проверяем, можно ли стрелять через блок
                Block block = blockHit.getHitBlock();
                if (block != null) {
                    String blockType = block.getType().name().toLowerCase();
                    if (throughBlocks.containsKey(blockType)) {
                        damageMultiplier *= throughBlocks.get(blockType);
                        hitBlockFirst = false;
                        plugin.debug("Shooting through block: " + blockType + " with multiplier: " + damageMultiplier);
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

            plugin.debug("Block hit at: " + distance);

            // Проверяем, можно ли стрелять через блок
            Block block = blockHit.getHitBlock();
            if (block != null) {
                String blockType = block.getType().name().toLowerCase();
                if (throughBlocks.containsKey(blockType)) {
                    damageMultiplier *= throughBlocks.get(blockType);
                    hitBlockFirst = false;
                    plugin.debug("Shooting through block: " + blockType + " with multiplier: " + damageMultiplier);
                }
            }
        } else if (entityHit != null) {
            impact = entityHit.getHitPosition().toLocation(player.getWorld());
            distance = entityHit.getHitPosition().distance(start.toVector());
            plugin.debug("Entity hit at: " + distance);
        } else {
            // Если ничего не найдено, используем максимальную дальность
            impact = start.clone().add(direction.clone().multiply(maxRange));
            distance = maxRange;
            plugin.debug("No hit, using max range: " + distance);
        }

        // КРИТИЧЕСКАЯ ПРОВЕРКА: если расстояние превышает максимальную дальность, не наносим урон
        if (distance > maxRange) {
            plugin.debug("Target is out of range (" + distance + " > " + maxRange + "), no damage");
            // Создаем трейсер только до максимальной дальности
            spawnTraceParticles(player, ammo, direction, maxRange, start, impact);
            return;
        }

        // Наносим урон только если цель в пределах дальности и не заблокирована блоком
        if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity && !hitBlockFirst) {
            LivingEntity target = (LivingEntity) entityHit.getHitEntity();

            // ИСПРАВЛЕНИЕ: Используем урон из патронов, а не фиксированный
            double baseDamage = ammo.getDamage();
            double damage = calculateDamage(weapon, distance, baseDamage) * damageMultiplier;

            plugin.debug("Hit entity " + target.getName() + " for " + damage + " damage at distance " + distance);
            target.damage(damage, player);
        } else {
            plugin.debug("No damage: entityHit=" + (entityHit != null) + ", hitBlockFirst=" + hitBlockFirst);
        }

        // Создаем трейсер до реальной точки удара
        spawnTraceParticles(player, ammo, direction, distance, start, impact);

        // ИСПРАВЛЕНИЕ: Используем отдачу из патронов
        double recoil = pwd.isZoomed() ? ammo.getZoomRecoil() : ammo.getRecoil();
        applyRecoil(player, recoil);

        // Проигрываем звук выстрела из патронов
        if (!ammo.getShootSound().isEmpty()) {
            player.playSound(player.getLocation(), ammo.getShootSound(), SoundCategory.PLAYERS, 1.0f, 1.0f);
        }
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

            // Правильное определение точки удара с учетом максимальной дальности
            RayTraceResult blockHit = rayTraceBlocks(start, shotDirection, maxRange);
            RayTraceResult entityHit = rayTraceEntities(start, shotDirection, maxRange, player);

            Location impact;
            double distance;
            boolean hitBlockFirst = false;
            double damageMultiplier = 1.0;

            // ДОПОЛНИТЕЛЬНАЯ ПРОВЕРКА: убедимся, что результаты rayTrace находятся в пределах maxRange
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

            // Определяем реальную точку удара
            if (blockHit != null && entityHit != null) {
                double distToBlock = blockHit.getHitPosition().distance(start.toVector());
                double distToEntity = entityHit.getHitPosition().distance(start.toVector());

                if (distToBlock < distToEntity) {
                    impact = blockHit.getHitPosition().toLocation(player.getWorld());
                    distance = distToBlock;
                    hitBlockFirst = true;

                    // Проверяем, можно ли стрелять через блок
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

                // Проверяем, можно ли стрелять через блок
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
                // Если ничего не найдено, используем максимальную дальность
                impact = start.clone().add(shotDirection.clone().multiply(maxRange));
                distance = maxRange;
            }

            // КРИТИЧЕСКАЯ ПРОВЕРКА: если расстояние превышает максимальную дальность, не наносим урон
            if (distance > maxRange) {
                plugin.debug("Target is out of range (" + distance + " > " + maxRange + "), no damage");

                // Создаем трейсер только до максимальной дальности
                spawnTraceParticles(player, ammo, shotDirection, maxRange, start, impact);
                continue;
            }

            // Наносим урон только если цель в пределах дальности
            if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity && !hitBlockFirst) {
                LivingEntity target = (LivingEntity) entityHit.getHitEntity();

                // ИСПРАВЛЕНИЕ: Используем урон из патронов
                double baseDamage = ammo.getDamage();
                double damage = calculateDamage(weapon, distance, baseDamage) * damageMultiplier;

                plugin.debug("Hit entity " + target.getName() + " for " + damage + " damage at distance " + distance);
                target.damage(damage, player);
            }

            // Создаем трейсер до реальной точки удара
            spawnTraceParticles(player, ammo, shotDirection, distance, start, impact);
        }
    }

    private void spawnTraceParticles(Player player, AmmoType ammo, Vector direction, double trajectoryLength, Location start, Location impact) {
        plugin.debug("Spawning trace particles along trajectory (length: " + trajectoryLength + ")");

        for (AmmoType.TraceParticle particleConfig : ammo.getTraceParticles()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // ИСПРАВЛЕНИЕ: Используем переданную длину траектории, а не пересчитываем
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
        // Нормализуем имя частицы
        String normalized = particleName.trim().toUpperCase();

        try {
            // Пытаемся получить частицу по имени
            return Particle.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            // Специальные случаи для совместимости со старыми версиями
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
        // В новых версиях только DUST является цветной частицей
        return particle == Particle.valueOf("DUST");
    }

    private void createBulletTrailEffect(Player player, Vector direction, double maxDistance,
                                         Location start, Location impact, AmmoType.TraceParticle particleConfig,
                                         double trajectoryLength) {
        // ИСПРАВЛЕНИЕ: Используем переданную длину траектории
        double actualDistance = Math.min(trajectoryLength, maxDistance);

        // Вычисляем время полета пули (в тиках)
        int flightTicks = (int) (actualDistance / particleConfig.getSpeed());

        new BukkitRunnable() {
            int currentTick = 0;

            @Override
            public void run() {
                if (currentTick >= flightTicks) {
                    this.cancel();
                    return;
                }

                // Позиция пули вдоль траектории
                double distance = (actualDistance * currentTick) / flightTicks;
                Location bulletLocation = start.clone().add(direction.clone().multiply(distance + 0.3));

                // Применяем offset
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

        double progressRatio = (double) progress / weapon.getShootConfig().getChargeDelay();
        for (Weapon.ChargeEffect effect : weapon.getChargeEffects()) {
            if (progress < effect.getDelay()) continue;

            Location start = player.getEyeLocation();
            Vector direction = start.getDirection();
            Location point = start.clone().add(direction.clone().multiply(weapon.getRangeConfig().getMaxRange() * progressRatio));

            for (int i = 0; i < effect.getAmount(); i++) {
                double angle = Math.random() * Math.PI * 2;
                double radius = Math.random() * 0.5;
                Vector offset = new Vector(Math.cos(angle) * radius, Math.sin(angle) * radius, 0);
                Location particleLoc = point.clone().add(offset);

                if (effect.isOnCenter()) {
                    Vector toCenter = particleLoc.toVector().subtract(start.toVector()).normalize();
                    particleLoc = start.clone().add(toCenter.multiply(1.0 + progressRatio * 10));
                }

                try {
                    Particle particle = Particle.valueOf(effect.getParticle().toUpperCase());
                    for (String color : effect.getColors()) {
                        if ("REDSTONE".equalsIgnoreCase(particle.name()) || "DUST".equalsIgnoreCase(particle.name())) {
                            float r = Integer.parseInt(color.substring(0, 2), 16) / 255f;
                            float g = Integer.parseInt(color.substring(2, 4), 16) / 255f;
                            float b = Integer.parseInt(color.substring(4, 6), 16) / 255f;
                            player.spawnParticle(particle, particleLoc, 1, r, g, b, effect.getSpeed(), null, true);
                        } else {
                            player.spawnParticle(particle, particleLoc, 1, 0, 0, 0, effect.getSpeed(), null, true);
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
        if (hand == null) {
            plugin.debug("No item in hand");
            return false;
        }

        try {
            Object itemMeta = hand.getItemMeta();
            if (itemMeta == null) {
                plugin.debug("No item meta");
                return false;
            }

            Class<?> metaClass = itemMeta.getClass();

            Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) {
                plugin.debug("No custom model data");
                return false;
            }

            Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int currentCMD = (int) getCustomModelData.invoke(itemMeta);

            Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
            if (weapon == null) {
                plugin.debug("Weapon object is null");
                return false;
            }

            plugin.debug("Current CMD: " + currentCMD);
            plugin.debug("Weapon CMD: " + weapon.getCustomModelData());
            plugin.debug("Zoom CMD: " + (weapon.getZoomCustomModelData() != null ? weapon.getZoomCustomModelData() : "null"));

            boolean isValid = weapon.getCustomModelData() == currentCMD ||
                    (weapon.getZoomCustomModelData() != null && weapon.getZoomCustomModelData() == currentCMD);

            if (!isValid) {
                plugin.debug("Weapon in hand is not valid");
            }

            return isValid;
        } catch (Exception e) {
            plugin.debug("Error checking weapon: " + e.getMessage());
            plugin.getLogger().warning("Error checking weapon: " + e.getMessage());
            return false;
        }
    }

    private void resetPlayerState(PlayerWeaponData pwd, Player player) {
        plugin.debug("Resetting player state");

        pwd.setCurrentWeaponId("");
        pwd.setCurrentAmmo(0);
        pwd.setReloading(false);
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(player);
        }
    }

    private double calculateDamage(Weapon weapon, double distance, double baseDamage) {
        plugin.debug("Calculating damage (distance: " + distance + ", base: " + baseDamage + ")");

        // Получаем дебаффы из конфигурации оружия
        List<Weapon.RangeConfig.DebuffRange> debuffRanges = weapon.getRangeConfig().getDebuffRanges();

        // Сортируем дебаффы по дальности по возрастанию
        debuffRanges.sort(Comparator.comparingDouble(Weapon.RangeConfig.DebuffRange::getRange));

        double damageMultiplier = 1.0;

        // Находим первый дебафф, который превышает текущую дистанцию
        boolean found = false;
        for (Weapon.RangeConfig.DebuffRange debuff : debuffRanges) {
            if (distance <= debuff.getRange()) {
                damageMultiplier = debuff.getMultiplier();
                plugin.debug("Applied damage debuff: " + damageMultiplier + " at range " + debuff.getRange());
                found = true;
                break;
            }
        }

        // Если не нашли подходящий дебафф, используем последний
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

        double vertical = recoil * 8.0;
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
            // ИСПРАВЛЕНИЕ: Используем правильные параметры для rayTraceBlocks
            return start.getWorld().rayTraceBlocks(start, direction, maxDistance,
                    FluidCollisionMode.NEVER, true);
        } catch (NoSuchMethodError | NoSuchFieldError e) {
            // Совместимость со старыми версиями
            return start.getWorld().rayTraceBlocks(start, direction, maxDistance);
        }
    }

    private RayTraceResult rayTraceEntities(Location start, Vector direction, double maxDistance, Player exclude) {
        try {
            // ИСПРАВЛЕНИЕ: Убран компаратор и добавлен параметр raySize
            return start.getWorld().rayTraceEntities(start, direction, maxDistance, 0.0,
                    entity -> entity != exclude && entity instanceof LivingEntity);
        } catch (NoSuchMethodError | NoSuchFieldError e) {
            // Совместимость со старыми версиями
            return start.getWorld().rayTraceEntities(start, direction, maxDistance,
                    entity -> entity != exclude && entity instanceof LivingEntity);
        }
    }
}