package ru.shokydo.cuttweaponry;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AmmoMenuManager {
    private final CuttWeaponry plugin;
    private final Map<String, AmmoSwapMenu.AmmoMenuConfig> menuConfigs = new HashMap<>();

    public AmmoMenuManager(CuttWeaponry plugin) {
        this.plugin = plugin;
    }

    public void loadMenus() {
        menuConfigs.clear();
        File menusFolder = new File(plugin.getDataFolder(), "ammo/menus");
        if (!menusFolder.exists()) {
            menusFolder.mkdirs();
            plugin.getLogger().info("Created ammo/menus folder");
            return;
        }

        File[] files = menusFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null || files.length == 0) {
            plugin.getLogger().info("No ammo menu configs found");
            return;
        }

        for (File file : files) {
            try {
                YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
                String gunId = file.getName().replace(".yml", "");
                AmmoSwapMenu.AmmoMenuConfig config = loadMenuConfig(cfg);
                if (config != null) {
                    menuConfigs.put(gunId, config);
                    plugin.getLogger().info("Loaded ammo menu for: " + gunId);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load ammo menu: " + file.getName());
                e.printStackTrace();
            }
        }
    }

    private AmmoSwapMenu.AmmoMenuConfig loadMenuConfig(YamlConfiguration cfg) {
        int size = cfg.getInt("size", 54);
        String title = cfg.getString("title", "Select Ammo Type");

        AmmoSwapMenu.AmmoMenuConfig config = new AmmoSwapMenu.AmmoMenuConfig(size, title);

        // Load filler items
        ConfigurationSection fillersSection = cfg.getConfigurationSection("filler");
        if (fillersSection != null) {
            for (String key : fillersSection.getKeys(false)) {
                ConfigurationSection slotSection = fillersSection.getConfigurationSection(key);
                if (slotSection != null) {
                    int slot = slotSection.getInt("slot", 0);
                    String materialStr = slotSection.getString("material", "GRAY_STAINED_GLASS_PANE");
                    String name = slotSection.getString("name", "");
                    List<String> lore = slotSection.getStringList("lore");
                    int cmd = slotSection.getInt("custom_model_data", 0);

                    Material material = Material.getMaterial(materialStr.toUpperCase());
                    if (material != null) {
                        ItemStack item = new ItemStack(material);
                        ItemMeta meta = item.getItemMeta();
                        if (meta != null) {
                            if (!name.isEmpty()) {
                                meta.setDisplayName(parseColors(name));
                            }
                            if (!lore.isEmpty()) {
                                List<String> parsedLore = new ArrayList<>();
                                for (String line : lore) {
                                    parsedLore.add(parseColors(line));
                                }
                                meta.setLore(parsedLore);
                            }
                            if (cmd > 0) {
                                meta.setCustomModelData(cmd);
                            }
                            item.setItemMeta(meta);
                        }
                        config.setFillerItem(slot, item);
                    }
                }
            }
        }

        // Load ammo slots
        ConfigurationSection ammoSection = cfg.getConfigurationSection("ammo-slots");
        if (ammoSection != null) {
            for (String key : ammoSection.getKeys(false)) {
                ConfigurationSection slotSection = ammoSection.getConfigurationSection(key);
                if (slotSection != null) {
                    int slot = slotSection.getInt("slot", 0);
                    String ammoId = slotSection.getString("ammo", "");
                    String name = slotSection.getString("name", "");
                    List<String> lore = slotSection.getStringList("lore");

                    if (!ammoId.isEmpty()) {
                        config.addAmmoSlot(new AmmoSwapMenu.AmmoSlotConfig(slot, ammoId, name, lore));
                    }
                }
            }
        }

        return config;
    }

    public AmmoSwapMenu.AmmoMenuConfig getMenuConfig(String gunId) {
        return menuConfigs.get(gunId);
    }

    public boolean hasMenuConfig(String gunId) {
        return menuConfigs.containsKey(gunId);
    }

    // Parse color codes (&, <#RRGGBB>, &#RRGGBB)
    private String parseColors(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        
        // Replace & color codes
        text = text.replace('&', '§');
        
        // Replace hex colors <#RRGGBB> or &#RRGGBB
        Pattern hexPattern = Pattern.compile("<#([A-Fa-f0-9]{6})>|&#([A-Fa-f0-9]{6})>");
        Matcher hexMatcher = hexPattern.matcher(text);
        StringBuffer sb = new StringBuffer();

        while(hexMatcher.find()) {
            String hex = hexMatcher.group(1) != null ? hexMatcher.group(1) : hexMatcher.group(2);
            String minecraftHex = "§x";
            char[] hexChars = hex.toCharArray();
            
            for (char c : hexChars) {
                minecraftHex = minecraftHex + "§" + c;
            }

            hexMatcher.appendReplacement(sb, minecraftHex);
        }

        hexMatcher.appendTail(sb);
        return sb.toString();
    }
}
