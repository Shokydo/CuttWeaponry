package ru.shokydo.cuttweaponry;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

public class EquipAnimationHandler {
    private final CuttWeaponry plugin;

    public EquipAnimationHandler(CuttWeaponry plugin) {
        this.plugin = plugin;
    }

    public void playEquip(Player player, Weapon weapon) {
        plugin.debug("=== playEquip called for " + player.getName() + " ===");

        // Block equip during other animations (except walk)
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (pwd.isReloading() || pwd.isZooming() || pwd.isZoomExiting()) {
            plugin.debug("Cannot play equip animation during reload/zoom animation");
            return;
        }

        // Stop walk animation if running
        if (pwd.isWalking()) {
            plugin.debug("Stopping walk animation for equip");
            plugin.getMovementListener().stopWalkAnimation(player.getUniqueId());
        }

        String equipAnimId = weapon.getAnimationConfig().getEquip();
        plugin.debug("Equip animation ID from config: " + equipAnimId);
        
        if (equipAnimId == null || equipAnimId.isEmpty()) {
            plugin.debug("No equip animation ID configured for weapon " + weapon.getId());
            return;
        }

        EquipAnimation equipAnim = plugin.getWeaponManager().getEquipAnimation(equipAnimId);
        plugin.debug("Equip animation found: " + (equipAnim != null));
        
        if (equipAnim == null || equipAnim.getFrames().isEmpty()) {
            plugin.debug("Equip animation is null or has no frames");
            plugin.debug("Available equip animations: " + plugin.getWeaponManager().getEquipAnimations().keySet());
            return;
        }
        
        plugin.debug("Equip animation has " + equipAnim.getFrames().size() + " frames");

        int equipDuration = weapon.getAnimationConfig().getEquipDuration();
        plugin.debug("Equip duration: " + equipDuration + " ticks");

        ItemStack hand = player.getInventory().getItemInMainHand();
        plugin.debug("Hand item: " + (hand != null ? hand.getType() : "null"));

        if (hand == null || !hand.hasItemMeta()) {
            plugin.debug("Hand item is null or has no meta");
            return;
        }

        // Save original weapon UUID for comparison
        final String originalWeaponUuid = plugin.getPlayerDataManager().getItemUuid(hand);
        final String weaponId = weapon.getId();

        // Save CURRENT weapon state (including visual preset from modifiers)
        final Material currentMaterial = hand.getType();
        final int currentCustomModelData = hand.getItemMeta().getCustomModelData();
        plugin.debug("Current weapon state (with modifiers): material=" + currentMaterial + ", CMD=" + currentCustomModelData);

        // Set equip cooldown - player cannot shoot during this time
        long currentTick = plugin.getServer().getCurrentTick();
        long equipEndTick = currentTick + equipDuration;
        pwd.setEquipCooldownTick(equipEndTick);
        pwd.setEquipping(true);
        plugin.debug("Set equip cooldown until tick " + equipEndTick + " (current: " + currentTick + ")");

        new BukkitRunnable() {
            int frameIndex = 0;
            int ticksPlayed = 0;
            final int totalFrames = equipAnim.getFrames().size();

            @Override
            public void run() {
                plugin.debug("Equip animation tick: frame=" + frameIndex + "/" + totalFrames + ", ticks=" + ticksPlayed + "/" + equipDuration);

                if (!player.isOnline()) {
                    plugin.debug("Equip animation cancelled: player offline");
                    this.cancel();
                    return;
                }

                // Check if player still has item in hand
                ItemStack currentHand = player.getInventory().getItemInMainHand();
                if (currentHand == null || !currentHand.hasItemMeta()) {
                    plugin.debug("Equip animation cancelled: no item in hand");
                    this.cancel();
                    return;
                }
                
                // Check if player still holding same weapon by UUID
                String currentWeaponUuid = plugin.getPlayerDataManager().getItemUuid(currentHand);
                if (originalWeaponUuid != null && !originalWeaponUuid.equals(currentWeaponUuid)) {
                    plugin.debug("Equip animation cancelled: weapon UUID changed");
                    this.cancel();
                    return;
                }
                
                // Check if player still holding same weapon by ID
                String currentWeaponId = pwd.getCurrentWeaponId();
                if (currentWeaponId == null || !currentWeaponId.equals(weaponId)) {
                    plugin.debug("Equip animation cancelled: weapon changed from " + weaponId + " to " + currentWeaponId);
                    this.cancel();
                    return;
                }

                if (frameIndex < totalFrames) {
                    AnimationFrame frame = equipAnim.getFrames().get(frameIndex);
                    plugin.debug("Playing frame " + frameIndex + "/" + totalFrames + ": material=" + frame.getMaterial() + ", CMD=" + frame.getCustomModelData());

                    if (frame.getMaterial() != null) {
                        currentHand.setType(frame.getMaterial());
                    }
                    ItemMeta currentMeta = currentHand.getItemMeta();
                    if (currentMeta != null) {
                        currentMeta.setCustomModelData(frame.getCustomModelData());
                        currentHand.setItemMeta(currentMeta);
                        player.getInventory().setItemInMainHand(currentHand);
                    }
                    frameIndex++;
                }

                ticksPlayed++;
                if (ticksPlayed >= equipDuration) {
                    plugin.debug("Equip animation complete: restoring weapon state with modifiers");
                    // Restore weapon material and CMD (including visual preset from modifiers)
                    ItemStack currentHand2 = player.getInventory().getItemInMainHand();
                    if (currentHand2 != null && currentHand2.hasItemMeta()) {
                        ItemMeta currentMeta = currentHand2.getItemMeta();
                        if (currentMeta != null) {
                            if (!currentHand2.getType().equals(currentMaterial)) {
                                currentHand2.setType(currentMaterial);
                            }
                            currentMeta.setCustomModelData(currentCustomModelData);
                            currentHand2.setItemMeta(currentMeta);
                            plugin.debug("Restored: material=" + currentMaterial + ", CMD=" + currentCustomModelData);
                        }
                    }
                    pwd.setEquipping(false);
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        
        plugin.debug("Equip animation task scheduled");
    }
}
