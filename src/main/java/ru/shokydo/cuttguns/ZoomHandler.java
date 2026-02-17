package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;

public class ZoomHandler {
    private final CuttGuns plugin;

    public ZoomHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }

    public void toggleZoom(Player player) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());

        if (!isHoldingValidWeapon(player, pwd)) {
            resetPlayerState(pwd, player);
            return;
        }

        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
        if (weapon == null) {
            resetPlayerState(pwd, player);
            return;
        }

        if (pwd.isZoomed()) {
            deactivateZoomSync(player, pwd, weapon);
        } else {
            activateZoomSync(player, pwd, weapon);
        }
    }

    public void forceCloseZoom(Player player) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (!pwd.isZoomed()) return;

        Weapon weapon = null;
        if (!pwd.getCurrentWeaponId().isEmpty()) {
            weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
        }
        deactivateZoomSync(player, pwd, weapon);
    }

    private void activateZoomSync(Player player, PlayerWeaponData pwd, Weapon weapon) {
        pwd.setZoomed(true);

        if (weapon.getZoomCustomModelData() != null) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null) {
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
                            if (currentCMD == weapon.getCustomModelData()) {
                                setCustomModelData.invoke(itemMeta, weapon.getZoomCustomModelData());
                                hand.setItemMeta((ItemMeta) itemMeta);
                            }
                        }
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Error activating zoom: " + e.getMessage());
                }
            }
        }

        // Проигрываем звук прицеливания
        String zoomSound = weapon.getZoomConfig().getZoomSound();
        if (!zoomSound.isEmpty()) {
            player.playSound(player.getLocation(), zoomSound, SoundCategory.PLAYERS, 1.0f, 1.0f);
        }

        if (weapon.getZoomConfig().getZoomEffect() > 0) {
            final int amplifier = weapon.getZoomConfig().getZoomEffect() - 1;
            BukkitTask task = new BukkitRunnable() {
                @Override
                public void run() {
                    if (!pwd.isZoomed() || !player.isOnline()) {
                        this.cancel();
                        return;
                    }
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, amplifier, false, false, false));
                }
            }.runTaskTimer(plugin, 0L, 18L);
            pwd.setZoomEffectTask(task);
        }
    }

    private void deactivateZoomSync(Player player, PlayerWeaponData pwd, Weapon weapon) {
        pwd.setZoomed(false);

        if (pwd.getZoomEffectTask() != null) {
            pwd.getZoomEffectTask().cancel();
            pwd.setZoomEffectTask(null);
        }

        if (weapon != null && weapon.getZoomCustomModelData() != null) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null) {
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
                            if (currentCMD == weapon.getZoomCustomModelData()) {
                                setCustomModelData.invoke(itemMeta, weapon.getCustomModelData());
                                hand.setItemMeta((ItemMeta) itemMeta);
                            }
                        }
                    }
                } catch (Exception e) {
                    plugin.getLogger().warning("Error deactivating zoom: " + e.getMessage());
                }
            }
        }

        player.removePotionEffect(PotionEffectType.SLOWNESS);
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
            deactivateZoomSync(player, pwd, null);
        }
    }
}