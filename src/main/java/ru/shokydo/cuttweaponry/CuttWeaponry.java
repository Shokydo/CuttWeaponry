package ru.shokydo.cuttweaponry;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import ru.shokydo.cuttweaponry.placeholder.CuttWeaponryExpansion;

public class CuttWeaponry extends JavaPlugin {
   final Map<UUID, PlayerWeaponData> playerData = new HashMap();
   private PlayerDataManager playerDataManager;
   private WeaponManager weaponManager;
   private ProtectionHandler protectionHandler;
   private LangManager langManager;
   private ModifierManager modifierManager;
   private ShootHandler shootHandler;
   private MovementListener movementListener;
   private CrossbowAnimationHandler crossbowAnimationHandler;
   private HitboxConfig hitboxConfig;
   private DamageConfig damageConfig;
   private String emptyPlaceholder;
   private boolean debugMode;
   private AmmoMenuManager ammoMenuManager;
   private EquipAnimationHandler equipAnimationHandler;

   public CuttWeaponry() {
   }

   public void onEnable() {
      this.createRequiredFolders();
      this.copyExampleConfigs();
      this.copyDefaultConfig();
      this.reloadConfig();
      this.reloadConfigValues();
      this.langManager = new LangManager(this);
      this.weaponManager = new WeaponManager(this);
      this.weaponManager.loadWeapons();
      this.modifierManager = new ModifierManager(this);
      this.ammoMenuManager = new AmmoMenuManager(this);
      this.ammoMenuManager.loadMenus();
      this.equipAnimationHandler = new EquipAnimationHandler(this);
      this.shootHandler = new ShootHandler(this);
      this.movementListener = new MovementListener(this);
      this.crossbowAnimationHandler = new CrossbowAnimationHandler(this);
      this.playerDataManager = new PlayerDataManager(this);
      this.protectionHandler = new ProtectionHandler(this);
      this.getServer().getPluginManager().registerEvents(new InteractionListener(this), this);
      this.getServer().getPluginManager().registerEvents(this.protectionHandler, this);
      this.getServer().getPluginManager().registerEvents(new WeaponUpdateHandler(this), this);
      this.getServer().getPluginManager().registerEvents(new ModifierMenuListener(this), this);
      this.getServer().getPluginManager().registerEvents(new AmmoSwapMenuListener(this), this);
      new KeyBindManager(this);
      this.getCommand("cwp").setExecutor(new CwpCommand(this));
      this.registerPlaceholders();
      this.weaponManager.logLoadedItems();
      this.getLogger().info("Language set to: " + this.langManager.getCurrentLang());
      if (this.debugMode) {
         this.getLogger().info("CuttWeaponry debug mode is ENABLED");
      }

   }

   private void registerPlaceholders() {
      if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
         CuttWeaponryExpansion expansion = new CuttWeaponryExpansion(this, this.emptyPlaceholder);

         try {
            Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            PlaceholderAPI.unregisterExpansion(expansion);
         } catch (Exception var3) {
         }

         boolean registered = expansion.register();
         if (registered) {
            this.getLogger().info("Registered CuttWeaponry placeholders with PlaceholderAPI");
         } else {
            this.getLogger().warning("Failed to register CuttWeaponry placeholders with PlaceholderAPI");
         }
      } else {
         this.getLogger().info("PlaceholderAPI not found. CuttWeaponry placeholders will not be available.");
      }

   }

   private void createRequiredFolders() {
      File dataFolder = this.getDataFolder();
      (new File(dataFolder, "guns")).mkdirs();
      (new File(dataFolder, "ammo")).mkdirs();
      (new File(dataFolder, "animations/reload")).mkdirs();
      (new File(dataFolder, "animations/shoot")).mkdirs();
      (new File(dataFolder, "animations/walk")).mkdirs();
      (new File(dataFolder, "animations/zoom")).mkdirs();
      (new File(dataFolder, "animations/equip")).mkdirs();
      (new File(dataFolder, "lang")).mkdirs();
      (new File(dataFolder, "modifiers")).mkdirs();
      (new File(dataFolder, "modifiers/modifiers_guns")).mkdirs();
   }

   private void copyExampleConfigs() {
      File dataFolder = this.getDataFolder();
      File gunsFolder = new File(dataFolder, "guns");
      if (gunsFolder.exists() && gunsFolder.list().length == 0) {
         this.copyResource("guns/ak47.yml", new File(gunsFolder, "ak47.yml"));
         this.copyResource("guns/m16.yml", new File(gunsFolder, "m16.yml"));
         this.copyResource("guns/shotgun.yml", new File(gunsFolder, "shotgun.yml"));
         this.copyResource("guns/sniper.yml", new File(gunsFolder, "sniper.yml"));
         this.copyResource("guns/charge_rifle_solo.yml", new File(gunsFolder, "charge_rifle_solo.yml"));
         this.copyResource("guns/charge_rifle_auto.yml", new File(gunsFolder, "charge_rifle_auto.yml"));
         this.copyResource("guns/charge_shotgun.yml", new File(gunsFolder, "charge_shotgun.yml"));
         this.copyResource("guns/dual_pistol.yml", new File(gunsFolder, "dual_pistol.yml"));
      }

      File ammoFolder = new File(dataFolder, "ammo");
      if (ammoFolder.exists() && ammoFolder.list().length == 0) {
         this.copyResource("ammo/ammo_762.yml", new File(ammoFolder, "ammo_762.yml"));
         this.copyResource("ammo/ammo_762_red_trace.yml", new File(ammoFolder, "ammo_762_red_trace.yml"));
         this.copyResource("ammo/ammo_762_green_trace.yml", new File(ammoFolder, "ammo_762_green_trace.yml"));
         this.copyResource("ammo/ammo_556.yml", new File(ammoFolder, "ammo_556.yml"));
         this.copyResource("ammo/ammo_shotgun.yml", new File(ammoFolder, "ammo_shotgun.yml"));
         this.copyResource("ammo/ammo_sniper.yml", new File(ammoFolder, "ammo_sniper.yml"));
         this.copyResource("ammo/ammo_charge.yml", new File(ammoFolder, "ammo_charge.yml"));
      }

      File reloadFolder = new File(dataFolder, "animations/reload");
      if (reloadFolder.exists() && reloadFolder.list().length == 0) {
         this.copyResource("animations/reload/ak47_reload.yml", new File(reloadFolder, "ak47_reload.yml"));
         this.copyResource("animations/reload/m16_reload.yml", new File(reloadFolder, "m16_reload.yml"));
         this.copyResource("animations/reload/shotgun_reload.yml", new File(reloadFolder, "shotgun_reload.yml"));
         this.copyResource("animations/reload/sniper_reload.yml", new File(reloadFolder, "sniper_reload.yml"));
         this.copyResource("animations/reload/charge_reload.yml", new File(reloadFolder, "charge_reload.yml"));
         this.copyResource("animations/reload/dual_pistols_reload.yml", new File(reloadFolder, "dual_pistols_reload.yml"));
      }

      File shootFolder = new File(dataFolder, "animations/shoot");
      if (shootFolder.exists() && shootFolder.list().length == 0) {
         this.copyResource("animations/shoot/ak47_shoot.yml", new File(shootFolder, "ak47_shoot.yml"));
         this.copyResource("animations/shoot/m16_shoot.yml", new File(shootFolder, "m16_shoot.yml"));
         this.copyResource("animations/shoot/shotgun_shoot.yml", new File(shootFolder, "shotgun_shoot.yml"));
         this.copyResource("animations/shoot/sniper_shoot.yml", new File(shootFolder, "sniper_shoot.yml"));
         this.copyResource("animations/shoot/charge_shoot.yml", new File(shootFolder, "charge_shoot.yml"));
         this.copyResource("animations/shoot/dual_pistols_shoot.yml", new File(shootFolder, "dual_pistols_shoot.yml"));
      }

      File walkFolder = new File(dataFolder, "animations/walk");
      if (walkFolder.exists() && walkFolder.list().length == 0) {
         this.copyResource("animations/walk/ak47_walk.yml", new File(walkFolder, "ak47_walk.yml"));
         this.copyResource("animations/walk/m16_walk.yml", new File(walkFolder, "m16_walk.yml"));
         this.copyResource("animations/walk/shotgun_walk.yml", new File(walkFolder, "shotgun_walk.yml"));
         this.copyResource("animations/walk/sniper_walk.yml", new File(walkFolder, "sniper_walk.yml"));
         this.copyResource("animations/walk/charge_walk.yml", new File(walkFolder, "charge_walk.yml"));
         this.copyResource("animations/walk/dual_pistols_walk.yml", new File(walkFolder, "dual_pistols_walk.yml"));
      }

      File zoomFolder = new File(dataFolder, "animations/zoom");
      if (!zoomFolder.exists()) {
         zoomFolder.mkdirs();
      }

      if (zoomFolder.exists() && zoomFolder.list().length == 0) {
         this.copyResource("animations/zoom/ak47_zoom.yml", new File(zoomFolder, "ak47_zoom.yml"));
         this.copyResource("animations/zoom/m16_zoom.yml", new File(zoomFolder, "m16_zoom.yml"));
         this.copyResource("animations/zoom/shotgun_zoom.yml", new File(zoomFolder, "shotgun_zoom.yml"));
         this.copyResource("animations/zoom/sniper_zoom.yml", new File(zoomFolder, "sniper_zoom.yml"));
         this.copyResource("animations/zoom/charge_zoom.yml", new File(zoomFolder, "charge_zoom.yml"));
         this.copyResource("animations/zoom/dual_pistols_zoom.yml", new File(zoomFolder, "dual_pistols_zoom.yml"));
      }

      // Copy zoom-exit animations to separate folder (always check if missing)
      File zoomExitFolder = new File(dataFolder, "animations/zoom_exit");
      if (!zoomExitFolder.exists()) {
         zoomExitFolder.mkdirs();
      }

      this.copyResourceIfMissing("animations/zoom_exit/ak47_zoom_exit.yml", new File(zoomExitFolder, "ak47_zoom_exit.yml"));
      this.copyResourceIfMissing("animations/zoom_exit/m16_zoom_exit.yml", new File(zoomExitFolder, "m16_zoom_exit.yml"));
      this.copyResourceIfMissing("animations/zoom_exit/shotgun_zoom_exit.yml", new File(zoomExitFolder, "shotgun_zoom_exit.yml"));
      this.copyResourceIfMissing("animations/zoom_exit/sniper_zoom_exit.yml", new File(zoomExitFolder, "sniper_zoom_exit.yml"));
      this.copyResourceIfMissing("animations/zoom_exit/charge_zoom_exit.yml", new File(zoomExitFolder, "charge_zoom_exit.yml"));
      this.copyResourceIfMissing("animations/zoom_exit/dual_pistols_zoom_exit.yml", new File(zoomExitFolder, "dual_pistols_zoom_exit.yml"));

      File modifiersFolder = new File(dataFolder, "modifiers");
      if (!modifiersFolder.exists()) {
         modifiersFolder.mkdirs();
      }

      // Copy modifier example files
      String[] modifierFiles = new String[]{
         "scope_red_dot.yml",
         "silencer.yml",
         "scope_high_power.yml",
         "ak47_red_dot.yml",
         "ak47_extended_mag.yml",
         "ak47_compensator.yml"
      };
      
      String[] modVar6 = modifierFiles;
      int modVar7 = modifierFiles.length;

      for(int modVar8 = 0; modVar8 < modVar7; ++modVar8) {
         String modifierFile = modVar6[modVar8];
         File target = new File(modifiersFolder, modifierFile);
         if (!target.exists()) {
            this.copyResource("modifiers/" + modifierFile, target);
            this.getLogger().info("Copied modifier: " + modifierFile);
         }
      }

      File modifiersExamplesFile = new File(modifiersFolder, "modifiers_examples.yml");
      if (!modifiersExamplesFile.exists()) {
         this.copyResource("modifiers/modifiers_examples.yml", modifiersExamplesFile);
      }

      File equipFolder = new File(dataFolder, "animations/equip");
      if (equipFolder.exists() && equipFolder.list().length == 0) {
         this.copyResource("animations/equip/ak47_equip.yml", new File(equipFolder, "ak47_equip.yml"));
      }

      File modifiersGunsFolder = new File(dataFolder, "modifiers/modifiers_guns");
      if (!modifiersGunsFolder.exists()) {
         modifiersGunsFolder.mkdirs();
      }

      File modifiersGunsExampleFile = new File(modifiersGunsFolder, "example.yml");
      if (!modifiersGunsExampleFile.exists()) {
         this.copyResource("modifiers/modifiers_guns/example.yml", modifiersGunsExampleFile);
      }

      File menusFolder = new File(dataFolder, "modifiers/menus");
      if (!menusFolder.exists()) {
         menusFolder.mkdirs();
      }

      // Copy all modifier menu files from resources
      String[] menuFiles = new String[]{"ak47.yml", "m16.yml", "sniper.yml", "shotgun.yml", "dual_pistol.yml", "charge_rifle_auto.yml", "charge_rifle_solo.yml", "charge_shotgun.yml"};
      String[] var6 = menuFiles;
      int var7 = menuFiles.length;

      for(int var8 = 0; var8 < var7; ++var8) {
         String menuFile = var6[var8];
         File target = new File(menusFolder, menuFile);
         if (!target.exists()) {
            this.copyResource("modifiers/menus/" + menuFile, target);
         }
      }

      File ammoMenusFolder = new File(dataFolder, "ammo/menus");
      if (!ammoMenusFolder.exists()) {
         ammoMenusFolder.mkdirs();
         this.getLogger().info("Created ammo/menus folder");
         this.copyResource("ammo/menus/ak47.yml", new File(ammoMenusFolder, "ak47.yml"));
      }

   }

   private void copyDefaultConfig() {
      File configFile = new File(this.getDataFolder(), "config.yml");
      if (!configFile.exists()) {
         try {
            InputStream in = this.getClass().getClassLoader().getResourceAsStream("config.yml");
            if (in != null) {
               Files.copy(in, configFile.toPath(), new CopyOption[]{StandardCopyOption.REPLACE_EXISTING});
               this.getLogger().info("Copied default config.yml with all comments");
            }
         } catch (IOException var3) {
            this.getLogger().log(Level.WARNING, "Failed to copy config.yml", var3);
         }
      }

   }

   private void copyResource(String resourcePath, File target) {
      try {
         this.getLogger().info("Attempting to copy: " + resourcePath + " -> " + target.getAbsolutePath());
         this.getLogger().info("Resource exists in jar: " + (this.getResource(resourcePath) != null));
         this.getLogger().info("Target exists: " + target.exists());
         
         InputStream in = this.getResource(resourcePath);

         label54: {
            try {
               if (in == null) {
                  this.getLogger().warning("Resource not found: " + resourcePath);
                  break label54;
               }

               Files.copy(in, target.toPath(), new CopyOption[]{StandardCopyOption.REPLACE_EXISTING});
               this.getLogger().info("Copied example config: " + target.getName());
            } catch (Throwable var7) {
               if (in != null) {
                  try {
                     in.close();
                  } catch (Throwable var6) {
                     var7.addSuppressed(var6);
                  }
               }

               throw var7;
            }

            if (in != null) {
               in.close();
            }

            return;
         }

         if (in != null) {
            in.close();
         }

      } catch (IOException var8) {
         this.getLogger().log(Level.WARNING, "Failed to copy resource: " + resourcePath, var8);
      }
   }

   private void copyResourceIfMissing(String resourcePath, File target) {
      if (target.exists()) {
         this.getLogger().info("Resource already exists, skipping: " + target.getName());
         return;
      }

      this.getLogger().info("Copying missing resource: " + resourcePath);
      this.copyResource(resourcePath, target);
   }

   public void onDisable() {
      if (this.playerDataManager != null) {
         this.playerDataManager.saveAll();
      }

      if (this.crossbowAnimationHandler != null) {
         this.crossbowAnimationHandler.cleanup();
      }

   }

   private void reloadConfigValues() {
      this.emptyPlaceholder = this.getConfig().getString("empty-placeholder", "---");
      this.debugMode = this.getConfig().getBoolean("debug", false);
      this.hitboxConfig = new HitboxConfig(this.getConfig().getConfigurationSection("hitbox"));
      this.damageConfig = new DamageConfig(this.getConfig().getConfigurationSection("damage"));
   }

   public PlayerDataManager getPlayerDataManager() {
      return this.playerDataManager;
   }

   public WeaponManager getWeaponManager() {
      return this.weaponManager;
   }

   public LangManager getLangManager() {
      return this.langManager;
   }

   public String getEmptyPlaceholder() {
      return this.emptyPlaceholder;
   }

   public boolean isDebugMode() {
      return this.debugMode;
   }

   public HitboxConfig getHitboxConfig() {
      return this.hitboxConfig;
   }

   public DamageConfig getDamageConfig() {
      return this.damageConfig;
   }

   public void debug(String message) {
      if (this.debugMode) {
         this.getLogger().info("[DEBUG] " + message);
      }

   }

   public void reloadAll() {
      this.reloadConfig();
      this.reloadConfigValues();
      this.langManager.reload();
      this.weaponManager.loadWeapons();
      this.weaponManager.logLoadedItems();
      this.registerPlaceholders();
   }

   public ShootHandler getShootHandler() {
      return this.shootHandler;
   }

   public MovementListener getMovementListener() {
      return this.movementListener;
   }

   public CrossbowAnimationHandler getCrossbowAnimationHandler() {
      return this.crossbowAnimationHandler;
   }

   public ModifierManager getModifierManager() {
      return this.modifierManager;
   }

   public AmmoMenuManager getAmmoMenuManager() {
      return this.ammoMenuManager;
   }

   public AmmoSwapMenu.AmmoMenuConfig getAmmoMenuConfig(String gunId) {
      return this.ammoMenuManager != null ? this.ammoMenuManager.getMenuConfig(gunId) : null;
   }

   public EquipAnimationHandler getEquipAnimationHandler() {
      return this.equipAnimationHandler;
   }
}
