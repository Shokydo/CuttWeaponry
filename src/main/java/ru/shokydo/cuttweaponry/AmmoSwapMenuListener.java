package ru.shokydo.cuttweaponry;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public class AmmoSwapMenuListener implements Listener {
    private final CuttWeaponry plugin;

    public AmmoSwapMenuListener(CuttWeaponry plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        InventoryHolder holder = e.getInventory().getHolder();
        if (holder instanceof AmmoSwapMenu) {
            AmmoSwapMenu menu = (AmmoSwapMenu) holder;
            menu.handleClick(e);
        }
    }
}
