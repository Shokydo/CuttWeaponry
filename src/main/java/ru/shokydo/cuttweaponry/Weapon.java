package ru.shokydo.cuttweaponry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public class Weapon {
   public static ShootType ShootType;
   private final String id;
   private final WeaponHandConfig mainHandConfig;
   private final WeaponHandConfig offHandConfig;
   private final boolean offHandToggle;
   private final double movementSpeed;
   private final boolean modifiersEnabled;
   private final AnimationConfig animationConfig;
   private final ReloadConfig reloadConfig;
   private final ShootConfig shootConfig;
   private final ZoomConfig zoomConfig;
   private final RangeConfig rangeConfig;
   private final AmmoConfig ammoConfig;
   private final ShootMultiplierConfig shootMultiplierConfig;

   public Weapon(String id, ConfigurationSection section) {
      this.id = id;
      this.offHandToggle = section.getBoolean("off-hand-toggle", false);
      this.movementSpeed = section.getDouble("movement-speed", 1.0);
      this.modifiersEnabled = section.getBoolean("modifiers", true);
      ConfigurationSection mainHandSection = section.getConfigurationSection("main-hand");
      if (mainHandSection != null) {
         this.mainHandConfig = new WeaponHandConfig(mainHandSection);
      } else {
         this.mainHandConfig = new WeaponHandConfig(section);
      }

      if (this.offHandToggle) {
         ConfigurationSection offHandSection = section.getConfigurationSection("off-hand");
         if (offHandSection != null) {
            this.offHandConfig = new WeaponHandConfig(offHandSection);
         } else {
            this.offHandConfig = this.mainHandConfig;
         }
      } else {
         this.offHandConfig = null;
      }

      this.animationConfig = new AnimationConfig(section.getConfigurationSection("animations"));
      this.reloadConfig = new ReloadConfig(section.getConfigurationSection("reload"));
      this.shootConfig = new ShootConfig(section.getConfigurationSection("shoot"));
      this.zoomConfig = new ZoomConfig(section.getConfigurationSection("zoom"), section.getConfigurationSection("shoot"));
      this.rangeConfig = new RangeConfig(section.getConfigurationSection("range-config"));
      this.ammoConfig = new AmmoConfig(section.getConfigurationSection("ammo"));
      this.shootMultiplierConfig = new ShootMultiplierConfig(section.getConfigurationSection("shoot-multiplier"));
   }

   public boolean isOffHandToggle() {
      return this.offHandToggle;
   }

   public boolean hasOffHand() {
      return this.offHandToggle && this.offHandConfig != null;
   }

   public ItemStack toItemStack() {
      return this.toItemStack(true, false);
   }

   public ItemStack toItemStack(boolean generateNewUuid, boolean offHand) {
      WeaponHandConfig config = this.hasOffHand() && offHand ? this.offHandConfig : this.mainHandConfig;
      ItemStack item = new ItemStack(config.getMaterial());
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(config.getName());
         meta.setLore((List)(config.getLore() != null ? new ArrayList(config.getLore()) : Collections.emptyList()));
         NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
         meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.id);
         NamespacedKey uuidKey = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_uuid");
         if (generateNewUuid || !meta.getPersistentDataContainer().has(uuidKey, PersistentDataType.STRING)) {
            String uniqueId = UUID.randomUUID().toString();
            meta.getPersistentDataContainer().set(uuidKey, PersistentDataType.STRING, uniqueId);
         }

         // Set default ammo type for this weapon instance
         if (this.ammoConfig.getDefaultType() != null) {
            NamespacedKey ammoKey = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "selected_ammo");
            meta.getPersistentDataContainer().set(ammoKey, PersistentDataType.STRING, this.ammoConfig.getDefaultType());
         }

         meta.setCustomModelData(config.getCustomModelData());
         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ATTRIBUTES});
         meta.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_UNBREAKABLE});
         item.setItemMeta(meta);
      }

      return item;
   }

   public String getName() {
      return this.mainHandConfig.getName();
   }

   public List<String> getLore() {
      return this.mainHandConfig.getLore();
   }

   public Material getMaterial() {
      return this.mainHandConfig.getMaterial();
   }

   public int getCustomModelData() {
      return this.mainHandConfig.getCustomModelData();
   }

   public Integer getZoomCustomModelData() {
      return this.zoomConfig.getZoomCustomModelData();
   }

   public double getMovementSpeed() {
      return this.movementSpeed;
   }

   public boolean isModifiersEnabled() {
      return this.modifiersEnabled;
   }

   public String getOffHandName() {
      return this.offHandConfig.getName();
   }

   public List<String> getOffHandLore() {
      return this.offHandConfig.getLore();
   }

   public Material getOffHandMaterial() {
      return this.offHandConfig.getMaterial();
   }

   public int getOffHandCustomModelData() {
      return this.offHandConfig.getCustomModelData();
   }

   public String getId() {
      return this.id;
   }

   public AnimationConfig getAnimationConfig() {
      return this.animationConfig;
   }

   public ReloadConfig getReloadConfig() {
      return this.reloadConfig;
   }

   public ShootConfig getShootConfig() {
      return this.shootConfig;
   }

   public ZoomConfig getZoomConfig() {
      return this.zoomConfig;
   }

   public RangeConfig getRangeConfig() {
      return this.rangeConfig;
   }

   public AmmoConfig getAmmoConfig() {
      return this.ammoConfig;
   }

   public ShootMultiplierConfig getShootMultiplierConfig() {
      return this.shootMultiplierConfig;
   }

   public boolean isAmmoTypeValid(String ammoTypeId) {
      return this.ammoConfig.getAmmoTypes().contains(ammoTypeId);
   }

   public boolean matchesCustomModelData(int cmd) {
      return cmd == this.getCustomModelData() || this.getZoomCustomModelData() != null && cmd == this.getZoomCustomModelData();
   }

   public static class WeaponHandConfig {
      private final String name;
      private final List<String> lore;
      private final Material material;
      private final int customModelData;
      private final int equipDuration;

      public WeaponHandConfig(ConfigurationSection section) {
         this.name = this.parseColors(section.getString("name", ""));
         this.lore = this.parseLore(section.getStringList("lore"));
         this.material = Material.getMaterial(section.getString("material", "STICK").toUpperCase());
         this.customModelData = section.getInt("custom_model_data", 0);
         this.equipDuration = section.getInt("equip-duration", 20);
      }

      private List<String> parseLore(List<String> lore) {
         List<String> parsed = new ArrayList();
         Iterator var3 = lore.iterator();

         while(var3.hasNext()) {
            String line = (String)var3.next();
            parsed.add(this.parseColors(line));
         }

         return parsed;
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

      public int getEquipDuration() {
         return this.equipDuration;
      }
   }

   public static class AnimationConfig {
      private final String shoot;
      private final String reload;
      private final int reloadDuration;
      private final String zoom;
      private final int zoomDuration;
      private final String zoomExit;
      private final int zoomExitDuration;
      private final String walk;
      private final String jump;
      private final String equip;
      private final int equipDuration;

      public AnimationConfig(ConfigurationSection section) {
         if (section == null) {
            this.shoot = "";
            this.reload = "";
            this.reloadDuration = 40;
            this.zoom = "";
            this.zoomDuration = 5;
            this.zoomExit = "";
            this.zoomExitDuration = 5;
            this.walk = "";
            this.jump = "";
            this.equip = "";
            this.equipDuration = 20;
         } else {
            this.shoot = section.getString("shoot", "");
            this.reload = section.getString("reload", "");
            this.reloadDuration = section.getInt("reload-duration", 40);
            this.zoom = section.getString("zoom", "");
            this.zoomDuration = section.getInt("zoom-duration", 5);
            this.zoomExit = section.getString("zoom-exit", "");
            this.zoomExitDuration = section.getInt("zoom-exit-duration", 5);
            this.walk = section.getString("walk", "");
            this.jump = section.getString("jump", "");
            this.equip = section.getString("equip", "");
            this.equipDuration = section.getInt("equip-duration", 20);
         }
      }

      public String getShoot() {
         return this.shoot;
      }

      public String getReload() {
         return this.reload;
      }

      public int getReloadDuration() {
         return this.reloadDuration;
      }

      public String getZoom() {
         return this.zoom;
      }

      public int getZoomDuration() {
         return this.zoomDuration;
      }

      public String getZoomExit() {
         return this.zoomExit;
      }

      public int getZoomExitDuration() {
         return this.zoomExitDuration;
      }

      public String getWalk() {
         return this.walk;
      }

      public String getJump() {
         return this.jump;
      }

      public String getEquip() {
         return this.equip;
      }

      public int getEquipDuration() {
         return this.equipDuration;
      }
   }

   public static class ReloadConfig {
      private final String reloadSound;
      private final int reloadDuration;

      public ReloadConfig(ConfigurationSection section) {
         if (section == null) {
            this.reloadSound = "";
            this.reloadDuration = 40;
         } else {
            this.reloadSound = section.getString("reload-sound", "");
            this.reloadDuration = section.getInt("reload-duration", 40);
         }
      }

      public String getReloadSound() {
         return this.reloadSound;
      }

      public int getReloadDuration() {
         return this.reloadDuration;
      }
   }

   public static class ShootConfig {
      private final ShootType type;
      private final int shootDelay;
      private final int multiDelay;
      private final int multiShots;
      private final int chargeDelay;
      private final int chargeShootDelay;
      private final boolean chargeAutoShoot;
      private final int chargeSize;
      private final int chargePerTick;
      private final int chargeDelayToDecay;
      private final int chargeDecayPerTick;
      private final List<ChargeEffect> chargeEffects;
      private final boolean autoShoot;

      public ShootConfig(ConfigurationSection section) {
         ShootType initType;
         int initShootDelay;
         int initMultiDelay;
         int initMultiShots;
         int initChargeDelay;
         int initChargeShootDelay;
         boolean initChargeAutoShoot;
         int initChargeSize;
         int initChargePerTick;
         int initChargeDelayToDecay;
         int initChargeDecayPerTick;
         ArrayList initChargeEffects;
         boolean initAutoShoot;
         ShootType var10000;
         if (section == null) {
            var10000 = Weapon.ShootType;
            initType = ru.shokydo.cuttweaponry.ShootType.SOLO;
            initShootDelay = 10;
            initMultiDelay = 0;
            initMultiShots = 1;
            initChargeDelay = 40;
            initChargeShootDelay = 1;
            initChargeAutoShoot = false;
            initChargeSize = 100;
            initChargePerTick = 1;
            initChargeDelayToDecay = 20;
            initChargeDecayPerTick = 1;
            initChargeEffects = new ArrayList();
            initAutoShoot = false;
         } else {
            String typeStr = section.getString("type", "solo").toUpperCase().replace("-", "_");

            try {
               var10000 = Weapon.ShootType;
               initType = ru.shokydo.cuttweaponry.ShootType.valueOf(typeStr);
            } catch (IllegalArgumentException var20) {
               var10000 = Weapon.ShootType;
               initType = ru.shokydo.cuttweaponry.ShootType.SOLO;
            }

            initShootDelay = section.getInt("shoot-delay", 10);
            initMultiDelay = section.getInt("multi-delay", 0);
            initMultiShots = section.getInt("multi-shots", 1);
            initChargeDelay = section.getInt("charge-delay", 40);
            initChargeShootDelay = section.getInt("charge-shoot-delay", 1);
            initChargeAutoShoot = section.getBoolean("charge-auto-shoot", false);
            initChargeSize = section.getInt("charge-size", 100);
            initChargePerTick = section.getInt("charge-per-tick", 1);
            initChargeDelayToDecay = section.getInt("charge-delay-to-decay", 20);
            initChargeDecayPerTick = section.getInt("charge-decay-per-tick", 1);
            initAutoShoot = section.getBoolean("auto-shoot", false);
            initChargeEffects = new ArrayList();
            if (section.contains("charge-effect")) {
               ConfigurationSection effectsSection = section.getConfigurationSection("charge-effect");
               if (effectsSection != null) {
                  Iterator var17 = effectsSection.getKeys(false).iterator();

                  while(var17.hasNext()) {
                     String key = (String)var17.next();
                     ConfigurationSection effectSection = effectsSection.getConfigurationSection(key);
                     if (effectSection != null) {
                        initChargeEffects.add(new ChargeEffect(effectSection));
                     }
                  }
               }
            }
         }

         this.type = initType;
         this.shootDelay = initShootDelay;
         this.multiDelay = initMultiDelay;
         this.multiShots = initMultiShots;
         this.chargeDelay = initChargeDelay;
         this.chargeShootDelay = initChargeShootDelay;
         this.chargeAutoShoot = initChargeAutoShoot;
         this.chargeSize = initChargeSize;
         this.chargePerTick = initChargePerTick;
         this.chargeDelayToDecay = initChargeDelayToDecay;
         this.chargeDecayPerTick = initChargeDecayPerTick;
         this.chargeEffects = initChargeEffects;
         this.autoShoot = initAutoShoot;
      }

      public ShootType getType() {
         return this.type;
      }

      public int getShootDelay() {
         return this.shootDelay;
      }

      public int getMultiDelay() {
         return this.multiDelay;
      }

      public int getMultiShots() {
         return this.multiShots;
      }

      public int getChargeDelay() {
         return this.chargeDelay;
      }

      public int getChargeShootDelay() {
         return this.chargeShootDelay;
      }

      public boolean isChargeAutoShoot() {
         return this.chargeAutoShoot;
      }

      public int getChargeSize() {
         return this.chargeSize;
      }

      public int getChargePerTick() {
         return this.chargePerTick;
      }

      public int getChargeDelayToDecay() {
         return this.chargeDelayToDecay;
      }

      public int getChargeDecayPerTick() {
         return this.chargeDecayPerTick;
      }

      public List<ChargeEffect> getChargeEffects() {
         return this.chargeEffects;
      }

      public boolean isAutoShoot() {
         return this.autoShoot;
      }
   }

   public static class ZoomConfig {
      private final boolean enable;
      private final Integer zoomCustomModelData;
      private final int zoomEffect;
      private final boolean zoomReload;
      private final String zoomSound;

      public ZoomConfig(ConfigurationSection zoomSection, ConfigurationSection shootSection) {
         if (zoomSection == null) {
            this.enable = true;
            this.zoomCustomModelData = null;
            this.zoomEffect = 0;
            this.zoomReload = false;
            this.zoomSound = "minecraft:item.spyglass.use";
         } else {
            this.enable = zoomSection.getBoolean("enable", true);
            this.zoomCustomModelData = zoomSection.contains("zoom_custom_model_data") ? zoomSection.getInt("zoom_custom_model_data") : null;
            this.zoomEffect = zoomSection.getInt("zoom-effect", 0);
            this.zoomReload = zoomSection.getBoolean("zoom-reload", false);
            this.zoomSound = zoomSection.getString("zoom-sound", "minecraft:item.spyglass.use");
         }
      }

      public boolean isEnable() {
         return this.enable;
      }

      public Integer getZoomCustomModelData() {
         return this.zoomCustomModelData;
      }

      public int getZoomEffect() {
         return this.zoomEffect;
      }

      public boolean isZoomReload() {
         return this.zoomReload;
      }

      public String getZoomSound() {
         return this.zoomSound;
      }
   }

   public static class RangeConfig {
      private final double maxRange;
      private final List<DebuffRange> debuffRanges;

      public RangeConfig(ConfigurationSection section) {
         if (section == null) {
            this.maxRange = 192.0;
            this.debuffRanges = Collections.emptyList();
         } else {
            this.maxRange = section.getDouble("max-range", 192.0);
            this.debuffRanges = new ArrayList();
            List<Map<?, ?>> list = section.getMapList("debuff-ranges");
            if (list != null) {
               Iterator var3 = list.iterator();

               while(var3.hasNext()) {
                  Map<?, ?> entry = (Map)var3.next();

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

                     this.debuffRanges.add(new DebuffRange(range, multiplier));
                  } catch (Exception var10) {
                  }
               }
            }

         }
      }

      public double getMaxRange() {
         return this.maxRange;
      }

      public List<DebuffRange> getDebuffRanges() {
         return this.debuffRanges;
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

   public static class AmmoConfig {
      private final int maxAmmo;
      private final List<String> ammoTypes;
      private final String defaultType;

      public AmmoConfig(ConfigurationSection section) {
         if (section == null) {
            this.maxAmmo = 1;
            this.ammoTypes = Collections.singletonList("default");
            this.defaultType = "default";
         } else {
            this.maxAmmo = section.getInt("max-ammo", 1);
            this.ammoTypes = new ArrayList();
            this.defaultType = section.getString("default-type", null);

            // Support both string and list format for ammo-list
            if (section.isList("ammo-list")) {
               List<String> typesList = section.getStringList("ammo-list");
               if (typesList != null && !typesList.isEmpty()) {
                  this.ammoTypes.addAll(typesList);
               }
            } else {
               String types = section.getString("ammo-list", "default");
               if (!"false".equalsIgnoreCase(types)) {
                  String[] var3 = types.split(",");
                  int var4 = var3.length;

                  for(int var5 = 0; var5 < var4; ++var5) {
                     String type = var3[var5];
                     this.ammoTypes.add(type.trim());
                  }
               }
            }

         }
      }

      public int getMaxAmmo() {
         return this.maxAmmo;
      }

      public List<String> getAmmoTypes() {
         return this.ammoTypes;
      }

      public String getDefaultType() {
         return this.defaultType;
      }
   }

   public static class ShootMultiplierConfig {
      private final double damage;
      private final double recoil;
      private final double spread;
      private final double zoomRecoil;
      private final double zoomSpread;
      private final double walkRecoil;
      private final double walkSpread;
      private final double sneakRecoil;
      private final double sneakSpread;

      public ShootMultiplierConfig(ConfigurationSection section) {
         if (section == null) {
            this.damage = 1.0;
            this.recoil = 1.0;
            this.spread = 1.0;
            this.zoomRecoil = 1.0;
            this.zoomSpread = 1.0;
            this.walkRecoil = 1.0;
            this.walkSpread = 1.0;
            this.sneakRecoil = 1.0;
            this.sneakSpread = 1.0;
         } else {
            this.damage = section.getDouble("damage", 1.0);
            this.recoil = section.getDouble("recoil", 1.0);
            this.spread = section.getDouble("spread", 1.0);
            this.zoomRecoil = section.getDouble("zoom-recoil", 1.0);
            this.zoomSpread = section.getDouble("zoom-spread", 1.0);
            this.walkRecoil = section.getDouble("walk-recoil", 1.0);
            this.walkSpread = section.getDouble("walk-spread", 1.0);
            this.sneakRecoil = section.getDouble("sneak-recoil", 1.0);
            this.sneakSpread = section.getDouble("sneak-spread", 1.0);
         }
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

      public double getZoomRecoil() {
         return this.zoomRecoil;
      }

      public double getZoomSpread() {
         return this.zoomSpread;
      }

      public double getWalkRecoil() {
         return this.walkRecoil;
      }

      public double getWalkSpread() {
         return this.walkSpread;
      }

      public double getSneakRecoil() {
         return this.sneakRecoil;
      }

      public double getSneakSpread() {
         return this.sneakSpread;
      }
   }

   public static class ChargeEffect {
      private final int minCharge;
      private final int maxCharge;
      private final String particle;
      private final List<String> colors;
      private final float size;
      private final int duration;
      private final int amount;
      private final double length;
      private final Vector offset;
      private final boolean onCenter;

      public ChargeEffect(ConfigurationSection section) {
         this.minCharge = section.getInt("min-charge", 0);
         this.maxCharge = section.getInt("max-charge", 100);
         this.particle = section.getString("particle", "smoke");
         this.colors = this.parseColors(section.getString("color", "FFFFFF"));
         this.size = (float)section.getDouble("size", 1.0);
         this.duration = section.getInt("duration", 1);
         this.amount = section.getInt("amount", 100);
         this.length = section.getDouble("long", 0.0);
         this.offset = this.parseVector(section.getString("offset", "0,0,0"));
         this.onCenter = section.getBoolean("on-center", false);
      }

      private List<String> parseColors(String input) {
         List<String> colors = new ArrayList();
         String[] var3 = input.split(",");
         int var4 = var3.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            String color = var3[var5];
            colors.add(color.trim());
         }

         return colors;
      }

      private Vector parseVector(String input) {
         String[] parts = input.split(",");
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

      public int getMinCharge() {
         return this.minCharge;
      }

      public int getMaxCharge() {
         return this.maxCharge;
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

      public double getLength() {
         return this.length;
      }

      public Vector getOffset() {
         return this.offset;
      }

      public boolean isOnCenter() {
         return this.onCenter;
      }
   }
}
