package ru.shokydo.cuttweaponry;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;

public class HitboxConfig {
   private final boolean enabled;
   private final Map<String, Double> multipliers;
   private final Map<String, Hitbox> boxes;
   private final Map<String, HitParticle> hitParticles;
   private final boolean debug;

   public HitboxConfig(ConfigurationSection section) {
      if (section == null) {
         this.enabled = false;
         this.multipliers = new HashMap();
         this.boxes = new HashMap();
         this.hitParticles = new HashMap();
         this.debug = false;
      } else {
         this.enabled = section.getBoolean("enabled", true);
         this.debug = section.getBoolean("debug", false);
         this.multipliers = new HashMap();
         ConfigurationSection multSection = section.getConfigurationSection("multipliers");
         if (multSection != null) {
            Iterator var3 = multSection.getKeys(false).iterator();

            while(var3.hasNext()) {
               String key = (String)var3.next();
               this.multipliers.put(key, multSection.getDouble(key, 1.0));
            }
         }

         this.boxes = new HashMap();
         ConfigurationSection boxesSection = section.getConfigurationSection("boxes");
         if (boxesSection != null) {
            Iterator var9 = boxesSection.getKeys(false).iterator();

            while(var9.hasNext()) {
               String key = (String)var9.next();
               ConfigurationSection boxSection = boxesSection.getConfigurationSection(key);
               if (boxSection != null) {
                  this.boxes.put(key, new Hitbox(boxSection));
               }
            }
         }

         this.hitParticles = new HashMap();
         ConfigurationSection particlesSection = section.getConfigurationSection("hit-particles");
         if (particlesSection != null) {
            Iterator var11 = particlesSection.getKeys(false).iterator();

            while(var11.hasNext()) {
               String key = (String)var11.next();
               ConfigurationSection particleSection = particlesSection.getConfigurationSection(key);
               if (particleSection != null) {
                  this.hitParticles.put(key, new HitParticle(particleSection));
               }
            }
         }

      }
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public Map<String, Double> getMultipliers() {
      return this.multipliers;
   }

   public Map<String, Hitbox> getBoxes() {
      return this.boxes;
   }

   public Map<String, HitParticle> getHitParticles() {
      return this.hitParticles;
   }

   public boolean isDebug() {
      return this.debug;
   }

   public double getMultiplier(String bodyPart) {
      return (Double)this.multipliers.getOrDefault(bodyPart, 1.0);
   }

   public Hitbox getBox(String bodyPart) {
      return (Hitbox)this.boxes.get(bodyPart);
   }

   public HitParticle getHitParticle(String bodyPart) {
      return (HitParticle)this.hitParticles.get(bodyPart);
   }

   public static class Hitbox {
      private final double width;
      private final double height;
      private final double depth;
      private final double offsetX;
      private final double offsetY;
      private final double offsetZ;

      public Hitbox(ConfigurationSection section) {
         this.width = section.getDouble("width", 0.5);
         this.height = section.getDouble("height", 0.5);
         this.depth = section.getDouble("depth", 0.5);
         this.offsetX = section.getDouble("offset-x", 0.0);
         this.offsetY = section.getDouble("offset-y", 0.0);
         this.offsetZ = section.getDouble("offset-z", 0.0);
      }

      public double getWidth() {
         return this.width;
      }

      public double getHeight() {
         return this.height;
      }

      public double getDepth() {
         return this.depth;
      }

      public double getOffsetX() {
         return this.offsetX;
      }

      public double getOffsetY() {
         return this.offsetY;
      }

      public double getOffsetZ() {
         return this.offsetZ;
      }
   }

   public static class HitParticle {
      private final boolean enabled;
      private final String particleType;
      private final Color color;
      private final int amount;
      private final double speed;
      private final double size;
      private final double offsetX;
      private final double offsetY;
      private final double offsetZ;

      public HitParticle(ConfigurationSection section) {
         this.enabled = section.getBoolean("enabled", true);
         this.particleType = section.getString("particle", "REDSTONE");
         this.color = this.parseColor(section.getString("color", "255,0,0"));
         this.amount = section.getInt("amount", 10);
         this.speed = section.getDouble("speed", 0.5);
         this.size = section.getDouble("size", 1.0);
         this.offsetX = section.getDouble("offset-x", 0.0);
         this.offsetY = section.getDouble("offset-y", 0.0);
         this.offsetZ = section.getDouble("offset-z", 0.0);
      }

      private Color parseColor(String colorStr) {
         if (colorStr != null && !colorStr.isEmpty()) {
            try {
               String[] parts = colorStr.split(",");
               if (parts.length >= 3) {
                  int r = Integer.parseInt(parts[0].trim());
                  int g = Integer.parseInt(parts[1].trim());
                  int b = Integer.parseInt(parts[2].trim());
                  return Color.fromRGB(r, g, b);
               }
            } catch (Exception var6) {
            }

            return Color.RED;
         } else {
            return Color.RED;
         }
      }

      public boolean isEnabled() {
         return this.enabled;
      }

      public String getParticleType() {
         return this.particleType;
      }

      public Color getColor() {
         return this.color;
      }

      public int getAmount() {
         return this.amount;
      }

      public double getSpeed() {
         return this.speed;
      }

      public double getSize() {
         return this.size;
      }

      public double getOffsetX() {
         return this.offsetX;
      }

      public double getOffsetY() {
         return this.offsetY;
      }

      public double getOffsetZ() {
         return this.offsetZ;
      }
   }
}
