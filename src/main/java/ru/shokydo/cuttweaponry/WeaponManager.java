package ru.shokydo.cuttweaponry;

import java.io.File;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public class WeaponManager {
   private final CuttWeaponry plugin;
   private final Map<String, Weapon> weapons = new HashMap();
   private final Map<String, AmmoType> ammoTypes = new HashMap();
   private final Map<String, ReloadAnimation> reloadAnimations = new HashMap();
   private final Map<String, ShootAnimation> shootAnimations = new HashMap();
   private final Map<String, WalkAnimation> walkAnimations = new HashMap();
   private final Map<String, EquipAnimation> equipAnimations = new HashMap();
   private final Map<String, ZoomAnimation> zoomAnimations = new HashMap();

   public WeaponManager(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   public void loadWeapons() {
      this.weapons.clear();
      this.ammoTypes.clear();
      this.reloadAnimations.clear();
      this.shootAnimations.clear();
      this.walkAnimations.clear();
      this.equipAnimations.clear();
      this.zoomAnimations.clear();
      this.loadReloadAnimations();
      this.loadShootAnimations();
      this.loadWalkAnimations();
      this.loadEquipAnimations();
      this.loadZoomAnimations();
      this.loadGuns();
      this.loadAmmo();
      Logger var10000 = this.plugin.getLogger();
      int var10001 = this.weapons.size();
      var10000.info("Loaded " + var10001 + " weapons, " + this.ammoTypes.size() + " ammo types and " + (this.reloadAnimations.size() + this.shootAnimations.size() + this.walkAnimations.size() + this.equipAnimations.size() + this.zoomAnimations.size()) + " animations");
   }

   private void loadReloadAnimations() {
      File animsFolder = new File(this.plugin.getDataFolder(), "animations/reload");
      if (!animsFolder.exists()) {
         animsFolder.mkdirs();
         this.plugin.getLogger().info("Created animations/reload folder");
      }

      File[] files = animsFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      if (files != null) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null) {
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.reloadAnimations.put(key, new ReloadAnimation(key, sec));
                  }
               }
            }
         }

      }
   }

   private void loadShootAnimations() {
      File animsFolder = new File(this.plugin.getDataFolder(), "animations/shoot");
      if (!animsFolder.exists()) {
         animsFolder.mkdirs();
         this.plugin.getLogger().info("Created animations/shoot folder");
      }

      File[] files = animsFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      if (files != null) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null) {
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.shootAnimations.put(key, new ShootAnimation(key, sec));
                  }
               }
            }
         }

      }
   }

   private void loadWalkAnimations() {
      File animsFolder = new File(this.plugin.getDataFolder(), "animations/walk");
      if (!animsFolder.exists()) {
         animsFolder.mkdirs();
         this.plugin.getLogger().info("Created animations/walk folder");
      }

      this.plugin.getLogger().info("Loading walk animations from: " + animsFolder.getAbsolutePath());
      File[] files = animsFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      this.plugin.getLogger().info("Found " + (files != null ? files.length : 0) + " walk animation files");
      
      if (files != null) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null) {
               this.plugin.getLogger().info("Loading walk animation file: " + file.getName());
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.walkAnimations.put(key, new WalkAnimation(key, sec));
                     this.plugin.getLogger().fine("Loaded walk animation: " + key);
                  }
               }
            }
         }

      }
   }

   private void loadEquipAnimations() {
      File animsFolder = new File(this.plugin.getDataFolder(), "animations/equip");
      if (!animsFolder.exists()) {
         animsFolder.mkdirs();
         this.plugin.getLogger().info("Created animations/equip folder");
      }

      File[] files = animsFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      if (files != null) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null) {
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.equipAnimations.put(key, new EquipAnimation(key, sec));
                  }
               }
            }
         }

      }
   }

   private void loadZoomAnimations() {
      File animsFolder = new File(this.plugin.getDataFolder(), "animations/zoom");
      if (!animsFolder.exists()) {
         animsFolder.mkdirs();
         this.plugin.getLogger().info("Created animations/zoom folder");
      }

      this.plugin.getLogger().info("Loading zoom animations from: " + animsFolder.getAbsolutePath());
      File[] files = animsFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      this.plugin.getLogger().info("Found " + (files != null ? files.length : 0) + " zoom animation files");
      
      if (files != null) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null) {
               this.plugin.getLogger().info("Loading zoom animation file: " + file.getName());
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.zoomAnimations.put(key, new ZoomAnimation(key, sec));
                     this.plugin.getLogger().fine("Loaded zoom animation: " + key);
                  }
               }
            }
         }

      }

      // Load zoom-exit animations from separate folder
      File zoomExitFolder = new File(this.plugin.getDataFolder(), "animations/zoom_exit");
      if (!zoomExitFolder.exists()) {
         zoomExitFolder.mkdirs();
         this.plugin.getLogger().info("Created animations/zoom_exit folder");
      }

      this.plugin.getLogger().info("Loading zoom-exit animations from: " + zoomExitFolder.getAbsolutePath());
      File[] zoomExitFiles = zoomExitFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      this.plugin.getLogger().info("Found " + (zoomExitFiles != null ? zoomExitFiles.length : 0) + " zoom-exit animation files");
      
      if (zoomExitFiles != null) {
         File[] var3 = zoomExitFiles;
         int var4 = zoomExitFiles.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null) {
               this.plugin.getLogger().info("Loading zoom-exit animation file: " + file.getName());
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.zoomAnimations.put(key, new ZoomAnimation(key, sec));
                     this.plugin.getLogger().fine("Loaded zoom-exit animation: " + key);
                  }
               }
            }
         }

      }
   }

   private void loadGuns() {
      File gunsFolder = new File(this.plugin.getDataFolder(), "guns");
      if (!gunsFolder.exists()) {
         gunsFolder.mkdirs();
         this.plugin.getLogger().info("Created guns folder");
      }

      File[] files = gunsFolder.listFiles();
      if (files != null) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            if (file != null && file.getName().endsWith(".yml")) {
               YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
               Iterator var8 = cfg.getKeys(false).iterator();

               while(var8.hasNext()) {
                  String key = (String)var8.next();
                  ConfigurationSection sec = cfg.getConfigurationSection(key);
                  if (sec != null) {
                     this.weapons.put(key, new Weapon(key, sec));
                  }
               }
            }
         }

      }
   }

   private void loadAmmo() {
      File ammoFolder = new File(this.plugin.getDataFolder(), "ammo");
      if (!ammoFolder.exists()) {
         ammoFolder.mkdirs();
         this.plugin.getLogger().info("Created ammo folder");
      }

      File[] files = ammoFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      if (files != null && files.length != 0) {
         File[] var3 = files;
         int var4 = files.length;

         for(int var5 = 0; var5 < var4; ++var5) {
            File file = var3[var5];
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            Iterator var8 = cfg.getKeys(false).iterator();

            while(var8.hasNext()) {
               String key = (String)var8.next();
               ConfigurationSection sec = cfg.getConfigurationSection(key);
               if (sec != null) {
                  AmmoType ammo = new AmmoType(sec);
                  this.ammoTypes.put(key, ammo);
                  this.plugin.getLogger().info("Loaded ammo type: " + key);
               }
            }
         }

      } else {
         this.plugin.getLogger().info("No ammo files found");
      }
   }

   public void logLoadedItems() {
      String version = this.plugin.getDescription().getVersion();
      String lang = this.plugin.getLangManager().getCurrentLang();
      String langDisplay = "ru_RU".equals(lang) ? "Русский" : "English";
      
      // Header
      this.plugin.getLogger().info("=================");
      this.plugin.getLogger().info("CuttWeaponry - ENABLE");
      this.plugin.getLogger().info("Language : " + langDisplay);
      this.plugin.getLogger().info("=================");
      
      // Guns, Ammo, Modifiers counts
      this.plugin.getLogger().info("Guns : " + this.weapons.size());
      this.plugin.getLogger().info("Ammo : " + this.ammoTypes.size());
      
      // Count modifiers from ModifierManager
      int modifierCount = this.plugin.getModifierManager().getModifiers().size();
      this.plugin.getLogger().info("Modifiers : " + modifierCount);
      
      // Count gun-modifier variations (visual presets)
      int gunModifierVars = this.plugin.getModifierManager().getGunModifierConfigs().size();
      this.plugin.getLogger().info("Guns-Modifiers-variables : " + gunModifierVars);
      
      this.plugin.getLogger().info("=================");
      
      // Animation counts
      this.plugin.getLogger().info("Equip : " + this.equipAnimations.size());
      this.plugin.getLogger().info("Reload : " + this.reloadAnimations.size());
      this.plugin.getLogger().info("Shoot : " + this.shootAnimations.size());
      this.plugin.getLogger().info("Zoom : " + this.zoomAnimations.size());
      
      // Count zoom-exit animations separately
      int zoomExitCount = 0;
      for (String key : this.zoomAnimations.keySet()) {
         if (key.endsWith("_zoom_exit")) {
            zoomExitCount++;
         }
      }
      this.plugin.getLogger().info("Zoom-exit : " + zoomExitCount);
      
      this.plugin.getLogger().info("Walk : " + this.walkAnimations.size());
      this.plugin.getLogger().info("=================");
      
      // Debug mode status
      this.plugin.getLogger().info("DEBUG : " + (this.plugin.isDebugMode() ? "TRUE" : "false"));
      this.plugin.getLogger().info("=================");
   }

   public Weapon getWeapon(String id) {
      return (Weapon)this.weapons.get(id);
   }

   public AmmoType getAmmoType(String id) {
      return (AmmoType)this.ammoTypes.get(id);
   }

   public ReloadAnimation getReloadAnimation(String id) {
      return (ReloadAnimation)this.reloadAnimations.get(id);
   }

   public ShootAnimation getShootAnimation(String id) {
      return (ShootAnimation)this.shootAnimations.get(id);
   }

   public WalkAnimation getWalkAnimation(String id) {
      return (WalkAnimation)this.walkAnimations.get(id);
   }

   public EquipAnimation getEquipAnimation(String id) {
      return (EquipAnimation)this.equipAnimations.get(id);
   }

   public ZoomAnimation getZoomAnimation(String id) {
      ZoomAnimation anim = (ZoomAnimation)this.zoomAnimations.get(id);
      if (anim == null) {
         this.plugin.getLogger().warning("ZoomAnimation '" + id + "' not found in loaded animations: " + this.zoomAnimations.keySet());
      }
      return anim;
   }

   public Map<String, Weapon> getWeapons() {
      return this.weapons;
   }

   public Map<String, AmmoType> getAmmoTypes() {
      return this.ammoTypes;
   }

   public Map<String, ReloadAnimation> getReloadAnimations() {
      return this.reloadAnimations;
   }

   public Map<String, ShootAnimation> getShootAnimations() {
      return this.shootAnimations;
   }

   public Map<String, WalkAnimation> getWalkAnimations() {
      return this.walkAnimations;
   }

   public Map<String, EquipAnimation> getEquipAnimations() {
      return this.equipAnimations;
   }

   public Map<String, ZoomAnimation> getZoomAnimations() {
      return this.zoomAnimations;
   }
}
