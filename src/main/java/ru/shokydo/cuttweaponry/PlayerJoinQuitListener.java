package ru.shokydo.cuttweaponry;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerJoinQuitListener implements Listener {
   private final PlayerDataManager manager;

   public PlayerJoinQuitListener(PlayerDataManager manager) {
      this.manager = manager;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent e) {
      this.manager.getPlayerData(e.getPlayer().getUniqueId());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.manager.getPlayerData(e.getPlayer().getUniqueId());
   }
}
