package ru.shokydo.cuttguns.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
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
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());

        // Если нет оружия в руке, возвращаем пустой плейсхолдер
        if (weapon == null) {
            return emptyPlaceholder;
        }

        switch (identifier) {
            case "name":
                return weapon.getName();
            case "gun_id":
                return weapon.getId();
            case "ammo":
                return String.valueOf(pwd.getCurrentAmmo());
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
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) return null;

            Class<?> metaClass = itemMeta.getClass();

            // Получаем метод hasCustomModelData и устанавливаем доступ
            java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return null;

            // Получаем метод getCustomModelData и устанавливаем доступ
            java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int currentCMD = (int) getCustomModelData.invoke(itemMeta);

            for (Weapon weapon : plugin.getWeaponManager().getWeapons().values()) {
                if (weapon.matchesCustomModelData(currentCMD)) {
                    return weapon.getId();
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error detecting weapon: " + e.getMessage());
        }

        return null;
    }
}