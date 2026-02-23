package ru.shokydo.cuttweaponry;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

public class AnimationFrame {
   private final Material material;
   private final int customModelData;
   private final int duration;

   public AnimationFrame(ConfigurationSection section) {
      String materialStr = section.getString("material", (String)null);
      this.material = materialStr != null ? Material.getMaterial(materialStr.toUpperCase()) : null;
      this.customModelData = section.getInt("custom_model_data", 0);
      this.duration = section.getInt("duration", 1);
   }

   public Material getMaterial() {
      return this.material;
   }

   public int getCustomModelData() {
      return this.customModelData;
   }

   public int getDuration() {
      return this.duration;
   }
}
