package ru.shokydo.cuttweaponry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class CwpCommand implements CommandExecutor, TabCompleter {
   private final CuttWeaponry plugin;

   public CwpCommand(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0) {
         this.sendHelp(sender);
         return true;
      } else {
         String subCommand = args[0].toLowerCase();
         if (subCommand.equals("give")) {
            return this.handleGiveCommand(sender, args);
         } else if (subCommand.equals("reload")) {
            this.plugin.reloadAll();
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.reload.success"));
            return true;
         } else if (subCommand.equals("lang")) {
            return this.handleLangCommand(sender, args);
         } else if (subCommand.equals("modifiers")) {
            return this.handleModifiersCommand(sender, args);
         } else if (subCommand.equals("ammoswap")) {
            return this.handleAmmoSwapCommand(sender, args);
         } else if (!subCommand.equals("help") && !subCommand.equals("?")) {
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.error.unknown"));
            return true;
         } else {
            this.sendHelp(sender);
            return true;
         }
      }
   }

   private boolean handleGiveCommand(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.usage"));
         return true;
      } else {
         String type = args[1].toLowerCase();
         if (type.equals("gun")) {
            return this.handleGiveGun(sender, args);
         } else if (type.equals("ammo")) {
            return this.handleGiveAmmo(sender, args);
         } else if (type.equals("modifier")) {
            return this.handleGiveModifier(sender, args);
         } else {
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.usage"));
            return true;
         }
      }
   }

   private boolean handleGiveGun(CommandSender sender, String[] args) {
      if (args.length < 4) {
         sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.gun.usage"));
         return true;
      } else {
         String weaponId = args[2];
         String playerName = args[3];
         Player target = Bukkit.getPlayer(playerName);
         if (target == null) {
            Map<String, String> placeholders = new HashMap();
            placeholders.put("%player%", playerName);
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.player_not_found", placeholders));
            return true;
         } else {
            Weapon weapon = this.plugin.getWeaponManager().getWeapon(weaponId);
            HashMap placeholders;
            if (weapon == null) {
               placeholders = new HashMap();
               placeholders.put("%weapon%", weaponId);
               sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.gun.not_found", placeholders));
               return true;
            } else {
               target.getInventory().addItem(new ItemStack[]{weapon.toItemStack()});
               placeholders = new HashMap();
               placeholders.put("%weapon%", weapon.getName());
               placeholders.put("%player%", target.getName());
               target.sendMessage(this.plugin.getLangManager().getMessage("commands.give.gun.success_target", placeholders));
               sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.gun.success", placeholders));
               return true;
            }
         }
      }
   }

   private boolean handleGiveAmmo(CommandSender sender, String[] args) {
      if (args.length < 4) {
         sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.ammo.usage"));
         return true;
      } else {
         String ammoId = args[2];
         String playerName = args[3];
         int amount = 1;
         if (args.length >= 5) {
            try {
               amount = Integer.parseInt(args[4]);
               if (amount < 1) {
                  amount = 1;
               }
            } catch (NumberFormatException var10) {
               sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.ammo.invalid_amount"));
               return true;
            }
         }

         Player target = Bukkit.getPlayer(playerName);
         if (target == null) {
            Map<String, String> placeholders = new HashMap();
            placeholders.put("%player%", playerName);
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.player_not_found", placeholders));
            return true;
         } else {
            AmmoType ammo = this.plugin.getWeaponManager().getAmmoType(ammoId);
            if (ammo == null) {
               Map<String, String> placeholders = new HashMap();
               placeholders.put("%ammo%", ammoId);
               sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.ammo.not_found", placeholders));
               return true;
            } else {
               ItemStack itemStack = ammo.toItemStack();
               itemStack.setAmount(Math.min(amount, ammo.getMaxStack()));
               target.getInventory().addItem(new ItemStack[]{itemStack});
               Map<String, String> placeholders = new HashMap();
               placeholders.put("%ammo%", ammo.getName());
               placeholders.put("%player%", target.getName());
               placeholders.put("%amount%", String.valueOf(amount));
               target.sendMessage(this.plugin.getLangManager().getMessage("commands.give.ammo.success_target", placeholders));
               sender.sendMessage(this.plugin.getLangManager().getMessage("commands.give.ammo.success", placeholders));
               return true;
            }
         }
      }
   }

   private boolean handleLangCommand(CommandSender sender, String[] args) {
      if (args.length < 2) {
         Map<String, String> placeholders = new HashMap();
         placeholders.put("%current%", this.plugin.getLangManager().getCurrentLang());
         sender.sendMessage(this.plugin.getLangManager().getMessage("commands.lang.current", placeholders));
         return true;
      } else {
         String newLang = args[1].toLowerCase();
         if (!newLang.equals("en_us") && !newLang.equals("ru_ru")) {
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.lang.invalid"));
            return true;
         } else {
            this.plugin.getLangManager().setLanguage(newLang);
            Map<String, String> placeholders = new HashMap();
            placeholders.put("%lang%", newLang);
            sender.sendMessage(this.plugin.getLangManager().getMessage("commands.lang.changed", placeholders));
            return true;
         }
      }
   }

   private void sendHelp(CommandSender sender) {
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.header"));
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.give"));
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.give_gun"));
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.give_ammo"));
      sender.sendMessage("§6/cwp give modifier §7<class> <modifier_id> <player> §8- §7Give modifier to player");
      sender.sendMessage("§6/cwp modifiers §8- §7Open modifier menu for weapon in hand");
      sender.sendMessage("§6/cwp ammoswap §8- §7Open ammo selection menu for weapon in hand");
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.reload"));
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.lang"));
      sender.sendMessage(this.plugin.getLangManager().getMessage("commands.help.help"));
   }

   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      List<String> completions = new ArrayList();
      if (args.length == 1) {
         completions.add("give");
         completions.add("reload");
         completions.add("lang");
         completions.add("modifiers");
         completions.add("ammoswap");
         completions.add("help");
         return this.filter(completions, args[0]);
      } else if (args.length == 2 && "give".equalsIgnoreCase(args[0])) {
         completions.add("gun");
         completions.add("ammo");
         completions.add("modifier");
         return this.filter(completions, args[1]);
      } else {
         Iterator var7;
         Modifier modifier;
         if (args.length == 3 && "give".equalsIgnoreCase(args[0])) {
            if ("gun".equalsIgnoreCase(args[1])) {
               completions.addAll(this.plugin.getWeaponManager().getWeapons().keySet());
               return this.filter(completions, args[2]);
            }

            if ("ammo".equalsIgnoreCase(args[1])) {
               completions.addAll(this.plugin.getWeaponManager().getAmmoTypes().keySet());
               return this.filter(completions, args[2]);
            }

            if ("modifier".equalsIgnoreCase(args[1])) {
               Set<String> classes = new HashSet();
               var7 = this.plugin.getModifierManager().getModifiers().values().iterator();

               while(var7.hasNext()) {
                  modifier = (Modifier)var7.next();
                  classes.add(modifier.getModifierClass());
               }

               completions.addAll(classes);
               return this.filter(completions, args[2]);
            }
         }

         if (args.length == 4 && "give".equalsIgnoreCase(args[0])) {
            if ("gun".equalsIgnoreCase(args[1]) || "ammo".equalsIgnoreCase(args[1])) {
               completions.addAll((Collection)Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()));
               return this.filter(completions, args[3]);
            }

            if ("modifier".equalsIgnoreCase(args[1])) {
               String selectedClass = args[2];
               var7 = this.plugin.getModifierManager().getModifiers().values().iterator();

               while(var7.hasNext()) {
                  modifier = (Modifier)var7.next();
                  if (modifier.getModifierClass().equalsIgnoreCase(selectedClass)) {
                     completions.add(modifier.getId());
                  }
               }

               return this.filter(completions, args[3]);
            }
         }

         if (args.length == 5 && "give".equalsIgnoreCase(args[0])) {
            if ("ammo".equalsIgnoreCase(args[1])) {
               completions.add("1");
               completions.add("16");
               completions.add("32");
               completions.add("64");
               return this.filter(completions, args[4]);
            }

            if ("modifier".equalsIgnoreCase(args[1])) {
               completions.addAll((Collection)Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()));
               return this.filter(completions, args[4]);
            }
         }

         if (args.length == 2 && "modifiers".equalsIgnoreCase(args[0])) {
            return completions;
         } else {
            return completions;
         }
      }
   }

   private List<String> filter(Collection<String> source, String arg) {
      return (List)source.stream().filter((s) -> {
         return s.toLowerCase().startsWith(arg.toLowerCase());
      }).collect(Collectors.toList());
   }

   private boolean handleGiveModifier(CommandSender sender, String[] args) {
      if (args.length < 5) {
         sender.sendMessage("§cUsage: /cwp give modifier <class> <modifier_id> <player>");
         sender.sendMessage("§eAvailable modifiers: " + String.join(", ", this.plugin.getModifierManager().getModifiers().keySet()));
         return true;
      } else {
         String modifierClass = args[2];
         String modifierId = args[3];
         String playerName = args[4];
         Player target = Bukkit.getPlayer(playerName);
         if (target == null) {
            sender.sendMessage("§cPlayer not found: " + playerName);
            return true;
         } else {
            // Debug: list all available modifiers
            this.plugin.debug("Available modifiers: " + this.plugin.getModifierManager().getModifiers().keySet());
            this.plugin.debug("Looking for modifier: " + modifierId + " in class: " + modifierClass);
            
            Modifier modifier = this.plugin.getModifierManager().getModifier(modifierId);
            if (modifier == null) {
               sender.sendMessage("§cModifier not found: " + modifierId);
               sender.sendMessage("§eAvailable modifiers: " + String.join(", ", this.plugin.getModifierManager().getModifiers().keySet()));
               return true;
            } else {
               this.plugin.debug("Found modifier: " + modifier.getId() + " class=" + modifier.getModifierClass());
               
               if (!modifier.getModifierClass().equalsIgnoreCase(modifierClass)) {
                  String var10001 = modifier.getModifierClass();
                  sender.sendMessage("§cModifier class mismatch! Expected: " + var10001 + ", got: " + modifierClass);
                  return true;
               } else {
                  target.getInventory().addItem(new ItemStack[]{modifier.toItemStack()});
                  sender.sendMessage("§aGiven modifier §6" + modifierId + " §ato §6" + playerName);
                  target.sendMessage("§aYou received modifier: §6" + modifier.getName());
                  return true;
               }
            }
         }
      }
   }

   private boolean handleModifiersCommand(CommandSender sender, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("§cOnly players can use this command!");
         return true;
      } else {
         ItemStack weaponItem = player.getInventory().getItemInMainHand();
         if (weaponItem != null && weaponItem.hasItemMeta()) {
            NamespacedKey key = new NamespacedKey(this.plugin, "gun_id");
            String gunId = (String)weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (gunId != null && !gunId.isEmpty()) {
               if (!this.plugin.getConfig().getBoolean("modifiers-enabled", true)) {
                  sender.sendMessage("§cModifiers are disabled!");
                  return true;
               } else {
                  Weapon weapon = this.plugin.getWeaponManager().getWeapon(gunId);
                  if (weapon == null) {
                     sender.sendMessage("§cWeapon not found: " + gunId);
                     return true;
                  } else {
                     ModifierMenu menu = new ModifierMenu(this.plugin, player, gunId, weaponItem);
                     menu.open();
                     return true;
                  }
               }
            } else {
               sender.sendMessage("§cYou must hold a valid weapon!");
               return true;
            }
         } else {
            sender.sendMessage("§cYou must hold a weapon in your main hand!");
            return true;
         }
      }
   }

   private boolean handleAmmoSwapCommand(CommandSender sender, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("§cOnly players can use this command!");
         return true;
      } else {
         // Only allow ammo swap in SURVIVAL and ADVENTURE mode
         if (player.getGameMode() != org.bukkit.GameMode.SURVIVAL && 
             player.getGameMode() != org.bukkit.GameMode.ADVENTURE) {
            sender.sendMessage("§cAmmo swap is only available in Survival and Adventure mode!");
            return true;
         }
         
         ItemStack weaponItem = player.getInventory().getItemInMainHand();
         if (weaponItem != null && weaponItem.hasItemMeta()) {
            NamespacedKey key = new NamespacedKey(this.plugin, "gun_id");
            String gunId = (String)weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (gunId != null && !gunId.isEmpty()) {
               if (!this.plugin.getConfig().getBoolean("more-ammo", false)) {
                  sender.sendMessage("§cAmmo swap is disabled!");
                  return true;
               } else {
                  Weapon weapon = this.plugin.getWeaponManager().getWeapon(gunId);
                  if (weapon == null) {
                     sender.sendMessage("§cWeapon not found: " + gunId);
                     return true;
                  } else if (weapon.getAmmoConfig().getAmmoTypes().size() <= 1) {
                     sender.sendMessage("§cThis weapon only supports one ammo type!");
                     return true;
                  } else {
                     AmmoSwapMenu menu = new AmmoSwapMenu(this.plugin, player, gunId);
                     menu.open();
                     return true;
                  }
               }
            } else {
               sender.sendMessage("§cYou must hold a valid weapon!");
               return true;
            }
         } else {
            sender.sendMessage("§cYou must hold a weapon in your main hand!");
            return true;
         }
      }
   }
}
