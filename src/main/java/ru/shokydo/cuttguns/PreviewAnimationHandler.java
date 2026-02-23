package ru.shokydo.cuttguns;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

public class PreviewAnimationHandler {
    private final CuttGuns plugin;

    public PreviewAnimationHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }

    public void playPreview(Player player, Weapon weapon) {
        String previewAnimId = weapon.getAnimationConfig().getPreview();
        if (previewAnimId == null || previewAnimId.isEmpty()) {
            return;
        }

        WalkAnimation previewAnim = plugin.getWeaponManager().getWalkAnimation(previewAnimId);
        if (previewAnim == null || previewAnim.getFrames().isEmpty()) {
            return;
        }

        int previewDuration = weapon.getAnimationConfig().getPreviewDuration();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || !hand.hasItemMeta()) {
            return;
        }

        ItemMeta meta = hand.getItemMeta();
        int originalCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
        
        // Set preview cooldown - player cannot shoot during this time
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        long currentTick = plugin.getServer().getCurrentTick();
        pwd.setPreviewCooldownTick(currentTick + previewDuration);

        new BukkitRunnable() {
            int frameIndex = 0;
            int ticksPlayed = 0;
            final int totalFrames = previewAnim.getFrames().size();

            @Override
            public void run() {
                if (!player.isOnline() || !player.getInventory().getItemInMainHand().equals(hand)) {
                    this.cancel();
                    return;
                }

                if (frameIndex < totalFrames) {
                    AnimationFrame frame = previewAnim.getFrames().get(frameIndex);
                    if (frame.getMaterial() != null) {
                        hand.setType(frame.getMaterial());
                    }
                    meta.setCustomModelData(frame.getCustomModelData());
                    hand.setItemMeta(meta);
                    player.getInventory().setItemInMainHand(hand);
                    frameIndex++;
                }

                ticksPlayed++;
                if (ticksPlayed >= previewDuration) {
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
