package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AmmoSwapMenu implements InventoryHolder {
    private final CuttWeaponry plugin;
    private final Player player;
    private final String weaponId;
    private Inventory inventory;
    private AmmoMenuConfig menuConfig;

    public AmmoSwapMenu(CuttWeaponry plugin, Player player, String weaponId) {
        this.plugin = plugin;
        this.player = player;
        this.weaponId = weaponId;
        this.menuConfig = plugin.getAmmoMenuConfig(weaponId);
    }

    public void open() {
        if (menuConfig == null) {
            player.sendMessage("§cNo ammo menu configured for this weapon!");
            plugin.debug("No ammo menu config found for weapon: " + weaponId);
            return;
        }

        inventory = Bukkit.createInventory(this, menuConfig.getSize(), menuConfig.getTitle());
        fillInventory();
        player.openInventory(inventory);
    }

    private void fillInventory() {
        // Fill with filler items first
        for (int i = 0; i < inventory.getSize(); i++) {
            if (menuConfig.getFillerItem(i) != null) {
                inventory.setItem(i, menuConfig.getFillerItem(i));
            }
        }

        // Place ammo items
        for (AmmoSlotConfig slotConfig : menuConfig.getAmmoSlots()) {
            ItemStack item = createAmmoItem(slotConfig);
            if (item != null) {
                inventory.setItem(slotConfig.getSlot(), item);
            }
        }
    }

    private ItemStack createAmmoItem(AmmoSlotConfig slotConfig) {
        AmmoType ammo = plugin.getWeaponManager().getAmmoType(slotConfig.getAmmoId());
        if (ammo == null) {
            plugin.debug("Ammo type not found: " + slotConfig.getAmmoId());
            return null;
        }

        ItemStack item = ammo.toItemStack();
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            // Set custom name and lore from config with color parsing
            if (!slotConfig.getName().isEmpty()) {
                meta.setDisplayName(parseColors(slotConfig.getName()));
            }
            if (!slotConfig.getLore().isEmpty()) {
                List<String> parsedLore = new ArrayList<>();
                for (String line : slotConfig.getLore()) {
                    parsedLore.add(parseColors(line));
                }
                meta.setLore(parsedLore);
            }

            // Store ammo ID in PersistentDataContainer
            NamespacedKey key = new NamespacedKey(plugin, "ammo_id");
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, slotConfig.getAmmoId());

            item.setItemMeta(meta);
        }

        return item;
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

    public void handleClick(InventoryClickEvent e) {
        e.setCancelled(true);
        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        ItemMeta meta = clicked.getItemMeta();
        NamespacedKey key = new NamespacedKey(plugin, "ammo_id");
        String ammoId = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (ammoId == null) return;

        // Validate ammo type for this weapon
        Weapon weapon = plugin.getWeaponManager().getWeapon(weaponId);
        if (weapon == null || !weapon.isAmmoTypeValid(ammoId)) {
            player.sendMessage("§cThis ammo is not compatible with your weapon!");
            return;
        }

        // Check if selected ammo is the same as current
        String currentSelectedAmmo = plugin.getPlayerDataManager().getSelectedAmmoType(player, weaponId);
        if (ammoId.equals(currentSelectedAmmo)) {
            player.sendMessage("§eThis ammo type is already selected!");
            return;
        }

        // Get current ammo count before changing type
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        int currentAmmo = pwd.getCurrentAmmo();
        
        // If no selected ammo, use weapon's default-type
        if (currentSelectedAmmo == null) {
            currentSelectedAmmo = weapon.getAmmoConfig().getDefaultType();
            if (currentSelectedAmmo != null) {
                plugin.debug("AmmoSwap: Using weapon default-type: " + currentSelectedAmmo);
            }
        }
        
        // If still null, try to detect from inventory
        if (currentSelectedAmmo == null && currentAmmo > 0) {
            for (String ammoTypeId : weapon.getAmmoConfig().getAmmoTypes()) {
                AmmoType ammoType = plugin.getWeaponManager().getAmmoType(ammoTypeId);
                if (ammoType != null) {
                    for (ItemStack item : player.getInventory().getContents()) {
                        if (item != null && item.hasItemMeta() && 
                            item.getType() == ammoType.getMaterial() &&
                            item.getItemMeta().hasCustomModelData() &&
                            item.getItemMeta().getCustomModelData() == ammoType.getCustomModelData()) {
                            currentSelectedAmmo = ammoTypeId;
                            plugin.debug("AmmoSwap: Detected current ammo type from inventory: " + currentSelectedAmmo);
                            break;
                        }
                    }
                }
                if (currentSelectedAmmo != null) break;
            }
        }
        
        String finalCurrentSelectedAmmo = currentSelectedAmmo;
        
        plugin.debug("AmmoSwap: player=" + player.getName() + ", weaponId=" + weaponId);
        plugin.debug("AmmoSwap: currentAmmo=" + currentAmmo + ", currentSelectedAmmo=" + finalCurrentSelectedAmmo);
        
        // Give player the remaining ammo from the magazine (using currently selected ammo type)
        if (currentAmmo > 0 && finalCurrentSelectedAmmo != null) {
            AmmoType currentAmmoType = plugin.getWeaponManager().getAmmoType(finalCurrentSelectedAmmo);
            
            if (currentAmmoType != null) {
                ItemStack ammoStack = currentAmmoType.toItemStack();
                ammoStack.setAmount(currentAmmo);
                player.getInventory().addItem(ammoStack);
                player.sendMessage("§7Returned " + currentAmmo + " rounds to inventory");
                plugin.debug("AmmoSwap: Returned " + currentAmmo + " rounds of " + finalCurrentSelectedAmmo);
            } else {
                plugin.debug("AmmoSwap: AmmoType not found for " + finalCurrentSelectedAmmo);
            }
        } else {
            plugin.debug("AmmoSwap: Not returning ammo (currentAmmo=" + currentAmmo + ", selectedAmmo=" + finalCurrentSelectedAmmo + ")");
        }

        // Set selected ammo for this weapon
        plugin.getPlayerDataManager().setSelectedAmmoType(player, weaponId, ammoId);
        
        // Unload weapon (set ammo to 0) using PlayerDataManager
        plugin.debug("AmmoSwap: Unloading weapon via PlayerDataManager: setting ammo from " + currentAmmo + " to 0");
        plugin.getPlayerDataManager().setCurrentAmmo(player, 0);
        plugin.debug("AmmoSwap: After setCurrentAmmo(0), currentAmmo=" + plugin.getPlayerDataManager().getCurrentAmmo(player));
        pwd.setReloading(false);
        
        // Update weapon NBT to clear current ammo UUID
        ItemStack weaponItem = player.getInventory().getItemInMainHand();
        if (weaponItem != null && weaponItem.hasItemMeta()) {
            NamespacedKey uuidKey = new NamespacedKey(plugin, "ammo_uuid");
            weaponItem.getItemMeta().getPersistentDataContainer().remove(uuidKey);
        }
        
        player.sendMessage("§aSelected ammo type: " + ammoId);
        player.closeInventory();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public static class AmmoMenuConfig {
        private final int size;
        private final String title;
        private final Map<Integer, ItemStack> fillerItems = new HashMap<>();
        private final List<AmmoSlotConfig> ammoSlots = new ArrayList<>();

        public AmmoMenuConfig(int size, String title) {
            this.size = size;
            this.title = title;
        }

        public int getSize() {
            return size;
        }

        public String getTitle() {
            return title;
        }

        public void setFillerItem(int slot, ItemStack item) {
            fillerItems.put(slot, item);
        }

        public ItemStack getFillerItem(int slot) {
            return fillerItems.get(slot);
        }

        public void addAmmoSlot(AmmoSlotConfig config) {
            ammoSlots.add(config);
        }

        public List<AmmoSlotConfig> getAmmoSlots() {
            return ammoSlots;
        }
    }

    public static class AmmoSlotConfig {
        private final int slot;
        private final String ammoId;
        private final String name;
        private final List<String> lore;

        public AmmoSlotConfig(int slot, String ammoId, String name, List<String> lore) {
            this.slot = slot;
            this.ammoId = ammoId;
            this.name = name;
            this.lore = lore;
        }

        public int getSlot() {
            return slot;
        }

        public String getAmmoId() {
            return ammoId;
        }

        public String getName() {
            return name;
        }

        public List<String> getLore() {
            return lore;
        }
    }

    public static class SlotConfig {
        private final String type; // "filler" or "ammo"
        private final int slot;
        private final String ammoId;
        private final String name;
        private final List<String> lore;
        private final Material material;
        private final int customModelData;

        public SlotConfig(String type, int slot, String ammoId, String name, List<String> lore, Material material, int customModelData) {
            this.type = type;
            this.slot = slot;
            this.ammoId = ammoId;
            this.name = name;
            this.lore = lore;
            this.material = material;
            this.customModelData = customModelData;
        }

        public String getType() {
            return type;
        }

        public int getSlot() {
            return slot;
        }

        public String getAmmoId() {
            return ammoId;
        }

        public String getName() {
            return name;
        }

        public List<String> getLore() {
            return lore;
        }

        public Material getMaterial() {
            return material;
        }

        public int getCustomModelData() {
            return customModelData;
        }
    }
}
