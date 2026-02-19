package ru.shokydo.cuttguns.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.inventory.meta.ItemMeta;

import ru.shokydo.cuttguns.CuttGuns;
import ru.shokydo.cuttguns.Weapon;
import ru.shokydo.cuttguns.AmmoType;
import ru.shokydo.cuttguns.PlayerWeaponData;

import java.util.UUID;

public class CuttGunsExpansion extends PlaceholderExpansion {
    private final CuttGuns plugin;
    private final String emptyPlaceholder;

    public CuttGunsExpansion(CuttGuns plugin, String emptyPlaceholder) {
        this.plugin = plugin;
        this.emptyPlaceholder = emptyPlaceholder;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String getIdentifier() {
        return "cgun";
    }

    @Override
    public String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, String identifier) {
        if (!(offlinePlayer instanceof Player)) {
            return emptyPlaceholder;
        }

        Player player = (Player) offlinePlayer;

        // Обработка текущего оружия в руке
        if (identifier.startsWith("current_")) {
            return handleCurrentWeapon(player, identifier.substring(8));
        }

        // Обработка оружия в слотах хотбара
        if (identifier.startsWith("slot") && identifier.contains("_")) {
            int slot = 0;
            try {
                slot = Integer.parseInt(identifier.substring(4, 5)) - 1;
                if (slot < 0 || slot > 8) return emptyPlaceholder;
            } catch (NumberFormatException e) {
                return emptyPlaceholder;
            }
            return handleSlotWeapon(player, slot, identifier.substring(6));
        }

        return emptyPlaceholder;
    }

    private String handleCurrentWeapon(Player player, String identifier) {
        // Получаем текущий предмет в руке и определяем оружие по нему (динамически)
        org.bukkit.inventory.ItemStack held = player.getInventory().getItemInMainHand();
        String weaponId = detectWeaponId(held);
        if (weaponId == null) return emptyPlaceholder;
        Weapon weapon = plugin.getWeaponManager().getWeapon(weaponId);
        if (weapon == null) return emptyPlaceholder;

        switch (identifier) {
            case "name":
                return weapon.getName();
            case "gun_id":
                return weapon.getId();
            case "ammo":
                // Текущее количество патронов — берем из PlayerDataManager по игроку/оружию
                return String.valueOf(plugin.getPlayerDataManager().getCurrentAmmo(player));
            case "max_ammo":
                return String.valueOf(weapon.getAmmoConfig().getMaxAmmo());
            case "have_ammo":
                return String.valueOf(plugin.getPlayerDataManager().getTotalAmmoCount(player, weapon));
            case "ammo_name":
                String ammoName = plugin.getPlayerDataManager().getCurrentAmmoName(player, weapon);
                return (ammoName != null && !ammoName.isEmpty()) ? ammoName : emptyPlaceholder;
            default:
                return emptyPlaceholder;
        }
    }

    private String handleSlotWeapon(Player player, int slot, String identifier) {
        org.bukkit.inventory.ItemStack item = player.getInventory().getItem(slot);
        String weaponId = detectWeaponId(item);

        if (weaponId == null) {
            return emptyPlaceholder;
        }

        Weapon weapon = plugin.getWeaponManager().getWeapon(weaponId);
        if (weapon == null) {
            return emptyPlaceholder;
        }

        // Получаем данные о текущем состоянии оружия в этом слоте
        PlayerWeaponData slotPwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (!slotPwd.getCurrentWeaponId().equals(weaponId)) {
            // Если оружие в слоте не активно, нужно получить информацию из хранилища
            slotPwd = new PlayerWeaponData(player.getUniqueId());
            slotPwd.setCurrentWeaponId(weaponId);
            slotPwd.setCurrentAmmo(weapon.getAmmoConfig().getMaxAmmo());
        }

        switch (identifier) {
            case "name":
                return weapon.getName();
            case "gun_id":
                return weapon.getId();
            case "ammo":
                return String.valueOf(slotPwd.getCurrentAmmo());
            case "max_ammo":
                return String.valueOf(weapon.getAmmoConfig().getMaxAmmo());
            case "have_ammo":
                return String.valueOf(plugin.getPlayerDataManager().getTotalAmmoCount(player, weapon));
            case "ammo_name":
                String ammoName = plugin.getPlayerDataManager().getCurrentAmmoName(player, weapon);
                return (ammoName != null && !ammoName.isEmpty()) ? ammoName : emptyPlaceholder;
            default:
                return emptyPlaceholder;
        }
    }

    private String detectWeaponId(org.bukkit.inventory.ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        try {
            ItemMeta meta = item.getItemMeta();
            if (meta == null) return null;
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
            if (meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
                return meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error detecting weapon: " + e.getMessage());
        }
        return null;
    }
}