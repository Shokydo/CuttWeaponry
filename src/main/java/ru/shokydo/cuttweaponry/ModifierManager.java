package ru.shokydo.cuttweaponry;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public class ModifierManager {
   private final CuttWeaponry plugin;
   private final Map<String, Modifier> modifiers = new HashMap();
   private final Map<String, GunModifierConfig> gunModifierConfigs = new HashMap();

   public ModifierManager(CuttWeaponry plugin) {
      this.plugin = plugin;
      this.loadModifiers();
      this.loadGunModifierConfigs();
   }
   
   public Map<String, GunModifierConfig> getGunModifierConfigs() {
      return this.gunModifierConfigs;
   }

   private void loadModifiers() {
      this.modifiers.clear();
      File modifiersFolder = new File(this.plugin.getDataFolder(), "modifiers");
      if (!modifiersFolder.exists()) {
         modifiersFolder.mkdirs();
         this.plugin.debug("Created modifiers folder");
      }

      // Load modifiers only from the root modifiers folder (not subfolders)
      this.loadModifiersFromRootFolder(modifiersFolder);
      this.plugin.debug("Loaded " + this.modifiers.size() + " modifiers");
      if (this.modifiers.isEmpty()) {
         this.plugin.debug("No modifiers loaded! Check if modifier files exist in modifiers folder");
      }

   }

   private void loadModifiersFromRootFolder(File folder) {
      File[] var2 = folder.listFiles();
      int var3 = var2.length;

      for(int var4 = 0; var4 < var3; ++var4) {
         File file = var2[var4];
         // Only load .yml files from the root folder (skip directories)
         if (!file.isDirectory() && file.getName().endsWith(".yml")) {
            // Skip the examples file as it's just documentation
            if (file.getName().equals("modifiers_examples.yml")) {
               this.plugin.debug("Skipping modifiers_examples.yml (documentation only)");
               continue;
            }

            FileConfiguration config = YamlConfiguration.loadConfiguration(file);
            Iterator var7 = config.getKeys(false).iterator();

            while(var7.hasNext()) {
               String key = (String)var7.next();
               ConfigurationSection section = config.getConfigurationSection(key);
               if (section != null) {
                  Modifier modifier = new Modifier(key, section);
                  this.modifiers.put(key, modifier);
                  this.plugin.debug("Loaded modifier: " + key);
               }
            }
         }
      }

   }

   private void loadGunModifierConfigs() {
      this.gunModifierConfigs.clear();
      File gunsFolder = new File(this.plugin.getDataFolder(), "modifiers/modifiers_guns");
      if (!gunsFolder.exists()) {
         gunsFolder.mkdirs();
      }

      File[] var2 = gunsFolder.listFiles((dir, name) -> {
         return name.endsWith(".yml");
      });
      int var3 = var2.length;

      for(int var4 = 0; var4 < var3; ++var4) {
         File file = var2[var4];
         FileConfiguration config = YamlConfiguration.loadConfiguration(file);
         Iterator var7 = config.getKeys(false).iterator();

         while(var7.hasNext()) {
            String key = (String)var7.next();
            ConfigurationSection section = config.getConfigurationSection(key);
            if (section != null) {
               GunModifierConfig gunConfig = new GunModifierConfig(key, section);
               this.gunModifierConfigs.put(key, gunConfig);
               this.plugin.debug("Loaded gun modifier config: " + key);
            }
         }
      }

   }

   public Modifier getModifier(String id) {
      return (Modifier)this.modifiers.get(id);
   }

   public Map<String, Modifier> getModifiers() {
      return this.modifiers;
   }

   public GunModifierConfig getGunModifierConfig(String gunId) {
      String configKey = gunId + "_modifiers";
      return (GunModifierConfig)this.gunModifierConfigs.get(configKey);
   }

   public GunModifierConfig getActivePreset(String gunId, Map<String, String> currentModifiers) {
      GunModifierConfig bestMatch = null;
      int bestMatchScore = -1;
      Iterator var5 = this.gunModifierConfigs.values().iterator();

      while(var5.hasNext()) {
         GunModifierConfig config = (GunModifierConfig)var5.next();
         if (!config.getParentGunId().equals(gunId)) {
            continue;
         }

         // Calculate match score for this preset
         int matchScore = 0;
         boolean hasMismatch = false;
         Iterator var9 = config.getModifiers().entrySet().iterator();

         while(var9.hasNext()) {
            Map.Entry<String, String> entry = (Map.Entry)var9.next();
            String modifierClass = (String)entry.getKey();
            String requiredModifierId = (String)entry.getValue();
            String currentModifier = (String)currentModifiers.get(modifierClass);
            
            // Empty string "" means this slot MUST be empty
            if (requiredModifierId != null && requiredModifierId.isEmpty()) {
               if (currentModifier == null || currentModifier.isEmpty()) {
                  // Slot is correctly empty - positive match
                  matchScore++;
                  this.plugin.debug("Preset '" + config.getId() + "': slot " + modifierClass + " is correctly empty (+1)");
               } else {
                  // Slot should be empty but has modifier - mismatch
                  hasMismatch = true;
                  this.plugin.debug("Preset '" + config.getId() + "': slot " + modifierClass + " should be empty but has " + currentModifier + " (mismatch)");
                  break;
               }
            } 
            // Non-empty required modifier
            else if (requiredModifierId != null && !requiredModifierId.isEmpty()) {
               if (requiredModifierId.equals(currentModifier)) {
                  // Required modifier is installed - positive match
                  matchScore++;
                  this.plugin.debug("Preset '" + config.getId() + "': slot " + modifierClass + " has required modifier " + requiredModifierId + " (+1)");
               } else {
                  // Required modifier is not installed - mismatch
                  hasMismatch = true;
                  this.plugin.debug("Preset '" + config.getId() + "': slot " + modifierClass + " requires " + requiredModifierId + " but has " + currentModifier + " (mismatch)");
                  break;
               }
            }
            // If requiredModifierId is null, skip this slot
         }

         if (!hasMismatch && matchScore > bestMatchScore) {
            bestMatch = config;
            bestMatchScore = matchScore;
            this.plugin.debug("Preset '" + config.getId() + "' is new best match with score " + matchScore);
         }
      }

      if (bestMatch != null) {
         this.plugin.debug("Best matching preset: '" + bestMatch.getId() + "' with score " + bestMatchScore);
      } else {
         this.plugin.debug("No matching preset found");
      }

      return bestMatch;
   }

   public void applyVisualPreset(Player player, String gunId, Map<String, String> currentModifiers) {
      ItemStack weapon = player.getInventory().getItemInMainHand();
      if (weapon != null && weapon.hasItemMeta()) {
         NamespacedKey gunIdKey = new NamespacedKey(this.plugin, "gun_id");
         String currentGunId = (String)weapon.getItemMeta().getPersistentDataContainer().get(gunIdKey, PersistentDataType.STRING);
         if (gunId.equals(currentGunId)) {
            GunModifierConfig preset = this.getActivePreset(gunId, currentModifiers);
            ItemMeta meta = weapon.getItemMeta();
            NamespacedKey presetKey = new NamespacedKey(this.plugin, "visual_preset");
            if (preset != null) {
               // Get base weapon for fallback
               Weapon weaponObj = this.plugin.getWeaponManager().getWeapon(gunId);
               
               // Apply preset name or weapon name
               if (preset.getName() != null && !preset.getName().isEmpty()) {
                  meta.setDisplayName(preset.getName());
               } else if (weaponObj != null) {
                  meta.setDisplayName(weaponObj.getName());
               }

               // Apply preset material or weapon material
               String materialStr = (preset.getMaterial() != null && !preset.getMaterial().isEmpty()) ? preset.getMaterial() : (weaponObj != null ? weaponObj.getMaterial().name() : "");
               if (!materialStr.isEmpty()) {
                  Material material = Material.getMaterial(materialStr.toUpperCase());
                  if (material != null) {
                     weapon.setType(material);
                  }
               }

               // Apply preset CMD or weapon CMD
               int cmd = preset.getCustomModelData() > 0 ? preset.getCustomModelData() : (weaponObj != null ? weaponObj.getCustomModelData() : 0);
               meta.setCustomModelData(cmd);

               // Save visual preset ID to NBT
               meta.getPersistentDataContainer().set(presetKey, PersistentDataType.STRING, preset.getId());

               this.plugin.debug("Applied visual preset: " + preset.getId() + " (material=" + weapon.getType() + ", CMD=" + cmd + ")");
            } else {
               Weapon weaponObj = this.plugin.getWeaponManager().getWeapon(gunId);
               if (weaponObj != null) {
                  meta.setDisplayName(weaponObj.getName());
                  meta.setCustomModelData(weaponObj.getCustomModelData());
                  weapon.setType(weaponObj.getMaterial());
               }
               // Remove visual preset from NBT
               meta.getPersistentDataContainer().remove(presetKey);

               this.plugin.debug("No matching preset, using default weapon appearance");
            }

            weapon.setItemMeta(meta);
            player.getInventory().setItemInMainHand(weapon);
         }
      }
   }

   public void applyVisualPresetForItem(ItemStack item, String gunId, Map<String, String> currentModifiers) {
      if (item != null && item.hasItemMeta()) {
         NamespacedKey gunIdKey = new NamespacedKey(this.plugin, "gun_id");
         String currentGunId = (String)item.getItemMeta().getPersistentDataContainer().get(gunIdKey, PersistentDataType.STRING);
         if (gunId.equals(currentGunId)) {
            GunModifierConfig preset = this.getActivePreset(gunId, currentModifiers);
            ItemMeta meta = item.getItemMeta();
            NamespacedKey presetKey = new NamespacedKey(this.plugin, "visual_preset");
            if (preset != null) {
               boolean isOffHand = preset.getOffHandMaterial() != null && !preset.getOffHandMaterial().isEmpty() && item.getType().name().toUpperCase().contains(preset.getOffHandMaterial().toUpperCase());
               String name = isOffHand && !preset.getOffHandName().isEmpty() ? preset.getOffHandName() : preset.getName();
               String materialStr = isOffHand && !preset.getOffHandMaterial().isEmpty() ? preset.getOffHandMaterial() : preset.getMaterial();
               int cmd = isOffHand && preset.getOffHandCustomModelData() > 0 ? preset.getOffHandCustomModelData() : preset.getCustomModelData();
               if (!name.isEmpty()) {
                  meta.setDisplayName(name);
               }

               if (!materialStr.isEmpty()) {
                  Material material = Material.getMaterial(materialStr.toUpperCase());
                  if (material != null) {
                     item.setType(material);
                  }
               }

               if (cmd > 0) {
                  meta.setCustomModelData(cmd);
               }
               
               // Save visual preset ID to NBT
               meta.getPersistentDataContainer().set(presetKey, PersistentDataType.STRING, preset.getId());

               CuttWeaponry var10000 = this.plugin;
               String var10001 = preset.getId();
               var10000.debug("Applied visual preset to item: " + var10001 + " (off-hand: " + isOffHand + ")");
            } else {
               Weapon weaponObj = this.plugin.getWeaponManager().getWeapon(gunId);
               if (weaponObj != null) {
                  meta.setDisplayName(weaponObj.getName());
                  meta.setCustomModelData(weaponObj.getCustomModelData());
               }
               // Remove visual preset from NBT
               meta.getPersistentDataContainer().remove(presetKey);

               this.plugin.debug("No matching preset for item, using default appearance");
            }

            item.setItemMeta(meta);
         }
      }
   }

   public void saveGunModifierConfig(GunModifierConfig config) {
      String configKey = config.getParentGunId() + "_modifiers";
      File gunsFolder = new File(this.plugin.getDataFolder(), "modifiers/modifiers_guns");
      if (!gunsFolder.exists()) {
         gunsFolder.mkdirs();
      }

      File configFile = new File(gunsFolder, configKey + ".yml");
      FileConfiguration fileConfig = YamlConfiguration.loadConfiguration(configFile);
      ConfigurationSection section = fileConfig.createSection(configKey);
      config.saveToSection(section);

      try {
         fileConfig.save(configFile);
      } catch (IOException var8) {
         this.plugin.debug("Failed to save gun modifier config: " + var8.getMessage());
      }

      this.gunModifierConfigs.put(configKey, config);
   }

   public Map<String, Modifier.ModifierEffect> getActiveModifiersOnWeapon(Player player) {
      Map<String, Modifier.ModifierEffect> activeModifiers = new HashMap();
      ItemStack weapon = player.getInventory().getItemInMainHand();
      if (weapon != null && weapon.hasItemMeta()) {
         ItemMeta meta = weapon.getItemMeta();
         this.plugin.debug("=== getActiveModifiersOnWeapon DEBUG ===");
         this.plugin.debug("Player: " + player.getName());
         this.plugin.debug("Weapon has ItemMeta: " + weapon.hasItemMeta());
         PersistentDataContainer pdc = meta.getPersistentDataContainer();
         Iterator var6 = pdc.getKeys().iterator();

         while(true) {
            while(true) {
               String modifierId;
               CuttWeaponry var10000;
               String var10001;
               do {
                  do {
                     NamespacedKey key;
                     do {
                        do {
                           do {
                              if (!var6.hasNext()) {
                                 this.plugin.debug("Total active modifiers: " + activeModifiers.size());
                                 this.plugin.debug("=== END getActiveModifiersOnWeapon DEBUG ===");
                                 return activeModifiers;
                              }

                              key = (NamespacedKey)var6.next();
                           } while(!key.getKey().startsWith("modifier_"));
                        } while(key.getKey().equals("modifier_class"));
                     } while(key.getKey().equals("modifier_id"));

                     modifierId = (String)pdc.get(key, PersistentDataType.STRING);
                     var10000 = this.plugin;
                     var10001 = key.getKey();
                     var10000.debug("Found modifier slot: " + var10001 + " = " + modifierId);
                  } while(modifierId == null);
               } while(modifierId.isEmpty());

               Modifier modifier = this.getModifier(modifierId);
               if (modifier != null) {
                  var10000 = this.plugin;
                  var10001 = modifier.getId();
                  var10000.debug("Loaded modifier: " + var10001 + " with " + modifier.getEffects().size() + " effects");
                  Iterator var10 = modifier.getEffects().iterator();

                  while(var10.hasNext()) {
                     Modifier.ModifierEffect effect = (Modifier.ModifierEffect)var10.next();
                     String lineKey = effect.getLine();
                     activeModifiers.put(lineKey, effect);
                     this.plugin.debug("  Effect: " + lineKey + " -> type=" + effect.getType() + ", number=" + effect.getNumber());
                  }
               } else {
                  this.plugin.debug("Modifier not found: " + modifierId);
               }
            }
         }
      } else {
         return activeModifiers;
      }
   }

   public double applyModifiers(double baseValue, Map<String, Modifier.ModifierEffect> activeModifiers, String line) {
      double result = baseValue;
      Modifier.ModifierEffect effect = (Modifier.ModifierEffect)activeModifiers.get(line);
      if (effect != null) {
         if ("add".equalsIgnoreCase(effect.getType())) {
            result = baseValue + effect.getNumber();
            this.plugin.debug("DEBUG Modifier ADD: " + line + " = " + baseValue + " + " + effect.getNumber() + " = " + result);
         } else if ("multiplier".equalsIgnoreCase(effect.getType())) {
            result = baseValue * effect.getNumber();
            this.plugin.debug("DEBUG Modifier MULTIPLIER: " + line + " = " + baseValue + " * " + effect.getNumber() + " = " + result);
         }
      }

      return result;
   }

   public int applyModifiersInt(int baseValue, Map<String, Modifier.ModifierEffect> activeModifiers, String line) {
      double result = this.applyModifiers((double)baseValue, activeModifiers, line);
      return (int)result;
   }

   public String applyModifiersString(String baseValue, Map<String, Modifier.ModifierEffect> activeModifiers, String line) {
      Modifier.ModifierEffect effect = (Modifier.ModifierEffect)activeModifiers.get(line);
      if (effect != null && "set".equalsIgnoreCase(effect.getType()) && effect.getStringValue() != null && !effect.getStringValue().isEmpty()) {
         this.plugin.debug("DEBUG Modifier SET: " + line + " = " + effect.getStringValue());
         return effect.getStringValue();
      } else {
         return baseValue;
      }
   }

   public boolean applyModifiersBoolean(boolean baseValue, Map<String, Modifier.ModifierEffect> activeModifiers, String line) {
      Modifier.ModifierEffect effect = (Modifier.ModifierEffect)activeModifiers.get(line);
      if (effect != null && "set".equalsIgnoreCase(effect.getType())) {
         return effect.getNumber() >= 1.0;
      } else {
         return baseValue;
      }
   }

   public int getMaxAmmoWithModifiers(Player player, Weapon weapon) {
      int baseMaxAmmo = weapon.getAmmoConfig().getMaxAmmo();
      Map<String, Modifier.ModifierEffect> activeModifiers = this.getActiveModifiersOnWeapon(player);
      double result = this.applyModifiers((double)baseMaxAmmo, activeModifiers, "max-ammo");
      this.plugin.debug("getMaxAmmoWithModifiers: base=" + baseMaxAmmo + ", final=" + (int)result);
      return (int)result;
   }

   public void reload() {
      this.loadModifiers();
      this.loadGunModifierConfigs();
   }

   public static class GunModifierConfig {
      private final String id;
      private String parentGunId;
      private final boolean offHandToggle;
      private String name;
      private List<String> lore;
      private String material;
      private int customModelData;
      private Integer zoomCustomModelData;
      private String offHandName;
      private List<String> offHandLore;
      private String offHandMaterial;
      private int offHandCustomModelData;
      private Integer offHandZoomCustomModelData;
      private Map<String, String> modifiers;
      private Weapon.AnimationConfig animations;

      public GunModifierConfig(String id, ConfigurationSection section) {
         this.id = id;
         this.parentGunId = section != null ? section.getString("parent", "") : "";
         this.modifiers = new HashMap();
         this.offHandToggle = section != null ? section.getBoolean("off-hand-toggle", false) : false;
         ConfigurationSection modSection;
         if (section == null || !section.contains("main-hand") && !section.contains("off-hand")) {
            this.name = section != null ? section.getString("name", "") : "";
            this.lore = (List)(section != null ? section.getStringList("lore") : new ArrayList());
            this.material = section != null ? section.getString("material", "") : "";
            this.customModelData = section != null ? section.getInt("custom_model_data", 0) : 0;
            this.zoomCustomModelData = section != null && section.contains("zoom_custom_model_data") ? section.getInt("zoom_custom_model_data") : null;
            if (this.offHandToggle) {
               this.offHandName = this.name;
               this.offHandLore = this.lore;
               this.offHandMaterial = this.material;
               this.offHandCustomModelData = this.customModelData;
               this.offHandZoomCustomModelData = this.zoomCustomModelData;
            }

            if (section != null) {
               modSection = section.getConfigurationSection("modifiers");
               if (modSection != null) {
                  Iterator var7 = modSection.getKeys(false).iterator();

                  while(var7.hasNext()) {
                     String key = (String)var7.next();
                     this.modifiers.put(key, modSection.getString(key, ""));
                  }
               }

               modSection = section.getConfigurationSection("animations");
               if (modSection != null) {
                  this.animations = new Weapon.AnimationConfig(modSection);
               }
            }
         } else {
            modSection = section.getConfigurationSection("main-hand");
            if (modSection != null) {
               this.name = modSection.getString("name", "");
               this.lore = modSection.getStringList("lore");
               this.material = modSection.getString("material", "");
               this.customModelData = modSection.getInt("custom_model_data", 0);
               this.zoomCustomModelData = modSection.contains("zoom_custom_model_data") ? modSection.getInt("zoom_custom_model_data") : null;
            }

            if (this.offHandToggle) {
               modSection = section.getConfigurationSection("off-hand");
               if (modSection != null) {
                  this.offHandName = modSection.getString("name", "");
                  this.offHandLore = modSection.getStringList("lore");
                  this.offHandMaterial = modSection.getString("material", "");
                  this.offHandCustomModelData = modSection.getInt("custom_model_data", 0);
                  this.offHandZoomCustomModelData = modSection.contains("zoom_custom_model_data") ? modSection.getInt("zoom_custom_model_data") : null;
               } else {
                  this.offHandName = this.name;
                  this.offHandLore = this.lore;
                  this.offHandMaterial = this.material;
                  this.offHandCustomModelData = this.customModelData;
                  this.offHandZoomCustomModelData = this.zoomCustomModelData;
               }
            }

            modSection = section.getConfigurationSection("modifiers");
            if (modSection != null) {
               Iterator var5 = modSection.getKeys(false).iterator();

               while(var5.hasNext()) {
                  String key = (String)var5.next();
                  this.modifiers.put(key, modSection.getString(key, ""));
               }
            }

            ConfigurationSection animSection = section.getConfigurationSection("animations");
            if (animSection != null) {
               this.animations = new Weapon.AnimationConfig(animSection);
            }
         }

      }

      public GunModifierConfig(String id, String parentGunId) {
         this.id = id;
         this.parentGunId = parentGunId;
         this.offHandToggle = false;
         this.name = "";
         this.lore = new ArrayList();
         this.material = "";
         this.customModelData = 0;
         this.zoomCustomModelData = null;
         this.offHandName = "";
         this.offHandLore = new ArrayList();
         this.offHandMaterial = "";
         this.offHandCustomModelData = 0;
         this.offHandZoomCustomModelData = null;
         this.modifiers = new HashMap();
         this.animations = null;
      }

      public String getId() {
         return this.id;
      }

      public String getParentGunId() {
         return this.parentGunId;
      }

      public boolean isOffHandToggle() {
         return this.offHandToggle;
      }

      public boolean hasOffHand() {
         return this.offHandToggle && !this.offHandName.isEmpty();
      }

      public String getName() {
         return this.name;
      }

      public List<String> getLore() {
         return this.lore;
      }

      public String getMaterial() {
         return this.material;
      }

      public int getCustomModelData() {
         return this.customModelData;
      }

      public Integer getZoomCustomModelData() {
         return this.zoomCustomModelData;
      }

      public String getOffHandName() {
         return this.hasOffHand() ? this.offHandName : this.name;
      }

      public List<String> getOffHandLore() {
         return this.hasOffHand() ? this.offHandLore : this.lore;
      }

      public String getOffHandMaterial() {
         return this.hasOffHand() ? this.offHandMaterial : this.material;
      }

      public int getOffHandCustomModelData() {
         return this.hasOffHand() ? this.offHandCustomModelData : this.customModelData;
      }

      public Integer getOffHandZoomCustomModelData() {
         return this.hasOffHand() ? this.offHandZoomCustomModelData : this.zoomCustomModelData;
      }

      public Map<String, String> getModifiers() {
         return this.modifiers;
      }

      public Weapon.AnimationConfig getAnimations() {
         return this.animations;
      }

      public String getModifier(String modifierClass) {
         return (String)this.modifiers.get(modifierClass);
      }

      public void setModifier(String modifierClass, String modifierId) {
         this.modifiers.put(modifierClass, modifierId);
      }

      public void saveToSection(ConfigurationSection section) {
         section.set("parent", this.parentGunId);
         section.set("off-hand-toggle", this.offHandToggle);
         ConfigurationSection mainHandSection = section.createSection("main-hand");
         mainHandSection.set("name", this.name);
         mainHandSection.set("lore", this.lore);
         mainHandSection.set("material", this.material);
         mainHandSection.set("custom_model_data", this.customModelData);
         if (this.zoomCustomModelData != null) {
            mainHandSection.set("zoom_custom_model_data", this.zoomCustomModelData);
         }

         ConfigurationSection modSection;
         if (this.offHandToggle) {
            modSection = section.createSection("off-hand");
            modSection.set("name", this.offHandName);
            modSection.set("lore", this.offHandLore);
            modSection.set("material", this.offHandMaterial);
            modSection.set("custom_model_data", this.offHandCustomModelData);
            if (this.offHandZoomCustomModelData != null) {
               modSection.set("zoom_custom_model_data", this.offHandZoomCustomModelData);
            }
         }

         modSection = section.createSection("modifiers");
         Iterator var4 = this.modifiers.entrySet().iterator();

         while(var4.hasNext()) {
            Map.Entry<String, String> entry = (Map.Entry)var4.next();
            modSection.set((String)entry.getKey(), entry.getValue());
         }

      }
   }
}
