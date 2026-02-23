package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class ProtectionHandler implements Listener {
   private final CuttGuns plugin;
   private boolean undropable;
   private boolean unswapable;
   private boolean disableDefaultAttack;

   public ProtectionHandler(CuttGuns plugin) {
      this.plugin = plugin;
      this.reloadConfig();
   }

   public void reloadConfig() {
      this.undropable = this.plugin.getConfig().getBoolean("undropable", true);
      this.unswapable = this.plugin.getConfig().getBoolean("unswapable", true);
      this.disableDefaultAttack = this.plugin.getConfig().getBoolean("disable-default-attack-on-gun", true);
   }

   @EventHandler
   public void onDrop(PlayerDropItemEvent e) {
      if (this.undropable) {
         if (this.isWeapon(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", SoundCategory.PLAYERS, 0.3F, 0.5F);
         }

      }
   }

   @EventHandler
   public void onSwapHands(PlayerSwapHandItemsEvent e) {
      if (this.unswapable) {
         boolean mainHandIsWeapon = this.isWeapon(e.getMainHandItem());
         boolean offHandIsWeapon = this.isWeapon(e.getOffHandItem());
         
         // Block swap if BOTH hands have weapons (trying to swap weapons)
         if (mainHandIsWeapon && offHandIsWeapon) {
            e.setCancelled(true);
            e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", SoundCategory.PLAYERS, 0.3F, 0.5F);
            return;
         }
         
         // Allow swap if reload-key is swap (for reload)
         if ("swap".equals(this.plugin.getConfig().getString("reload-key", "swap"))) {
            return;
         }
         
         // Allow swap if ammo-swap-key is swap (for ammo swap)
         if ("swap".equals(this.plugin.getConfig().getString("ammo-swap-key", "COMMAND_ONLY"))) {
            return;
         }
         
         // Block swap if one hand has weapon (unswapable)
         if (mainHandIsWeapon || offHandIsWeapon) {
            e.setCancelled(true);
            e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", SoundCategory.PLAYERS, 0.3F, 0.5F);
         }

      }
   }

   @EventHandler
   public void onSlotChange(PlayerItemHeldEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(e.getPlayer());
      }

      if (this.unswapable) {
         if (pwd.isReloading()) {
            Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
            if (weapon != null) {
               e.setCancelled(true);
               e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", SoundCategory.PLAYERS, 0.3F, 0.5F);
            }
         }

      }
   }

   @EventHandler
   public void onInventoryClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player) {
         Player p = (Player)e.getWhoClicked();
         PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(p.getUniqueId());
         if (pwd.isZoomed() && (e.getInventory().getType() == InventoryType.PLAYER || e.getInventory().getType() == InventoryType.CRAFTING)) {
            if (Bukkit.isPrimaryThread()) {
               (new ZoomHandler(this.plugin)).forceCloseZoom(p);
            } else {
               Bukkit.getScheduler().runTask(this.plugin, () -> {
                  (new ZoomHandler(this.plugin)).forceCloseZoom(p);
               });
            }
         }

         if (e.getSlot() == 45) {
            ItemStack item = e.getCurrentItem();
            String weaponId = this.detectWeaponId(item);
            if ("dual_pistol".equals(weaponId)) {
               e.setCancelled(true);
               p.sendMessage("§c§lDual Pistol: §7Нельзя взять второй пистолет из левой руки!");
               this.plugin.debug("Dual Pistol: Blocked taking pistol from off-hand");
               return;
            }
         }

         if (this.undropable || this.unswapable) {
            if ((pwd.isReloading() || pwd.isZoomed()) && (e.getCursor() != null && this.isWeapon(e.getCursor()) || e.getCurrentItem() != null && this.isWeapon(e.getCurrentItem()))) {
               e.setCancelled(true);
               p.playSound(p.getLocation(), "minecraft:block.note_block.bass", SoundCategory.PLAYERS, 0.3F, 0.5F);
            }

         }
      }
   }

   @EventHandler
   public void onDeath(PlayerDeathEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getEntity().getUniqueId());
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(e.getEntity());
      }

   }

   @EventHandler
   public void onRespawn(PlayerRespawnEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(e.getPlayer());
      }

   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(e.getPlayer());
      }

   }

   private String detectWeaponId(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         if (meta == null) {
            return null;
         } else {
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
            return !meta.getPersistentDataContainer().has(key, PersistentDataType.STRING) ? null : (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
         }
      } else {
         return null;
      }
   }

   private boolean isWeapon(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         if (meta == null) {
            return false;
         } else {
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
            if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
               return false;
            } else {
               String gid = (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
               return this.plugin.getWeaponManager().getWeapon(gid) != null;
            }
         }
      } else {
         return false;
      }
   }
}
