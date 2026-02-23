package ru.shokydo.cuttweaponry;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public class CrossbowAnimationHandler {
   private final CuttWeaponry plugin;
   private final Map<UUID, BukkitTask> poseTasks = new HashMap();

   public CrossbowAnimationHandler(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   public void startCrossbowPose(Player player) {
   }

   public void stopCrossbowPose(Player player) {
      if (player != null) {
         UUID uuid = player.getUniqueId();
         BukkitTask task = (BukkitTask)this.poseTasks.remove(uuid);
         if (task != null) {
            task.cancel();
         }

      }
   }

   public void onShoot(Player player) {
   }

   public void onStartReload(Player player) {
      this.stopCrossbowPose(player);
   }

   public void onPlayerQuit(Player player) {
      this.stopCrossbowPose(player);
   }

   public void cleanup() {
      Iterator var1 = this.poseTasks.values().iterator();

      while(var1.hasNext()) {
         BukkitTask task = (BukkitTask)var1.next();
         task.cancel();
      }

      this.poseTasks.clear();
   }
}
