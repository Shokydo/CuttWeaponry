package ru.shokydo.cuttweaponry;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class Modifier {
   private final String id;
   private final String modifierClass;
   private final String name;
   private final List<String> lore;
   private final Material material;
   private final int customModelData;
   private final List<String> gunsAllow;
   private final List<ModifierEffect> effects;

   public Modifier(String id, ConfigurationSection section) {
      this.id = id;
      this.modifierClass = section.getString("modifier-class", "");
      this.name = this.parseColors(section.getString("name", ""));
      this.lore = this.parseLore(section.getStringList("lore"));
      this.material = Material.getMaterial(section.getString("material", "PAPER").toUpperCase());
      this.customModelData = section.getInt("custom_model_data", 0);
      this.gunsAllow = section.getStringList("guns-allow");
      this.effects = this.loadEffects(section.getConfigurationSection("modifiers"));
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
         return input.replace("&", "§");
      }
   }

   private List<ModifierEffect> loadEffects(ConfigurationSection section) {
      List<ModifierEffect> effects = new ArrayList();
      if (section == null) {
         return effects;
      } else {
         Iterator var3 = section.getKeys(false).iterator();

         while(var3.hasNext()) {
            String key = (String)var3.next();
            ConfigurationSection effectSection = section.getConfigurationSection(key);
            if (effectSection != null) {
               effects.add(new ModifierEffect(effectSection));
            }
         }

         return effects;
      }
   }

   public String getId() {
      return this.id;
   }

   public String getModifierClass() {
      return this.modifierClass;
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

   public List<String> getGunsAllow() {
      return this.gunsAllow;
   }

   public List<ModifierEffect> getEffects() {
      return this.effects;
   }

   public boolean canApplyTo(String gunId) {
      return this.gunsAllow != null && !this.gunsAllow.isEmpty() ? this.gunsAllow.contains(gunId) : true;
   }

   public ItemStack toItemStack() {
      ItemStack item = new ItemStack(this.material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(this.name);
         meta.setLore(this.lore);
         meta.setCustomModelData(this.customModelData);
         NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_id");
         meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.id);
         NamespacedKey classKey = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_class");
         meta.getPersistentDataContainer().set(classKey, PersistentDataType.STRING, this.modifierClass);
         item.setItemMeta(meta);
      }

      return item;
   }

   public static class ModifierEffect {
      private final String type;
      private final String line;
      private final double number;
      private final String stringValue;

      public ModifierEffect(ConfigurationSection section) {
         this.type = section.getString("type", "add");
         this.line = section.getString("line", "");
         this.number = section.getDouble("number", 0.0);
         this.stringValue = section.getString("value", "");
      }

      public String getType() {
         return this.type;
      }

      public String getLine() {
         return this.line;
      }

      public double getNumber() {
         return this.number;
      }

      public String getStringValue() {
         return this.stringValue;
      }
   }
}
