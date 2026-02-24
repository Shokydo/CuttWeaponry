package ru.shokydo.cuttweaponry;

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
        String equipAnimId = weapon.getAnimationConfig().getEquip();
        if (equipAnimId == null || equipAnimId.isEmpty()) {
            return;
        }

        EquipAnimation equipAnim = plugin.getWeaponManager().getEquipAnimation(equipAnimId);
        if (equipAnim == null || equipAnim.getFrames().isEmpty()) {
            return;
        }

        int equipDuration = weapon.getAnimationConfig().getEquipDuration();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || !hand.hasItemMeta()) {
            return;
        }

        ItemMeta meta = hand.getItemMeta();
        int originalCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;

        // Set equip cooldown - player cannot shoot during this time
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        long currentTick = plugin.getServer().getCurrentTick();
        pwd.setEquipCooldownTick(currentTick + equipDuration);

        new BukkitRunnable() {
            int frameIndex = 0;
            int ticksPlayed = 0;
            final int totalFrames = equipAnim.getFrames().size();

            @Override
            public void run() {
                if (!player.isOnline() || !player.getInventory().getItemInMainHand().equals(hand)) {
                    this.cancel();
                    return;
                }

                if (frameIndex < totalFrames) {
                    AnimationFrame frame = equipAnim.getFrames().get(frameIndex);
                    if (frame.getMaterial() != null) {
                        hand.setType(frame.getMaterial());
                    }
                    meta.setCustomModelData(frame.getCustomModelData());
                    hand.setItemMeta(meta);
                    player.getInventory().setItemInMainHand(hand);
                    frameIndex++;
                }

                ticksPlayed++;
                if (ticksPlayed >= equipDuration) {
                    // Restore original model
                    meta.setCustomModelData(originalCMD);
                    hand.setItemMeta(meta);
                    player.getInventory().setItemInMainHand(hand);
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
