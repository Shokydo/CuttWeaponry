package ru.shokydo.cuttweaponry;

import org.bukkit.configuration.ConfigurationSection;

public class DamageConfig {
   private final boolean enabled;
   private final boolean bypassArmor;
   private final boolean bypassProtection;
   private final boolean bypassRegionDamage;
   private final double minDamage;
   private final double maxDamage;
   private final boolean useTrueDamage;
   private final boolean ignoreInvulnerability;

   public DamageConfig(ConfigurationSection section) {
      if (section == null) {
         this.enabled = true;
         this.bypassArmor = false;
         this.bypassProtection = false;
         this.bypassRegionDamage = false;
         this.minDamage = 0.5;
         this.maxDamage = 1000.0;
         this.useTrueDamage = false;
         this.ignoreInvulnerability = false;
      } else {
         this.enabled = section.getBoolean("enabled", true);
         this.bypassArmor = section.getBoolean("bypass-armor", false);
         this.bypassProtection = section.getBoolean("bypass-protection", false);
         this.bypassRegionDamage = section.getBoolean("bypass-region-damage", false);
         this.minDamage = section.getDouble("min-damage", 0.5);
         this.maxDamage = section.getDouble("max-damage", 1000.0);
         this.useTrueDamage = section.getBoolean("use-true-damage", false);
         this.ignoreInvulnerability = section.getBoolean("ignore-invulnerability", false);
      }
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public boolean isBypassArmor() {
      return this.bypassArmor;
   }

   public boolean isBypassProtection() {
      return this.bypassProtection;
   }

   public boolean isBypassRegionDamage() {
      return this.bypassRegionDamage;
   }

   public double getMinDamage() {
      return this.minDamage;
   }

   public double getMaxDamage() {
      return this.maxDamage;
   }

   public boolean isUseTrueDamage() {
      return this.useTrueDamage;
   }

   public boolean isIgnoreInvulnerability() {
      return this.ignoreInvulnerability;
   }
}
