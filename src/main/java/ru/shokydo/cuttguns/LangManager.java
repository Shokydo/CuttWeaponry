package ru.shokydo.cuttguns;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

public class LangManager {
    private final CuttGuns plugin;
    private FileConfiguration enConfig;
    private FileConfiguration ruConfig;
    private String currentLang;

    public LangManager(CuttGuns plugin) {
        this.plugin = plugin;
        loadConfigs();
    }

    private void loadConfigs() {
        // Создаем папку lang, если её нет
        File langFolder = new File(plugin.getDataFolder(), "lang");
        if (!langFolder.exists()) {
            langFolder.mkdirs();
        }

        // Копируем примеры локализации, если их нет
        copyDefaultLangFiles();

        // Загружаем английский язык (обязательный)
        File enFile = new File(langFolder, "en_US.yml");
        enConfig = YamlConfiguration.loadConfiguration(enFile);
        if (enConfig.getKeys(false).isEmpty()) {
            plugin.getLogger().warning("English language file is empty. Using built-in defaults.");
            setupDefaultEnglish();
        }

        // Загружаем русский язык
        File ruFile = new File(langFolder, "ru_RU.yml");
        ruConfig = YamlConfiguration.loadConfiguration(ruFile);
        if (ruConfig.getKeys(false).isEmpty()) {
            plugin.getLogger().warning("Russian language file is empty. Using built-in defaults.");
            setupDefaultRussian();
        }

        // Определяем текущий язык
        String configLang = plugin.getConfig().getString("language", "en_US");
        if ("ru_RU".equalsIgnoreCase(configLang) || "ru_ru".equalsIgnoreCase(configLang)) {
            currentLang = "ru_RU";
        } else {
            currentLang = "en_US";
        }
    }

    private void copyDefaultLangFiles() {
        try {
            // Копируем английский
            File enFile = new File(plugin.getDataFolder(), "lang/en_US.yml");
            if (!enFile.exists()) {
                plugin.saveResource("lang/en_US.yml", false);
                // Если все равно не создался, создаем вручную
                if (!enFile.exists()) {
                    setupDefaultEnglishFile(enFile);
                }
            }

            // Копируем русский
            File ruFile = new File(plugin.getDataFolder(), "lang/ru_RU.yml");
            if (!ruFile.exists()) {
                plugin.saveResource("lang/ru_RU.yml", false);
                // Если все равно не создался, создаем вручную
                if (!ruFile.exists()) {
                    setupDefaultRussianFile(ruFile);
                }
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Error copying language files", e);
            // Создаем файлы вручную, если копирование не удалось
            setupDefaultEnglishFile(new File(plugin.getDataFolder(), "lang/en_US.yml"));
            setupDefaultRussianFile(new File(plugin.getDataFolder(), "lang/ru_RU.yml"));
        }
    }

    private void setupDefaultEnglishFile(File file) {
        try {
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }

            try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                writer.write("# CuttGuns English Language File\n");
                writer.write("# This file was auto-generated\n\n");
                writer.write("commands:\n");
                writer.write("  help:\n");
                writer.write("    header: \"&6----- &aCuttGuns Help &6-----\"\n");
                writer.write("    give: \"&e/cgun give &7- Give items to players\"\n");
                writer.write("    give_gun: \"&e/cgun give gun <weapon> <player> &7- Give weapon to player\"\n");
                writer.write("    give_ammo: \"&e/cgun give ammo <ammo> <player> [amount] &7- Give ammo to player\"\n");
                writer.write("    reload: \"&e/cgun reload &7- Reload configuration\"\n");
                writer.write("    lang: \"&e/cgun lang <en|ru> &7- Change language\"\n");
                writer.write("    help: \"&e/cgun help &7- Show this help\"\n");
                writer.write("  give:\n");
                writer.write("    usage: \"&cUsage: /cgun give <gun|ammo>\"\n");
                writer.write("    gun:\n");
                writer.write("      usage: \"&cUsage: /cgun give gun <weapon> <player>\"\n");
                writer.write("      not_found: \"&cWeapon not found: %weapon%\"\n");
                writer.write("      success: \"&aYou gave %weapon% to %player%\"\n");
                writer.write("      success_target: \"&aYou received %weapon%\"\n");
                writer.write("    ammo:\n");
                writer.write("      usage: \"&cUsage: /cgun give ammo <ammo> <player> [amount]\"\n");
                writer.write("      not_found: \"&cAmmo not found: %ammo%\"\n");
                writer.write("      invalid_amount: \"&cInvalid amount. Must be a positive number\"\n");
                writer.write("      success: \"&aYou gave %amount%x %ammo% to %player%\"\n");
                writer.write("      success_target: \"&aYou received %amount%x %ammo%\"\n");
                writer.write("  reload:\n");
                writer.write("    success: \"&aCuttGuns configuration reloaded!\"\n");
                writer.write("  lang:\n");
                writer.write("    current: \"&aCurrent language: %current%\"\n");
                writer.write("    invalid: \"&cInvalid language. Use en_us or ru_ru\"\n");
                writer.write("    changed: \"&aLanguage changed to %lang%\"\n");
                writer.write("  errors:\n");
                writer.write("    no_permission: \"&cYou don't have permission to use this command\"\n");
                writer.write("    invalid_args: \"&cInvalid arguments. Use /cgun help\"\n");
                writer.write("    unknown: \"&cUnknown subcommand. Use /cgun help\"\n");
                writer.write("\n");
                writer.write("startup:\n");
                writer.write("  default_config_loaded: \"Default config loaded\"\n");
                writer.write("\n");
                writer.write("loading:\n");
                writer.write("  header: \"CuttGuns Enabled version %version%\"\n");
                writer.write("  guns: \"[ ----- GUNS ----- ]\"\n");
                writer.write("  ammo: \"[ ----- AMMO ----- ]\"\n");
                writer.write("  reload: \"[ ----- RELOAD ANIMATIONS ----- ]\"\n");
                writer.write("  no_guns: \"  No weapons loaded. Check plugins/CuttGuns/guns folder\"\n");
                writer.write("  no_ammo: \"  No ammo loaded. Check plugins/CuttGuns/ammo folder\"\n");
                writer.write("  no_reload: \"  No reload animations loaded. Check plugins/CuttGuns/animations/reload folder\"\n");
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to create default English language file", e);
        }
    }

    private void setupDefaultRussianFile(File file) {
        try {
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }

            try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                writer.write("# Файл локализации CuttGuns на русском языке\n");
                writer.write("# Этот файл был создан автоматически\n\n");
                writer.write("commands:\n");
                writer.write("  help:\n");
                writer.write("    header: \"&6----- &aПомощь по CuttGuns &6-----\"\n");
                writer.write("    give: \"&e/cgun give &7- Выдать предметы игроку\"\n");
                writer.write("    give_gun: \"&e/cgun give gun <оружие> <игрок> &7- Выдать оружие игроку\"\n");
                writer.write("    give_ammo: \"&e/cgun give ammo <патроны> <игрок> [количество] &7- Выдать патроны игроку\"\n");
                writer.write("    reload: \"&e/cgun reload &7- Перезагрузить конфигурацию\"\n");
                writer.write("    lang: \"&e/cgun lang <en|ru> &7- Изменить язык\"\n");
                writer.write("    help: \"&e/cgun help &7- Показать эту справку\"\n");
                writer.write("  give:\n");
                writer.write("    usage: \"&cИспользование: /cgun give <gun|ammo>\"\n");
                writer.write("    gun:\n");
                writer.write("      usage: \"&cИспользование: /cgun give gun <оружие> <игрок>\"\n");
                writer.write("      not_found: \"&cОружие не найдено: %weapon%\"\n");
                writer.write("      success: \"&aВы выдали %weapon% игроку %player%\"\n");
                writer.write("      success_target: \"&aВам выдано оружие: %weapon%\"\n");
                writer.write("    ammo:\n");
                writer.write("      usage: \"&cИспользование: /cgun give ammo <патроны> <игрок> [количество]\"\n");
                writer.write("      not_found: \"&cПатроны не найдены: %ammo%\"\n");
                writer.write("      invalid_amount: \"&cНеверное количество. Должно быть положительным числом\"\n");
                writer.write("      success: \"&aВы выдали %amount%x %ammo% игроку %player%\"\n");
                writer.write("      success_target: \"&aВам выдано %amount%x %ammo%\"\n");
                writer.write("  reload:\n");
                writer.write("    success: \"&aКонфигурация CuttGuns перезагружена!\"\n");
                writer.write("  lang:\n");
                writer.write("    current: \"&aТекущий язык: %current%\"\n");
                writer.write("    invalid: \"&cНеверный язык. Используйте en_us или ru_ru\"\n");
                writer.write("    changed: \"&aЯзык изменен на %lang%\"\n");
                writer.write("  errors:\n");
                writer.write("    no_permission: \"&cУ вас нет прав для использования этой команды\"\n");
                writer.write("    invalid_args: \"&cНеверные аргументы. Используйте /cgun help\"\n");
                writer.write("    unknown: \"&cНеизвестная подкоманда. Используйте /cgun help\"\n");
                writer.write("\n");
                writer.write("startup:\n");
                writer.write("  default_config_loaded: \"&aСтандартная конфигурация загружена\"\n");
                writer.write("\n");
                writer.write("loading:\n");
                writer.write("  header: \"CuttGuns включен версия %version%\"\n");
                writer.write("  guns: \"[ ----- ОРУЖИЕ ----- ]\"\n");
                writer.write("  ammo: \"[ ----- ПАТРОНЫ ----- ]\"\n");
                writer.write("  reload: \"[ ----- АНИМАЦИИ ПЕРЕЗАРЯДКИ ----- ]\"\n");
                writer.write("  no_guns: \"  Нет загруженного оружия. Проверьте папку plugins/CuttGuns/guns\"\n");
                writer.write("  no_ammo: \"  Нет загруженных патронов. Проверьте папку plugins/CuttGuns/ammo\"\n");
                writer.write("  no_reload: \"  Нет загруженных анимаций. Проверьте папку plugins/CuttGuns/animations/reload\"\n");
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to create default Russian language file", e);
        }
    }

    private void setupDefaultEnglish() {
        // Устанавливаем значения по умолчанию для английского
        enConfig = new YamlConfiguration();
        enConfig.set("commands.help.header", "&6----- &aCuttGuns Help &6-----");
        enConfig.set("commands.help.give", "&e/cgun give &7- Give items to players");
        enConfig.set("commands.help.give_gun", "&e/cgun give gun <weapon> <player> &7- Give weapon to player");
        enConfig.set("commands.help.give_ammo", "&e/cgun give ammo <ammo> <player> [amount] &7- Give ammo to player");
        enConfig.set("commands.help.reload", "&e/cgun reload &7- Reload configuration");
        enConfig.set("commands.help.lang", "&e/cgun lang <en|ru> &7- Change language");
        enConfig.set("commands.help.help", "&e/cgun help &7- Show this help");

        enConfig.set("commands.give.usage", "&cUsage: /cgun give <gun|ammo>");
        enConfig.set("commands.give.gun.usage", "&cUsage: /cgun give gun <weapon> <player>");
        enConfig.set("commands.give.gun.not_found", "&cWeapon not found: %weapon%");
        enConfig.set("commands.give.gun.success", "&aYou gave %weapon% to %player%");
        enConfig.set("commands.give.gun.success_target", "&aYou received %weapon%");

        enConfig.set("commands.give.ammo.usage", "&cUsage: /cgun give ammo <ammo> <player> [amount]");
        enConfig.set("commands.give.ammo.not_found", "&cAmmo not found: %ammo%");
        enConfig.set("commands.give.ammo.invalid_amount", "&cInvalid amount. Must be a positive number");
        enConfig.set("commands.give.ammo.success", "&aYou gave %amount%x %ammo% to %player%");
        enConfig.set("commands.give.ammo.success_target", "&aYou received %amount%x %ammo%");

        enConfig.set("commands.reload.success", "&aCuttGuns configuration reloaded!");

        enConfig.set("commands.lang.current", "&aCurrent language: %current%");
        enConfig.set("commands.lang.invalid", "&cInvalid language. Use en_us or ru_ru");
        enConfig.set("commands.lang.changed", "&aLanguage changed to %lang%");

        enConfig.set("commands.errors.no_permission", "&cYou don't have permission to use this command");
        enConfig.set("commands.errors.invalid_args", "&cInvalid arguments. Use /cgun help");
        enConfig.set("commands.errors.unknown", "&cUnknown subcommand. Use /cgun help");

        enConfig.set("startup.default_config_loaded", "Default config loaded");

        enConfig.set("loading.header", "CuttGuns Enabled version %version%");
        enConfig.set("loading.guns", "[ ----- GUNS ----- ]");
        enConfig.set("loading.ammo", "[ ----- AMMO ----- ]");
        enConfig.set("loading.reload", "[ ----- RELOAD ANIMATIONS ----- ]");
        enConfig.set("loading.no_guns", "  No weapons loaded. Check plugins/CuttGuns/guns folder");
        enConfig.set("loading.no_ammo", "  No ammo loaded. Check plugins/CuttGuns/ammo folder");
        enConfig.set("loading.no_reload", "  No reload animations loaded. Check plugins/CuttGuns/animations/reload folder");
    }

    private void setupDefaultRussian() {
        // Устанавливаем значения по умолчанию для русского
        ruConfig = new YamlConfiguration();
        ruConfig.set("commands.help.header", "&6----- &aПомощь по CuttGuns &6-----");
        ruConfig.set("commands.help.give", "&e/cgun give &7- Выдать предметы игроку");
        ruConfig.set("commands.help.give_gun", "&e/cgun give gun <оружие> <игрок> &7- Выдать оружие игроку");
        ruConfig.set("commands.help.give_ammo", "&e/cgun give ammo <патроны> <игрок> [количество] &7- Выдать патроны игроку");
        ruConfig.set("commands.help.reload", "&e/cgun reload &7- Перезагрузить конфигурацию");
        ruConfig.set("commands.help.lang", "&e/cgun lang <en|ru> &7- Изменить язык");
        ruConfig.set("commands.help.help", "&e/cgun help &7- Показать эту справку");

        ruConfig.set("commands.give.usage", "&cИспользование: /cgun give <gun|ammo>");
        ruConfig.set("commands.give.gun.usage", "&cИспользование: /cgun give gun <оружие> <игрок>");
        ruConfig.set("commands.give.gun.not_found", "&cОружие не найдено: %weapon%");
        ruConfig.set("commands.give.gun.success", "&aВы выдали %weapon% игроку %player%");
        ruConfig.set("commands.give.gun.success_target", "&aВам выдано оружие: %weapon%");

        ruConfig.set("commands.give.ammo.usage", "&cИспользование: /cgun give ammo <патроны> <игрок> [количество]");
        ruConfig.set("commands.give.ammo.not_found", "&cПатроны не найдены: %ammo%");
        ruConfig.set("commands.give.ammo.invalid_amount", "&cНеверное количество. Должно быть положительным числом");
        ruConfig.set("commands.give.ammo.success", "&aВы выдали %amount%x %ammo% игроку %player%");
        ruConfig.set("commands.give.ammo.success_target", "&aВам выдано %amount%x %ammo%");

        ruConfig.set("commands.reload.success", "&aКонфигурация CuttGuns перезагружена!");

        ruConfig.set("commands.lang.current", "&aТекущий язык: %current%");
        ruConfig.set("commands.lang.invalid", "&cНеверный язык. Используйте en_us или ru_ru");
        ruConfig.set("commands.lang.changed", "&aЯзык изменен на %lang%");

        ruConfig.set("commands.errors.no_permission", "&cУ вас нет прав для использования этой команды");
        ruConfig.set("commands.errors.invalid_args", "&cНеверные аргументы. Используйте /cgun help");
        ruConfig.set("commands.errors.unknown", "&cНеизвестная подкоманда. Используйте /cgun help");

        ruConfig.set("startup.default_config_loaded", "&aСтандартная конфигурация загружена");

        ruConfig.set("loading.header", "CuttGuns включен версия %version%");
        ruConfig.set("loading.guns", "[ ----- ОРУЖИЕ ----- ]");
        ruConfig.set("loading.ammo", "[ ----- ПАТРОНЫ ----- ]");
        ruConfig.set("loading.reload", "[ ----- АНИМАЦИИ ПЕРЕЗАРЯДКИ ----- ]");
        ruConfig.set("loading.no_guns", "  Нет загруженного оружия. Проверьте папку plugins/CuttGuns/guns");
        ruConfig.set("loading.no_ammo", "  Нет загруженных патронов. Проверьте папку plugins/CuttGuns/ammo");
        ruConfig.set("loading.no_reload", "  Нет загруженных анимаций. Проверьте папку plugins/CuttGuns/animations/reload");
    }

    public String getMessage(String path) {
        return getMessage(path, new HashMap<>());
    }

    public String getMessage(String path, Map<String, String> placeholders) {
        FileConfiguration config = currentLang.equals("ru_RU") ? ruConfig : enConfig;
        String message = config.getString(path);

        // Если сообщение не найдено в текущем языке, пробуем найти в английском
        if (message == null) {
            message = enConfig.getString(path);
        }

        // Если все равно не найдено, используем сообщение об ошибке
        if (message == null) {
            return "&cTranslation not found: " + path;
        }

        message = message.replace("&", "§");

        // Заменяем плейсхолдеры
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            message = message.replace(entry.getKey(), entry.getValue());
        }

        return message;
    }

    public void reload() {
        loadConfigs();
    }

    public void setLanguage(String lang) {
        if ("ru_RU".equalsIgnoreCase(lang) || "ru_ru".equalsIgnoreCase(lang)) {
            currentLang = "ru_RU";
        } else {
            currentLang = "en_US";
        }

        // Обновляем конфиг
        plugin.getConfig().set("language", currentLang);
        plugin.saveConfig();
    }

    public String getCurrentLang() {
        return currentLang;
    }
}