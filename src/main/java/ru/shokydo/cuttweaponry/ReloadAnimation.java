package ru.shokydo.cuttweaponry;

import org.bukkit.configuration.ConfigurationSection;

public class ReloadAnimation extends BaseAnimation {
   public ReloadAnimation(String id, ConfigurationSection section) {
      super(id, section);
   }

   public int getReloadTicks() {
      return this.getFrames().isEmpty() ? 1 : ((AnimationFrame)this.getFrames().get(0)).getDuration();
   }
}
