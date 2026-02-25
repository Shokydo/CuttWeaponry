package ru.shokydo.cuttweaponry;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

public class WalkAnimation {
   protected final String id;
   protected final boolean offHandToggle;
   protected final List<AnimationFrame> mainHandFrames = new ArrayList();
   protected final List<AnimationFrame> offHandFrames = new ArrayList();

   public WalkAnimation(String id, ConfigurationSection section) {
      this.id = id;
      this.offHandToggle = section.getBoolean("off-hand-toggle", false);
      
      ConfigurationSection mainHandSection = section.getConfigurationSection("main-hand");
      if (mainHandSection != null) {
         this.loadFrames(mainHandSection.getConfigurationSection("frames"), this.mainHandFrames);
      }

      if (this.offHandToggle) {
         ConfigurationSection offHandSection = section.getConfigurationSection("off-hand");
         if (offHandSection != null) {
            this.loadFrames(offHandSection.getConfigurationSection("frames"), this.offHandFrames);
         } else {
            this.offHandFrames.addAll(this.mainHandFrames);
         }
      }
   }

   private void loadFrames(ConfigurationSection framesSection, List<AnimationFrame> targetList) {
      if (framesSection != null) {
         for (String frameKey : framesSection.getKeys(false)) {
            ConfigurationSection frameSec = framesSection.getConfigurationSection(frameKey);
            if (frameSec != null) {
               targetList.add(new AnimationFrame(frameSec));
            }
         }
      }
   }

   public String getId() {
      return this.id;
   }

   public boolean isOffHandToggle() {
      return this.offHandToggle;
   }

   public boolean hasOffHand() {
      return this.offHandToggle && !this.offHandFrames.isEmpty();
   }

   public List<AnimationFrame> getFrames() {
      return this.mainHandFrames;
   }

   public List<AnimationFrame> getFrames(boolean offHand) {
      return this.hasOffHand() && offHand ? this.offHandFrames : this.mainHandFrames;
   }

   public int getFrameCount() {
      return this.mainHandFrames.size();
   }

   public int getFrameCount(boolean offHand) {
      return this.hasOffHand() && offHand ? this.offHandFrames.size() : this.mainHandFrames.size();
   }
}
