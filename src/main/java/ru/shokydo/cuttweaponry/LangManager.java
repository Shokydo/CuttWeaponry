package ru.shokydo.cuttweaponry;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class LangManager {
   private final CuttWeaponry plugin;
   private FileConfiguration enConfig;
   private FileConfiguration ruConfig;
   private String currentLang;

   public LangManager(CuttWeaponry plugin) {
      this.plugin = plugin;
      this.loadConfigs();
   }

   private void loadConfigs() {
      File langFolder = new File(this.plugin.getDataFolder(), "lang");
      if (!langFolder.exists()) {
         langFolder.mkdirs();
      }

      this.copyDefaultLangFiles();
      File enFile = new File(langFolder, "en_US.yml");
      this.enConfig = YamlConfiguration.loadConfiguration(enFile);
      if (this.enConfig.getKeys(false).isEmpty()) {
         this.plugin.getLogger().warning("English language file is empty. Using built-in defaults.");
         this.setupDefaultEnglish();
      }

      File ruFile = new File(langFolder, "ru_RU.yml");
      this.ruConfig = YamlConfiguration.loadConfiguration(ruFile);
      if (this.ruConfig.getKeys(false).isEmpty()) {
         this.plugin.getLogger().warning("Russian language file is empty. Using built-in defaults.");
         this.setupDefaultRussian();
      }

      String configLang = this.plugin.getConfig().getString("language", "en_US");
      if (!"ru_RU".equalsIgnoreCase(configLang) && !"ru_ru".equalsIgnoreCase(configLang)) {
         this.currentLang = "en_US";
      } else {
         this.currentLang = "ru_RU";
      }

   }

   private void copyDefaultLangFiles() {
      try {
         File enFile = new File(this.plugin.getDataFolder(), "lang/en_US.yml");
         if (!enFile.exists()) {
            this.plugin.saveResource("lang/en_US.yml", false);
            if (!enFile.exists()) {
               this.setupDefaultEnglishFile(enFile);
            }
         }

         File ruFile = new File(this.plugin.getDataFolder(), "lang/ru_RU.yml");
         if (!ruFile.exists()) {
            this.plugin.saveResource("lang/ru_RU.yml", false);
            if (!ruFile.exists()) {
               this.setupDefaultRussianFile(ruFile);
            }
         }
      } catch (Exception var3) {
         this.plugin.getLogger().log(Level.WARNING, "Error copying language files", var3);
         this.setupDefaultEnglishFile(new File(this.plugin.getDataFolder(), "lang/en_US.yml"));
         this.setupDefaultRussianFile(new File(this.plugin.getDataFolder(), "lang/ru_RU.yml"));
      }

   }

   private void setupDefaultEnglishFile(File file) {
      try {
         if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
         }

         Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);

         try {
            writer.write("# CuttWeaponry English Language File\n");
            writer.write("# This file was auto-generated\n\n");
            writer.write("commands:\n");
            writer.write("  help:\n");
            writer.write("    header: \"&6----- &aCuttWeaponry Help &6-----\"\n");
            writer.write("    give: \"&e/cwp give &7- Give items to players\"\n");
            writer.write("    give_gun: \"&e/cwp give gun <weapon> <player> &7- Give weapon to player\"\n");
            writer.write("    give_ammo: \"&e/cwp give ammo <ammo> <player> [amount] &7- Give ammo to player\"\n");
            writer.write("    reload: \"&e/cwp reload &7- Reload configuration\"\n");
            writer.write("    lang: \"&e/cwp lang <en|ru> &7- Change language\"\n");
            writer.write("    help: \"&e/cwp help &7- Show this help\"\n");
            writer.write("  give:\n");
            writer.write("    usage: \"&cUsage: /cwp give <gun|ammo>\"\n");
            writer.write("    gun:\n");
            writer.write("      usage: \"&cUsage: /cwp give gun <weapon> <player>\"\n");
            writer.write("      not_found: \"&cWeapon not found: %weapon%\"\n");
            writer.write("      success: \"&aYou gave %weapon% to %player%\"\n");
            writer.write("      success_target: \"&aYou received %weapon%\"\n");
            writer.write("    ammo:\n");
            writer.write("      usage: \"&cUsage: /cwp give ammo <ammo> <player> [amount]\"\n");
            writer.write("      not_found: \"&cAmmo not found: %ammo%\"\n");
            writer.write("      invalid_amount: \"&cInvalid amount. Must be a positive number\"\n");
            writer.write("      success: \"&aYou gave %amount%x %ammo% to %player%\"\n");
            writer.write("      success_target: \"&aYou received %amount%x %ammo%\"\n");
            writer.write("  reload:\n");
            writer.write("    success: \"&aCuttWeaponry configuration reloaded!\"\n");
            writer.write("  lang:\n");
            writer.write("    current: \"&aCurrent language: %current%\"\n");
            writer.write("    invalid: \"&cInvalid language. Use en_us or ru_ru\"\n");
            writer.write("    changed: \"&aLanguage changed to %lang%\"\n");
            writer.write("  errors:\n");
            writer.write("    no_permission: \"&cYou don't have permission to use this command\"\n");
            writer.write("    invalid_args: \"&cInvalid arguments. Use /cwp help\"\n");
            writer.write("    unknown: \"&cUnknown subcommand. Use /cwp help\"\n");
            writer.write("\n");
            writer.write("startup:\n");
            writer.write("  default_config_loaded: \"Default config loaded\"\n");
            writer.write("\n");
            writer.write("loading:\n");
            writer.write("  header: \"CuttWeaponry Enabled version %version%\"\n");
            writer.write("  guns: \"[ ----- GUNS ----- ]\"\n");
            writer.write("  ammo: \"[ ----- AMMO ----- ]\"\n");
            writer.write("  reload: \"[ ----- RELOAD ANIMATIONS ----- ]\"\n");
            writer.write("  no_guns: \"  No weapons loaded. Check plugins/CuttWeaponry/guns folder\"\n");
            writer.write("  no_ammo: \"  No ammo loaded. Check plugins/CuttWeaponry/ammo folder\"\n");
            writer.write("  no_reload: \"  No reload animations loaded. Check plugins/CuttWeaponry/animations/reload folder\"\n");
         } catch (Throwable var6) {
            try {
               writer.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }

            throw var6;
         }

         writer.close();
      } catch (IOException var7) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to create default English language file", var7);
      }

   }

   private void setupDefaultRussianFile(File file) {
      try {
         if (!file.getParentFile().exists()) {
            file.getParentFile().mkdirs();
         }

         Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);

         try {
            writer.write("# Р¤Р°Р№Р» Р»РѕРєР°Р»РёР·Р°С†РёРё CuttWeaponry РЅР° СЂСѓСЃСЃРєРѕРј СЏР·С‹РєРµ\n");
            writer.write("# Р­С‚РѕС‚ С„Р°Р№Р» Р±С‹Р» СЃРѕР·РґР°РЅ Р°РІС‚РѕРјР°С‚РёС‡РµСЃРєРё\n\n");
            writer.write("commands:\n");
            writer.write("  help:\n");
            writer.write("    header: \"&6----- &aРџРѕРјРѕС‰СЊ РїРѕ CuttWeaponry &6-----\"\n");
            writer.write("    give: \"&e/cwp give &7- Р’С‹РґР°С‚СЊ РїСЂРµРґРјРµС‚С‹ РёРіСЂРѕРєСѓ\"\n");
            writer.write("    give_gun: \"&e/cwp give gun <РѕСЂСѓР¶РёРµ> <РёРіСЂРѕРє> &7- Р’С‹РґР°С‚СЊ РѕСЂСѓР¶РёРµ РёРіСЂРѕРєСѓ\"\n");
            writer.write("    give_ammo: \"&e/cwp give ammo <РїР°С‚СЂРѕРЅС‹> <РёРіСЂРѕРє> [РєРѕР»РёС‡РµСЃС‚РІРѕ] &7- Р’С‹РґР°С‚СЊ РїР°С‚СЂРѕРЅС‹ РёРіСЂРѕРєСѓ\"\n");
            writer.write("    reload: \"&e/cwp reload &7- РџРµСЂРµР·Р°РіСЂСѓР·РёС‚СЊ РєРѕРЅС„РёРіСѓСЂР°С†РёСЋ\"\n");
            writer.write("    lang: \"&e/cwp lang <en|ru> &7- РР·РјРµРЅРёС‚СЊ СЏР·С‹Рє\"\n");
            writer.write("    help: \"&e/cwp help &7- РџРѕРєР°Р·Р°С‚СЊ СЌС‚Сѓ СЃРїСЂР°РІРєСѓ\"\n");
            writer.write("  give:\n");
            writer.write("    usage: \"&cРСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: /cwp give <gun|ammo>\"\n");
            writer.write("    gun:\n");
            writer.write("      usage: \"&cРСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: /cwp give gun <РѕСЂСѓР¶РёРµ> <РёРіСЂРѕРє>\"\n");
            writer.write("      not_found: \"&cРћСЂСѓР¶РёРµ РЅРµ РЅР°Р№РґРµРЅРѕ: %weapon%\"\n");
            writer.write("      success: \"&aР’С‹ РІС‹РґР°Р»Рё %weapon% РёРіСЂРѕРєСѓ %player%\"\n");
            writer.write("      success_target: \"&aР’Р°Рј РІС‹РґР°РЅРѕ РѕСЂСѓР¶РёРµ: %weapon%\"\n");
            writer.write("    ammo:\n");
            writer.write("      usage: \"&cРСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: /cwp give ammo <РїР°С‚СЂРѕРЅС‹> <РёРіСЂРѕРє> [РєРѕР»РёС‡РµСЃС‚РІРѕ]\"\n");
            writer.write("      not_found: \"&cРџР°С‚СЂРѕРЅС‹ РЅРµ РЅР°Р№РґРµРЅС‹: %ammo%\"\n");
            writer.write("      invalid_amount: \"&cРќРµРІРµСЂРЅРѕРµ РєРѕР»РёС‡РµСЃС‚РІРѕ. Р”РѕР»Р¶РЅРѕ Р±С‹С‚СЊ РїРѕР»РѕР¶РёС‚РµР»СЊРЅС‹Рј С‡РёСЃР»РѕРј\"\n");
            writer.write("      success: \"&aР’С‹ РІС‹РґР°Р»Рё %amount%x %ammo% РёРіСЂРѕРєСѓ %player%\"\n");
            writer.write("      success_target: \"&aР’Р°Рј РІС‹РґР°РЅРѕ %amount%x %ammo%\"\n");
            writer.write("  reload:\n");
            writer.write("    success: \"&aРљРѕРЅС„РёРіСѓСЂР°С†РёСЏ CuttWeaponry РїРµСЂРµР·Р°РіСЂСѓР¶РµРЅР°!\"\n");
            writer.write("  lang:\n");
            writer.write("    current: \"&aРўРµРєСѓС‰РёР№ СЏР·С‹Рє: %current%\"\n");
            writer.write("    invalid: \"&cРќРµРІРµСЂРЅС‹Р№ СЏР·С‹Рє. РСЃРїРѕР»СЊР·СѓР№С‚Рµ en_us РёР»Рё ru_ru\"\n");
            writer.write("    changed: \"&aРЇР·С‹Рє РёР·РјРµРЅРµРЅ РЅР° %lang%\"\n");
            writer.write("  errors:\n");
            writer.write("    no_permission: \"&cРЈ РІР°СЃ РЅРµС‚ РїСЂР°РІ РґР»СЏ РёСЃРїРѕР»СЊР·РѕРІР°РЅРёСЏ СЌС‚РѕР№ РєРѕРјР°РЅРґС‹\"\n");
            writer.write("    invalid_args: \"&cРќРµРІРµСЂРЅС‹Рµ Р°СЂРіСѓРјРµРЅС‚С‹. РСЃРїРѕР»СЊР·СѓР№С‚Рµ /cwp help\"\n");
            writer.write("    unknown: \"&cРќРµРёР·РІРµСЃС‚РЅР°СЏ РїРѕРґРєРѕРјР°РЅРґР°. РСЃРїРѕР»СЊР·СѓР№С‚Рµ /cwp help\"\n");
            writer.write("\n");
            writer.write("startup:\n");
            writer.write("  default_config_loaded: \"&aРЎС‚Р°РЅРґР°СЂС‚РЅР°СЏ РєРѕРЅС„РёРіСѓСЂР°С†РёСЏ Р·Р°РіСЂСѓР¶РµРЅР°\"\n");
            writer.write("\n");
            writer.write("loading:\n");
            writer.write("  header: \"CuttWeaponry РІРєР»СЋС‡РµРЅ РІРµСЂСЃРёСЏ %version%\"\n");
            writer.write("  guns: \"[ ----- РћР РЈР–РР• ----- ]\"\n");
            writer.write("  ammo: \"[ ----- РџРђРўР РћРќР« ----- ]\"\n");
            writer.write("  reload: \"[ ----- РђРќРРњРђР¦РР РџР•Р Р•Р—РђР РЇР”РљР ----- ]\"\n");
            writer.write("  no_guns: \"  РќРµС‚ Р·Р°РіСЂСѓР¶РµРЅРЅРѕРіРѕ РѕСЂСѓР¶РёСЏ. РџСЂРѕРІРµСЂСЊС‚Рµ РїР°РїРєСѓ plugins/CuttWeaponry/guns\"\n");
            writer.write("  no_ammo: \"  РќРµС‚ Р·Р°РіСЂСѓР¶РµРЅРЅС‹С… РїР°С‚СЂРѕРЅРѕРІ. РџСЂРѕРІРµСЂСЊС‚Рµ РїР°РїРєСѓ plugins/CuttWeaponry/ammo\"\n");
            writer.write("  no_reload: \"  РќРµС‚ Р·Р°РіСЂСѓР¶РµРЅРЅС‹С… Р°РЅРёРјР°С†РёР№. РџСЂРѕРІРµСЂСЊС‚Рµ РїР°РїРєСѓ plugins/CuttWeaponry/animations/reload\"\n");
         } catch (Throwable var6) {
            try {
               writer.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }

            throw var6;
         }

         writer.close();
      } catch (IOException var7) {
         this.plugin.getLogger().log(Level.SEVERE, "Failed to create default Russian language file", var7);
      }

   }

   private void setupDefaultEnglish() {
      this.enConfig = new YamlConfiguration();
      this.enConfig.set("commands.help.header", "&6----- &aCuttWeaponry Help &6-----");
      this.enConfig.set("commands.help.give", "&e/cwp give &7- Give items to players");
      this.enConfig.set("commands.help.give_gun", "&e/cwp give gun <weapon> <player> &7- Give weapon to player");
      this.enConfig.set("commands.help.give_ammo", "&e/cwp give ammo <ammo> <player> [amount] &7- Give ammo to player");
      this.enConfig.set("commands.help.reload", "&e/cwp reload &7- Reload configuration");
      this.enConfig.set("commands.help.lang", "&e/cwp lang <en|ru> &7- Change language");
      this.enConfig.set("commands.help.help", "&e/cwp help &7- Show this help");
      this.enConfig.set("commands.give.usage", "&cUsage: /cwp give <gun|ammo>");
      this.enConfig.set("commands.give.gun.usage", "&cUsage: /cwp give gun <weapon> <player>");
      this.enConfig.set("commands.give.gun.not_found", "&cWeapon not found: %weapon%");
      this.enConfig.set("commands.give.gun.success", "&aYou gave %weapon% to %player%");
      this.enConfig.set("commands.give.gun.success_target", "&aYou received %weapon%");
      this.enConfig.set("commands.give.ammo.usage", "&cUsage: /cwp give ammo <ammo> <player> [amount]");
      this.enConfig.set("commands.give.ammo.not_found", "&cAmmo not found: %ammo%");
      this.enConfig.set("commands.give.ammo.invalid_amount", "&cInvalid amount. Must be a positive number");
      this.enConfig.set("commands.give.ammo.success", "&aYou gave %amount%x %ammo% to %player%");
      this.enConfig.set("commands.give.ammo.success_target", "&aYou received %amount%x %ammo%");
      this.enConfig.set("commands.reload.success", "&aCuttWeaponry configuration reloaded!");
      this.enConfig.set("commands.lang.current", "&aCurrent language: %current%");
      this.enConfig.set("commands.lang.invalid", "&cInvalid language. Use en_us or ru_ru");
      this.enConfig.set("commands.lang.changed", "&aLanguage changed to %lang%");
      this.enConfig.set("commands.errors.no_permission", "&cYou don't have permission to use this command");
      this.enConfig.set("commands.errors.invalid_args", "&cInvalid arguments. Use /cwp help");
      this.enConfig.set("commands.errors.unknown", "&cUnknown subcommand. Use /cwp help");
      this.enConfig.set("startup.default_config_loaded", "Default config loaded");
      this.enConfig.set("loading.header", "CuttWeaponry Enabled version %version%");
      this.enConfig.set("loading.guns", "[ ----- GUNS ----- ]");
      this.enConfig.set("loading.ammo", "[ ----- AMMO ----- ]");
      this.enConfig.set("loading.reload", "[ ----- RELOAD ANIMATIONS ----- ]");
      this.enConfig.set("loading.no_guns", "  No weapons loaded. Check plugins/CuttWeaponry/guns folder");
      this.enConfig.set("loading.no_ammo", "  No ammo loaded. Check plugins/CuttWeaponry/ammo folder");
      this.enConfig.set("loading.no_reload", "  No reload animations loaded. Check plugins/CuttWeaponry/animations/reload folder");
      this.enConfig.set("loading.language_en", "English");
      this.enConfig.set("loading.language_ru", "Russian");
   }

   private void setupDefaultRussian() {
      this.ruConfig = new YamlConfiguration();
      this.ruConfig.set("commands.help.header", "&6----- &aРџРѕРјРѕС‰СЊ РїРѕ CuttWeaponry &6-----");
      this.ruConfig.set("commands.help.give", "&e/cwp give &7- Р’С‹РґР°С‚СЊ РїСЂРµРґРјРµС‚С‹ РёРіСЂРѕРєСѓ");
      this.ruConfig.set("commands.help.give_gun", "&e/cwp give gun <РѕСЂСѓР¶РёРµ> <РёРіСЂРѕРє> &7- Р’С‹РґР°С‚СЊ РѕСЂСѓР¶РёРµ РёРіСЂРѕРєСѓ");
      this.ruConfig.set("commands.help.give_ammo", "&e/cwp give ammo <РїР°С‚СЂРѕРЅС‹> <РёРіСЂРѕРє> [РєРѕР»РёС‡РµСЃС‚РІРѕ] &7- Р’С‹РґР°С‚СЊ РїР°С‚СЂРѕРЅС‹ РёРіСЂРѕРєСѓ");
      this.ruConfig.set("commands.help.reload", "&e/cwp reload &7- РџРµСЂРµР·Р°РіСЂСѓР·РёС‚СЊ РєРѕРЅС„РёРіСѓСЂР°С†РёСЋ");
      this.ruConfig.set("commands.help.lang", "&e/cwp lang <en|ru> &7- РР·РјРµРЅРёС‚СЊ СЏР·С‹Рє");
      this.ruConfig.set("commands.help.help", "&e/cwp help &7- РџРѕРєР°Р·Р°С‚СЊ СЌС‚Сѓ СЃРїСЂР°РІРєСѓ");
      this.ruConfig.set("commands.give.usage", "&cРСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: /cwp give <gun|ammo>");
      this.ruConfig.set("commands.give.gun.usage", "&cРСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: /cwp give gun <РѕСЂСѓР¶РёРµ> <РёРіСЂРѕРє>");
      this.ruConfig.set("commands.give.gun.not_found", "&cРћСЂСѓР¶РёРµ РЅРµ РЅР°Р№РґРµРЅРѕ: %weapon%");
      this.ruConfig.set("commands.give.gun.success", "&aР’С‹ РІС‹РґР°Р»Рё %weapon% РёРіСЂРѕРєСѓ %player%");
      this.ruConfig.set("commands.give.gun.success_target", "&aР’Р°Рј РІС‹РґР°РЅРѕ РѕСЂСѓР¶РёРµ: %weapon%");
      this.ruConfig.set("commands.give.ammo.usage", "&cРСЃРїРѕР»СЊР·РѕРІР°РЅРёРµ: /cwp give ammo <РїР°С‚СЂРѕРЅС‹> <РёРіСЂРѕРє> [РєРѕР»РёС‡РµСЃС‚РІРѕ]");
      this.ruConfig.set("commands.give.ammo.not_found", "&cРџР°С‚СЂРѕРЅС‹ РЅРµ РЅР°Р№РґРµРЅС‹: %ammo%");
      this.ruConfig.set("commands.give.ammo.invalid_amount", "&cРќРµРІРµСЂРЅРѕРµ РєРѕР»РёС‡РµСЃС‚РІРѕ. Р”РѕР»Р¶РЅРѕ Р±С‹С‚СЊ РїРѕР»РѕР¶РёС‚РµР»СЊРЅС‹Рј С‡РёСЃР»РѕРј");
      this.ruConfig.set("commands.give.ammo.success", "&aР’С‹ РІС‹РґР°Р»Рё %amount%x %ammo% РёРіСЂРѕРєСѓ %player%");
      this.ruConfig.set("commands.give.ammo.success_target", "&aР’Р°Рј РІС‹РґР°РЅРѕ %amount%x %ammo%");
      this.ruConfig.set("commands.reload.success", "&aРљРѕРЅС„РёРіСѓСЂР°С†РёСЏ CuttWeaponry РїРµСЂРµР·Р°РіСЂСѓР¶РµРЅР°!");
      this.ruConfig.set("commands.lang.current", "&aРўРµРєСѓС‰РёР№ СЏР·С‹Рє: %current%");
      this.ruConfig.set("commands.lang.invalid", "&cРќРµРІРµСЂРЅС‹Р№ СЏР·С‹Рє. РСЃРїРѕР»СЊР·СѓР№С‚Рµ en_us РёР»Рё ru_ru");
      this.ruConfig.set("commands.lang.changed", "&aРЇР·С‹Рє РёР·РјРµРЅРµРЅ РЅР° %lang%");
      this.ruConfig.set("commands.errors.no_permission", "&cРЈ РІР°СЃ РЅРµС‚ РїСЂР°РІ РґР»СЏ РёСЃРїРѕР»СЊР·РѕРІР°РЅРёСЏ СЌС‚РѕР№ РєРѕРјР°РЅРґС‹");
      this.ruConfig.set("commands.errors.invalid_args", "&cРќРµРІРµСЂРЅС‹Рµ Р°СЂРіСѓРјРµРЅС‚С‹. РСЃРїРѕР»СЊР·СѓР№С‚Рµ /cwp help");
      this.ruConfig.set("commands.errors.unknown", "&cРќРµРёР·РІРµСЃС‚РЅР°СЏ РїРѕРґРєРѕРјР°РЅРґР°. РСЃРїРѕР»СЊР·СѓР№С‚Рµ /cwp help");
      this.ruConfig.set("startup.default_config_loaded", "&aРЎС‚Р°РЅРґР°СЂС‚РЅР°СЏ РєРѕРЅС„РёРіСѓСЂР°С†РёСЏ Р·Р°РіСЂСѓР¶РµРЅР°");
      this.ruConfig.set("loading.header", "CuttWeaponry РІРєР»СЋС‡РµРЅ РІРµСЂСЃРёСЏ %version%");
      this.ruConfig.set("loading.guns", "[ ----- РћР РЈР–РР• ----- ]");
      this.ruConfig.set("loading.ammo", "[ ----- РџРђРўР РћРќР« ----- ]");
      this.ruConfig.set("loading.reload", "[ ----- РђРќРРњРђР¦РР РџР•Р Р•Р—РђР РЇР”РљР ----- ]");
      this.ruConfig.set("loading.no_guns", "  РќРµС‚ Р·Р°РіСЂСѓР¶РµРЅРЅРѕРіРѕ РѕСЂСѓР¶РёСЏ. РџСЂРѕРІРµСЂСЊС‚Рµ РїР°РїРєСѓ plugins/CuttWeaponry/guns");
      this.ruConfig.set("loading.no_ammo", "  РќРµС‚ Р·Р°РіСЂСѓР¶РµРЅРЅС‹С… РїР°С‚СЂРѕРЅРѕРІ. РџСЂРѕРІРµСЂСЊС‚Рµ РїР°РїРєСѓ plugins/CuttWeaponry/ammo");
      this.ruConfig.set("loading.no_reload", "  РќРµС‚ Р·Р°РіСЂСѓР¶РµРЅРЅС‹С… Р°РЅРёРјР°С†РёР№. РџСЂРѕРІРµСЂСЊС‚Рµ РїР°РїРєСѓ plugins/CuttWeaponry/animations/reload");
      this.ruConfig.set("loading.language_en", "English");
      this.ruConfig.set("loading.language_ru", "Р РЈСЃСЃРєРёР№");
   }

   public String getMessage(String path) {
      return this.getMessage(path, new HashMap());
   }

   public String getMessage(String path, Map<String, String> placeholders) {
      FileConfiguration config = this.currentLang.equals("ru_RU") ? this.ruConfig : this.enConfig;
      String message = config.getString(path);
      if (message == null) {
         message = this.enConfig.getString(path);
      }

      if (message == null) {
         return "&cTranslation not found: " + path;
      } else {
         message = message.replace("&", "§");

         Map.Entry entry;
         for(Iterator var5 = placeholders.entrySet().iterator(); var5.hasNext(); message = message.replace((CharSequence)entry.getKey(), (CharSequence)entry.getValue())) {
            entry = (Map.Entry)var5.next();
         }

         return message;
      }
   }

   public void reload() {
      this.loadConfigs();
   }

   public void setLanguage(String lang) {
      if (!"ru_RU".equalsIgnoreCase(lang) && !"ru_ru".equalsIgnoreCase(lang)) {
         this.currentLang = "en_US";
      } else {
         this.currentLang = "ru_RU";
      }

      this.plugin.getConfig().set("language", this.currentLang);
      this.plugin.saveConfig();
   }

   public String getCurrentLang() {
      return this.currentLang;
   }
}
