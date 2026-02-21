package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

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

        int currentAmmo = plugin.getPlayerDataManager().getCurrentAmmo(player);
        if (currentAmmo >= weapon.getAmmoConfig().getMaxAmmo()) {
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

        String reloadAnimId = weapon.getAnimationConfig().getReload();
        if (reloadAnimId != null && !reloadAnimId.isEmpty()) {
            ReloadAnimation anim = plugin.getWeaponManager().getReloadAnimation(reloadAnimId);
            if (anim != null && !anim.getFrames().isEmpty()) {
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand != null && hand.hasItemMeta()) {
                    ItemMeta meta = hand.getItemMeta();
                    if (meta != null) {
                        final ItemStack finalHand = hand;
                        final ItemMeta finalMeta = meta;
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
                                        finalMeta.setCustomModelData(anim.getFrames().get(frameIndex).getCustomModelData());
                                        finalHand.setItemMeta(finalMeta);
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
            }
        }

        // Проверяем, достаточно ли патронов для перезарядки
        if (player.getGameMode() != GameMode.CREATIVE) {
            int requiredAmmo = weapon.getAmmoConfig().getMaxAmmo() - currentAmmo;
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
                plugin.getPlayerDataManager().setCurrentAmmo(player, weapon.getAmmoConfig().getMaxAmmo());
            } else {
                // В обычном режиме вычитаем патроны из инвентаря
                int currentAmmoReload = plugin.getPlayerDataManager().getCurrentAmmo(player);
                int requiredAmmo = weapon.getAmmoConfig().getMaxAmmo() - currentAmmoReload;
                int ammoInInventory = plugin.getPlayerDataManager().getTotalAmmoCount(player, weapon);

                if (ammoInInventory >= requiredAmmo) {
                    plugin.getPlayerDataManager().setCurrentAmmo(player, weapon.getAmmoConfig().getMaxAmmo());
                    plugin.getPlayerDataManager().removeAmmo(player, weapon, requiredAmmo);
                } else {
                    plugin.getPlayerDataManager().setCurrentAmmo(player, currentAmmoReload + ammoInInventory);
                    plugin.getPlayerDataManager().removeAmmo(player, weapon, ammoInInventory);
                }
            }

            pwd.setReloading(false);
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null && hand.hasItemMeta()) {
                ItemMeta meta = hand.getItemMeta();
                if (meta != null) {
                    int currentCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
                    if (currentCMD != weapon.getCustomModelData()) {
                        meta.setCustomModelData(weapon.getCustomModelData());
                        hand.setItemMeta(meta);
                    }
                }
            }
        }, weapon.getReloadConfig().getReloadDuration());
    }

    private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
        if (pwd.getCurrentWeaponId().isEmpty()) return false;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || !hand.hasItemMeta()) return false;
        ItemMeta meta = hand.getItemMeta();
        if (meta == null) return false;
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) return false;
        String gid = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return gid.equals(pwd.getCurrentWeaponId());
    }

    private void resetPlayerState(PlayerWeaponData pwd, Player player) {
        pwd.setCurrentWeaponId("");
        plugin.getPlayerDataManager().setCurrentAmmo(player, 0);
        pwd.setReloading(false);
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(player);
        }
    }
}