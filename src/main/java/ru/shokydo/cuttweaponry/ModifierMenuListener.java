package ru.shokydo.cuttweaponry;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class ModifierMenuListener implements Listener {
   private final CuttWeaponry plugin;

   public ModifierMenuListener(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onInventoryClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player) {
         if (e.getInventory().getHolder() instanceof ModifierMenu) {
            Player player = (Player)e.getWhoClicked();
            ModifierMenu modifierMenu = (ModifierMenu)e.getInventory().getHolder();
            CuttWeaponry var10000 = this.plugin;
            String var10001 = String.valueOf(e.getAction());
            var10000.debug("InventoryClick! Action: " + var10001 + ", Slot: " + e.getSlot() + ", ClickedInventory: " + (e.getClickedInventory() == modifierMenu.getInventory() ? "MENU" : "PLAYER"));
            int slot = e.getSlot();
            ModifierMenu.SlotConfig slotConfig = (ModifierMenu.SlotConfig)modifierMenu.getSlotConfigs().get(slot);
            boolean isModifierSlot = slotConfig != null && "modifier".equals(slotConfig.getType());
            this.plugin.debug("isModifierSlot: " + isModifierSlot + ", slotConfig: " + (slotConfig != null ? slotConfig.getType() : "null"));
            ItemStack slotItem = e.getCurrentItem();
            boolean slotHasModifier = slotItem != null && slotItem.hasItemMeta() && slotItem.getItemMeta().getPersistentDataContainer().has(new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_id"), PersistentDataType.STRING);
            ItemStack cursorItem = e.getCursor();
            String cursorModifierClass = null;
            if (cursorItem != null && cursorItem.hasItemMeta()) {
               NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_id");
               String cursorModifierId = (String)cursorItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
               if (cursorModifierId != null) {
                  Modifier cursorModifier = this.plugin.getModifierManager().getModifier(cursorModifierId);
                  if (cursorModifier != null) {
                     cursorModifierClass = cursorModifier.getModifierClass();
                  }
               }
            }

            boolean allowPickup = false;
            boolean allowPlace = false;
            if (e.getClickedInventory() == modifierMenu.getInventory()) {
               allowPickup = isModifierSlot && slotHasModifier && (e.getAction() == InventoryAction.PICKUP_ALL || e.getAction() == InventoryAction.PICKUP_ONE || e.getAction() == InventoryAction.PICKUP_HALF || e.getAction() == InventoryAction.SWAP_WITH_CURSOR || e.getAction() == InventoryAction.COLLECT_TO_CURSOR);
               allowPlace = isModifierSlot && (e.getAction() == InventoryAction.PLACE_ALL || e.getAction() == InventoryAction.PLACE_ONE || e.getAction() == InventoryAction.PLACE_SOME || e.getAction() == InventoryAction.SWAP_WITH_CURSOR);
               if (e.getAction() == InventoryAction.SWAP_WITH_CURSOR && cursorModifierClass != null && slotConfig != null && !cursorModifierClass.equals(slotConfig.getModifierClass())) {
                  player.sendMessage("§cThis modifier doesn't fit in this slot!");
                  e.setCancelled(true);
                  this.plugin.debug("Cancelled SWAP: modifier class mismatch (" + cursorModifierClass + " != " + slotConfig.getModifierClass() + ")");
                  return;
               }

               if (allowPickup) {
                  this.plugin.debug("Allowing pickup modifier from slot");
               } else {
                  if (!allowPlace) {
                     e.setCancelled(true);
                     this.plugin.debug("Cancelled click in menu (action not allowed)");
                     return;
                  }

                  this.plugin.debug("Allowing place modifier in slot");
               }
            }

            if (isModifierSlot && allowPlace) {
               this.plugin.debug("PLACE action in modifier slot, calling handlePlaceItem");
               this.handlePlaceItem(e, player, modifierMenu);
            } else if (isModifierSlot && allowPickup) {
               this.plugin.debug("PICKUP action in modifier slot, calling handlePickupItem");
               this.handlePickupItem(e, player, modifierMenu);
            } else if (slotConfig != null && "info".equals(slotConfig.getType())) {
               this.handleInfoClick(player, modifierMenu);
            } else {
               this.plugin.debug("No matching action");
            }
         }
      }
   }

   private void handlePlaceItem(InventoryClickEvent e, Player player, ModifierMenu menu) {
      ItemStack cursor = e.getCursor();
      if (cursor != null && cursor.hasItemMeta()) {
         ItemMeta meta = cursor.getItemMeta();
         NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_id");
         String modifierId = (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
         this.plugin.debug("handlePlaceItem: modifierId=" + modifierId);
         if (modifierId == null) {
            this.plugin.debug("handlePlaceItem: not a modifier");
         } else {
            int slot = e.getSlot();
            ModifierMenu.SlotConfig slotConfig = (ModifierMenu.SlotConfig)menu.getSlotConfigs().get(slot);
            if (slotConfig != null && "modifier".equals(slotConfig.getType())) {
               String requiredClass = slotConfig.getModifierClass();
               if (requiredClass != null && !requiredClass.isEmpty()) {
                  this.plugin.debug("handlePlaceItem: requiredClass=" + requiredClass);
                  Modifier modifier = this.plugin.getModifierManager().getModifier(modifierId);
                  if (modifier == null) {
                     this.plugin.debug("handlePlaceItem: modifier not found");
                     player.sendMessage("§cModifier not found!");
                  } else if (!modifier.getModifierClass().equalsIgnoreCase(requiredClass)) {
                     CuttWeaponry var10000 = this.plugin;
                     String var10001 = modifier.getModifierClass();
                     var10000.debug("handlePlaceItem: modifier class mismatch (" + var10001 + " != " + requiredClass + ")");
                     player.sendMessage("§cThis modifier doesn't fit in this slot!");
                     e.setCancelled(true);
                  } else if (!modifier.canApplyTo(menu.getGunId())) {
                     this.plugin.debug("handlePlaceItem: cannot apply to this gun (" + modifierId + " for " + menu.getGunId() + ")");
                     player.sendMessage("§cThis modifier cannot be applied to this weapon!");
                     e.setCancelled(true);
                  } else {
                     this.plugin.debug("handlePlaceItem: installing modifier");
                     menu.setInstalledModifier(requiredClass, modifierId);
                     this.applyVisualPreset(player, menu.getGunId());

                     // Update menu's weaponItem to match the player's hand (with visual preset)
                     menu.updateWeaponItemFromPlayer(player);

                     // Wait for Minecraft to process the swap, then reopen menu
                     Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                        this.plugin.debug("handlePlaceItem: clearing cursor");
                        e.setCursor((ItemStack)null);
                        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                           this.plugin.debug("handlePlaceItem: reopening menu now");
                           menu.open();
                        }, 2L);
                     }, 2L);
                  }
               } else {
                  this.plugin.debug("handlePlaceItem: no modifier class for slot");
               }
            } else {
               this.plugin.debug("handlePlaceItem: not a modifier slot");
            }
         }
      } else {
         this.plugin.debug("handlePlaceItem: cursor is null or no meta");
      }
   }

   private void handlePickupItem(InventoryClickEvent e, Player player, ModifierMenu menu) {
      ItemStack clickedItem = e.getCurrentItem();
      if (clickedItem != null && clickedItem.hasItemMeta()) {
         int slot = e.getSlot();
         ModifierMenu.SlotConfig slotConfig = (ModifierMenu.SlotConfig)menu.getSlotConfigs().get(slot);
         if (slotConfig != null && "modifier".equals(slotConfig.getType())) {
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_id");
            String modifierId = (String)clickedItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (modifierId == null) {
               this.plugin.debug("handlePickupItem: no modifier_id in item");
            } else {
               this.plugin.debug("handlePickupItem: modifierId=" + modifierId);
               String modifierClass = slotConfig.getModifierClass();
               if (modifierClass != null && !modifierClass.isEmpty()) {
                  // Remove modifier from NBT immediately
                  menu.setInstalledModifier(modifierClass, (String)null);
                  this.applyVisualPreset(player, menu.getGunId());
                  
                  // Update menu's weaponItem to match the player's hand (with visual preset)
                  menu.updateWeaponItemFromPlayer(player);
                  
                  this.plugin.debug("handlePickupItem: removed modifier from NBT");

                  // Wait for Minecraft to process the pickup (item goes to cursor/inventory), then reopen menu
                  Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                     this.plugin.debug("handlePickupItem: reopening menu now");
                     menu.open();
                  }, 5L);
                  this.plugin.debug("handlePickupItem: done, reopening menu in 5 ticks");
               } else {
                  this.plugin.debug("handlePickupItem: no modifier class for slot");
               }
            }
         } else {
            this.plugin.debug("handlePickupItem: not a modifier slot");
         }
      } else {
         this.plugin.debug("handlePickupItem: clickedItem is null or no meta");
      }
   }

   private void applyVisualPreset(Player player, String gunId) {
      ItemStack mainHandWeapon = player.getInventory().getItemInMainHand();
      if (mainHandWeapon != null && mainHandWeapon.hasItemMeta()) {
         Map<String, String> modifiers = new HashMap();
         Iterator var5 = Arrays.asList("scope", "barrel", "magazine", "muzzle", "stock", "battery", "cooling").iterator();

         while(var5.hasNext()) {
            String slot = (String)var5.next();
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_" + slot);
            String modifierId = (String)mainHandWeapon.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (modifierId != null && !modifierId.isEmpty()) {
               modifiers.put(slot, modifierId);
            }
         }

         this.applyVisualPresetToInventory(player, gunId, modifiers);
      }
   }

   private void applyVisualPresetToInventory(Player player, String gunId, Map<String, String> modifiers) {
      ItemStack mainHand = player.getInventory().getItemInMainHand();
      if (mainHand != null && mainHand.hasItemMeta()) {
         NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
         String mainHandGunId = (String)mainHand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
         if (gunId.equals(mainHandGunId)) {
            this.plugin.getModifierManager().applyVisualPreset(player, gunId, modifiers);
         }
      }

      ItemStack offHand = player.getInventory().getItemInOffHand();
      if (offHand != null && offHand.hasItemMeta()) {
         NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
         String offHandGunId = (String)offHand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
         if (gunId.equals(offHandGunId)) {
            this.plugin.getModifierManager().applyVisualPreset(player, gunId, modifiers);
         }
      }

      for(int i = 0; i < player.getInventory().getSize(); ++i) {
         ItemStack item = player.getInventory().getItem(i);
         if (item != null && item.hasItemMeta()) {
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
            String itemGunId = (String)item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (gunId.equals(itemGunId)) {
               this.plugin.getModifierManager().applyVisualPresetForItem(item, gunId, modifiers);
            }
         }
      }

   }

   private void handleInfoClick(Player player, ModifierMenu menu) {
      String var10001 = menu.getGunId();
      player.sendMessage("§7" + var10001 + " §8- §a" + this.plugin.getModifierManager().getModifiers().size() + " §7modifiers available");
   }

   @EventHandler
   public void onInventoryClose(InventoryCloseEvent e) {
      if (e.getInventory().getHolder() instanceof ModifierMenu) {
         Player player = (Player)e.getPlayer();
         ModifierMenu menu = (ModifierMenu)e.getInventory().getHolder();
         
         // Clear cursor and restore weapon after menu close
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            player.setItemOnCursor(null);
            menu.updatePlayerWeapon(player);
            this.plugin.debug("onInventoryClose: cleared cursor and restored weapon for " + player.getName());
         }, 1L);
      }
   }
}
