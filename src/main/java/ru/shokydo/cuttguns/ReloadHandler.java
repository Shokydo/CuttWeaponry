package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.lang.reflect.Method;

public class ReloadHandler {
    private final CuttGuns plugin;

    public ReloadHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }

    public void startReload(Player player) {
        plugin.debug("Starting reload for " + player.getName());

        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (pwd.isReloading()) {
            plugin.debug("Already reloading");
            return;
        }

        if (!isHoldingValidWeapon(player, pwd)) {
            plugin.debug("Not holding valid weapon");
            resetPlayerState(pwd, player);
            return;
        }

        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
        if (weapon == null) {
            plugin.debug("No weapon found");
            return;
        }

        if (pwd.getCurrentAmmo() >= weapon.getAmmoConfig().getMaxAmmo()) {
            plugin.debug("Already has max ammo");
            return;
        }

        plugin.debug("Reloading weapon: " + weapon.getId());

        pwd.setReloading(true);
        pwd.setReloadTicks(0);

        if (!weapon.getZoomConfig().isZoomReload() && pwd.isZoomed()) {
            plugin.debug("Closing zoom for reload");
            new ZoomHandler(plugin).forceCloseZoom(player);
        }

        // Проигрываем звук перезарядки
        String reloadSound = weapon.getReloadConfig().getReloadSound();
        if (!reloadSound.isEmpty()) {
            plugin.debug("Playing reload sound: " + reloadSound);
            player.playSound(player.getLocation(), reloadSound, SoundCategory.PLAYERS, 1.0f, 1.0f);
        }

        if (!weapon.getReloadConfig().getAnim().isEmpty()) {
            ReloadAnimation anim = plugin.getWeaponManager().getReloadAnimation(weapon.getReloadConfig().getAnim());
            if (anim != null && !anim.getFrames().isEmpty()) {
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand != null && hand.hasItemMeta()) {
                    try {
                        Object itemMeta = hand.getItemMeta();
                        if (itemMeta != null) {
                            Class<?> metaClass = itemMeta.getClass();

                            // Получаем метод hasCustomModelData и устанавливаем доступ
                            Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
                            hasCustomModelData.setAccessible(true);

                            if ((boolean) hasCustomModelData.invoke(itemMeta)) {
                                Method getCustomModelData = metaClass.getMethod("getCustomModelData");
                                getCustomModelData.setAccessible(true);

                                Method setCustomModelData = metaClass.getMethod("setCustomModelData", int.class);
                                setCustomModelData.setAccessible(true);

                                final ItemStack finalHand = hand;
                                new BukkitRunnable() {
                                    int frameIndex = 0;
                                    final int totalFrames = anim.getFrames().size();

                                    @Override
                                    public void run() {
                                        if (!pwd.isReloading() || !player.getInventory().getItemInMainHand().equals(finalHand)) {
                                            plugin.debug("Reload animation canceled (not reloading or weapon changed)");
                                            this.cancel();
                                            return;
                                        }
                                        if (frameIndex < totalFrames) {
                                            try {
                                                setCustomModelData.invoke(itemMeta, anim.getFrames().get(frameIndex));
                                                finalHand.setItemMeta((ItemMeta) itemMeta);
                                                frameIndex++;
                                            } catch (Exception e) {
                                                plugin.debug("Error updating reload animation: " + e.getMessage());
                                                this.cancel();
                                            }
                                        } else {
                                            this.cancel();
                                        }
                                    }
                                }.runTaskTimer(plugin, 0L, anim.getReloadTicks());
                            }
                        }
                    } catch (Exception e) {
                        plugin.debug("Error during reload animation: " + e.getMessage());
                        plugin.getLogger().warning("Error during reload animation: " + e.getMessage());
                    }
                }
            }
        }

        // Проверяем, достаточно ли патронов для перезарядки
        if (player.getGameMode() != GameMode.CREATIVE) {
            int requiredAmmo = weapon.getAmmoConfig().getMaxAmmo() - pwd.getCurrentAmmo();
            if (plugin.getPlayerDataManager().getTotalAmmoCount(player, weapon) < requiredAmmo) {
                plugin.debug("Not enough ammo to reload (required: " + requiredAmmo + ", have: " +
                        plugin.getPlayerDataManager().getTotalAmmoCount(player, weapon) + ")");

                pwd.setReloading(false);
                return;
            }
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            plugin.debug("Reload complete");

            // В креативе игрок получает полный магазин независимо от наличия патронов
            if (player.getGameMode() == GameMode.CREATIVE) {
                pwd.setCurrentAmmo(weapon.getAmmoConfig().getMaxAmmo());
            } else {
                // В обычном режиме вычитаем патроны из инвентаря
                int requiredAmmo = weapon.getAmmoConfig().getMaxAmmo() - pwd.getCurrentAmmo();
                int ammoInInventory = plugin.getPlayerDataManager().getTotalAmmoCount(player, weapon);

                if (ammoInInventory >= requiredAmmo) {
                    pwd.setCurrentAmmo(weapon.getAmmoConfig().getMaxAmmo());
                    plugin.getPlayerDataManager().removeAmmo(player, weapon, requiredAmmo);
                } else {
                    pwd.setCurrentAmmo(pwd.getCurrentAmmo() + ammoInInventory);
                    plugin.getPlayerDataManager().removeAmmo(player, weapon, ammoInInventory);
                }
            }

            pwd.setReloading(false);
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null && hand.hasItemMeta()) {
                try {
                    Object itemMeta = hand.getItemMeta();
                    if (itemMeta != null) {
                        Class<?> metaClass = itemMeta.getClass();

                        // Получаем метод hasCustomModelData и устанавливаем доступ
                        Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
                        hasCustomModelData.setAccessible(true);

                        if ((boolean) hasCustomModelData.invoke(itemMeta)) {
                            Method getCustomModelData = metaClass.getMethod("getCustomModelData");
                            getCustomModelData.setAccessible(true);

                            Method setCustomModelData = metaClass.getMethod("setCustomModelData", int.class);
                            setCustomModelData.setAccessible(true);

                            int currentCMD = (int) getCustomModelData.invoke(itemMeta);
                            if (currentCMD != weapon.getCustomModelData()) {
                                setCustomModelData.invoke(itemMeta, weapon.getCustomModelData());
                                hand.setItemMeta((ItemMeta) itemMeta);
                            }
                        }
                    }
                } catch (Exception e) {
                    plugin.debug("Error resetting weapon model: " + e.getMessage());
                    plugin.getLogger().warning("Error resetting weapon model: " + e.getMessage());
                }
            }
        }, weapon.getReloadConfig().getReloadDelay());
    }

    private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
        if (pwd.getCurrentWeaponId().isEmpty()) return false;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null) return false;

        try {
            // Используем рефлексию для проверки наличия CustomModelData
            Object itemMeta = hand.getItemMeta();
            if (itemMeta == null) return false;

            Class<?> metaClass = itemMeta.getClass();

            // Получаем метод hasCustomModelData и устанавливаем доступ
            Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return false;

            // Получаем метод getCustomModelData и устанавливаем доступ
            Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int currentCMD = (int) getCustomModelData.invoke(itemMeta);

            Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
            if (weapon == null) return false;

            return weapon.getCustomModelData() == currentCMD ||
                    (weapon.getZoomCustomModelData() != null && weapon.getZoomCustomModelData() == currentCMD);
        } catch (Exception e) {
            plugin.getLogger().warning("Error checking weapon: " + e.getMessage());
            return false;
        }
    }

    private void resetPlayerState(PlayerWeaponData pwd, Player player) {
        pwd.setCurrentWeaponId("");
        pwd.setCurrentAmmo(0);
        pwd.setReloading(false);
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(player);
        }
    }
}