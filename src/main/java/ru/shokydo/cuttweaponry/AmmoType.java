package ru.shokydo.cuttweaponry;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

public class AmmoType {
   private final String id;
   private final String name;
   private final List<String> lore;
   private final Material material;
   private final int customModelData;
   private final int maxStack;
   private final double damage;
   private final double recoil;
   private final double spread;
   private final int amount;
   private final double amountFov;
   private final double zoomRecoil;
   private final double zoomSpread;
   private final double walkRecoilMultiplier;
   private final double walkSpreadMultiplier;
   private final double sneakRecoilMultiplier;
   private final double sneakSpreadMultiplier;
   private final String shootSound;
   private final double maxRange;
   private final List<DebuffRange> debuffRanges;
   private final List<TraceParticle> traceParticles;

   public AmmoType(ConfigurationSection config) {
      this.id = config.getName();
      this.name = config.getString("name", "Unnamed Ammo");
      this.lore = config.getStringList("lore");
      this.material = Material.valueOf(config.getString("material", "ARROW"));
      this.customModelData = config.getInt("custom_model_data", 0);
      this.maxStack = config.getInt("max-stack", 64);
      ConfigurationSection shootConfig = config.getConfigurationSection("shoot");
      if (shootConfig != null) {
         this.damage = shootConfig.getDouble("damage", 10.0);
         this.recoil = shootConfig.getDouble("recoil", 0.25);
         this.spread = shootConfig.getDouble("spread", 0.05);
         this.amount = shootConfig.getInt("amount", 1);
         this.amountFov = shootConfig.getDouble("amount-fov", 30.0);
         this.zoomRecoil = shootConfig.getDouble("zoom-recoil", 0.08);
         this.zoomSpread = shootConfig.getDouble("zoom-spread", 0.01);
         this.walkRecoilMultiplier = shootConfig.getDouble("walk-recoil", 1.0);
         this.walkSpreadMultiplier = shootConfig.getDouble("walk-spread", 1.0);
         this.sneakRecoilMultiplier = shootConfig.getDouble("sneak-recoil", 1.0);
         this.sneakSpreadMultiplier = shootConfig.getDouble("sneak-spread", 1.0);
         this.shootSound = shootConfig.getString("shoot-sound", "");
         this.maxRange = shootConfig.getDouble("max-range", 192.0);
         this.debuffRanges = this.loadDebuffRanges(shootConfig.getConfigurationSection("debuff-ranges"));
      } else {
         this.damage = 10.0;
         this.recoil = 0.25;
         this.spread = 0.05;
         this.amount = 1;
         this.amountFov = 30.0;
         this.zoomRecoil = 0.08;
         this.zoomSpread = 0.01;
         this.walkRecoilMultiplier = 1.0;
         this.walkSpreadMultiplier = 1.0;
         this.sneakRecoilMultiplier = 1.0;
         this.sneakSpreadMultiplier = 1.0;
         this.shootSound = "";
         this.maxRange = 192.0;
         this.debuffRanges = new ArrayList();
      }

      this.traceParticles = new ArrayList();
      ConfigurationSection traceParticlesSection = config.getConfigurationSection("trace-particle");
      if (traceParticlesSection != null) {
         Iterator var4 = traceParticlesSection.getKeys(false).iterator();

         while(var4.hasNext()) {
            String effectId = (String)var4.next();
            ConfigurationSection effectSection = traceParticlesSection.getConfigurationSection(effectId);
            String particle = effectSection.getString("particle", "smoke");
            List<String> colors = effectSection.getStringList("color");
            if (colors.isEmpty()) {
               String colorStr = effectSection.getString("color", "FFFFFF");
               colors = Arrays.asList(colorStr.split(","));
            }

            float size = (float)effectSection.getDouble("size", 1.0);
            int duration = effectSection.getInt("duration", 0);
            int amount = effectSection.getInt("amount", 100);
            double speed = effectSection.getDouble("speed", 1.0);
            String offsetStr = effectSection.getString("offset", "0,0,0");
            Vector offset = this.parseVector(offsetStr);
            int delay = effectSection.getInt("delay", 0);
            this.traceParticles.add(new TraceParticle(effectId, particle, colors, size, duration, amount, speed, offset, delay));
         }
      }

   }

   private List<DebuffRange> loadDebuffRanges(ConfigurationSection section) {
      List<DebuffRange> ranges = new ArrayList();
      if (section == null) {
         return ranges;
      } else {
         List<Map<?, ?>> list = section.getMapList("");
         if (list != null) {
            Iterator var4 = list.iterator();

            while(var4.hasNext()) {
               Map<?, ?> entry = (Map)var4.next();

               try {
                  double range = 0.0;
                  double multiplier = 1.0;
                  Object m;
                  if (entry.containsKey("range")) {
                     m = entry.get("range");
                     range = m instanceof Number ? ((Number)m).doubleValue() : Double.parseDouble(String.valueOf(m));
                  }

                  if (entry.containsKey("multiplier")) {
                     m = entry.get("multiplier");
                     multiplier = m instanceof Number ? ((Number)m).doubleValue() : Double.parseDouble(String.valueOf(m));
                  }

                  ranges.add(new DebuffRange(range, multiplier));
               } catch (Exception var11) {
               }
            }
         }

         return ranges;
      }
   }

   private Vector parseVector(String vectorStr) {
      String[] parts = vectorStr.split(",");
      if (parts.length != 3) {
         return new Vector(0, 0, 0);
      } else {
         try {
            double x = Double.parseDouble(parts[0].trim());
            double y = Double.parseDouble(parts[1].trim());
            double z = Double.parseDouble(parts[2].trim());
            return new Vector(x, y, z);
         } catch (NumberFormatException var9) {
            return new Vector(0, 0, 0);
         }
      }
   }

   public ItemStack toItemStack() {
      ItemStack item = new ItemStack(this.material, 1);

      try {
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(this.parseColors(this.name));
            List<String> processedLore = new ArrayList();
            Iterator var14 = this.lore.iterator();

            while(var14.hasNext()) {
               String line = (String)var14.next();
               processedLore.add(this.parseColors(line));
            }

            meta.setLore(processedLore);
            meta.setCustomModelData(this.customModelData);
            meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
            meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_UNBREAKABLE});
            item.setItemMeta(meta);
         }
      } catch (Exception var12) {
         try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta != null) {
               Class<?> metaClass = itemMeta.getClass();
               Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
               hasCustomModelData.setAccessible(true);
               Method getCustomModelData = metaClass.getMethod("getCustomModelData");
               getCustomModelData.setAccessible(true);
               Method setCustomModelData = metaClass.getMethod("setCustomModelData", Integer.TYPE);
               setCustomModelData.setAccessible(true);
               setCustomModelData.invoke(itemMeta, this.customModelData);
               Method setDisplayName = metaClass.getMethod("setDisplayName", String.class);
               setDisplayName.setAccessible(true);
               setDisplayName.invoke(itemMeta, this.name);
               Method setLore = metaClass.getMethod("setLore", List.class);
               setLore.setAccessible(true);
               setLore.invoke(itemMeta, this.lore);
               Method addItemFlags = metaClass.getMethod("addItemFlags", ItemFlag[].class);
               addItemFlags.setAccessible(true);
               addItemFlags.invoke(itemMeta, new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE});
               item.setItemMeta((ItemMeta)itemMeta);
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }

      return item;
   }

   private String parseColors(String input) {
      if (input == null) {
         return "";
      } else {
         Pattern hexPattern = Pattern.compile("<#([A-Fa-f0-9]{6})>");
         Matcher hexMatcher = hexPattern.matcher(input);
         StringBuffer sb = new StringBuffer();

         while(hexMatcher.find()) {
            String hex = hexMatcher.group(1);
            char var10002 = hex.charAt(0);
            hexMatcher.appendReplacement(sb, "§x§" + var10002 + "§" + hex.charAt(1) + "§" + hex.charAt(2) + "§" + hex.charAt(3) + "§" + hex.charAt(4) + "§" + hex.charAt(5));
         }

         hexMatcher.appendTail(sb);
         return sb.toString().replace("&", "§");
      }
   }

   public String getId() {
      return this.id;
   }

   public String getName() {
      return this.name;
   }

   public List<String> getLore() {
      return this.lore;
   }

   public Material getMaterial() {
      return this.material;
   }

   public int getCustomModelData() {
      return this.customModelData;
   }

   public int getMaxStack() {
      return this.maxStack;
   }

   public double getDamage() {
      return this.damage;
   }

   public double getRecoil() {
      return this.recoil;
   }

   public double getSpread() {
      return this.spread;
   }

   public int getAmount() {
      return this.amount;
   }

   public double getAmountFov() {
      return this.amountFov;
   }

   public double getZoomRecoil() {
      return this.zoomRecoil;
   }

   public double getZoomSpread() {
      return this.zoomSpread;
   }

   public double getWalkRecoilMultiplier() {
      return this.walkRecoilMultiplier;
   }

   public double getWalkSpreadMultiplier() {
      return this.walkSpreadMultiplier;
   }

   public double getSneakRecoilMultiplier() {
      return this.sneakRecoilMultiplier;
   }

   public double getSneakSpreadMultiplier() {
      return this.sneakSpreadMultiplier;
   }

   public String getShootSound() {
      return this.shootSound;
   }

   public double getMaxRange() {
      return this.maxRange;
   }

   public List<DebuffRange> getDebuffRanges() {
      return this.debuffRanges;
   }

   public List<TraceParticle> getTraceParticles() {
      return this.traceParticles;
   }

   public static class TraceParticle {
      private final String id;
      private final String particle;
      private final List<String> colors;
      private final float size;
      private final int duration;
      private final int amount;
      private final double speed;
      private final Vector offset;
      private final int delay;

      public TraceParticle(String id, String particle, List<String> colors, float size, int duration, int amount, double speed, Vector offset, int delay) {
         this.id = id;
         this.particle = particle;
         this.colors = colors;
         this.size = size;
         this.duration = duration;
         this.amount = amount;
         this.speed = speed;
         this.offset = offset;
         this.delay = delay;
      }

      public String getId() {
         return this.id;
      }

      public String getParticle() {
         return this.particle;
      }

      public List<String> getColors() {
         return this.colors;
      }

      public float getSize() {
         return this.size;
      }

      public int getDuration() {
         return this.duration;
      }

      public int getAmount() {
         return this.amount;
      }

      public double getSpeed() {
         return this.speed;
      }

      public Vector getOffset() {
         return this.offset;
      }

      public int getDelay() {
         return this.delay;
      }
   }

   public static class DebuffRange {
      private final double range;
      private final double multiplier;

      public DebuffRange(double range, double multiplier) {
         this.range = range;
         this.multiplier = multiplier;
      }

      public double getRange() {
         return this.range;
      }

      public double getMultiplier() {
         return this.multiplier;
      }
   }
}
