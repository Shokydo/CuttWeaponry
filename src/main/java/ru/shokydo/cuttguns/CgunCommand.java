package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class CgunCommand implements CommandExecutor, TabCompleter {
    private final CuttGuns plugin;

    public CgunCommand(CuttGuns plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        if (subCommand.equals("give")) {
            return handleGiveCommand(sender, args);
        } else if (subCommand.equals("reload")) {
            plugin.reloadAll();
            sender.sendMessage(plugin.getLangManager().getMessage("commands.reload.success"));
            return true;
        } else if (subCommand.equals("lang")) {
            return handleLangCommand(sender, args);
        } else if (subCommand.equals("help") || subCommand.equals("?")) {
            sendHelp(sender);
            return true;
        } else {
            sender.sendMessage(plugin.getLangManager().getMessage("commands.error.unknown"));
            return true;
        }
    }

    private boolean handleGiveCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.usage"));
            return true;
        }

        String type = args[1].toLowerCase();

        if (type.equals("gun")) {
            return handleGiveGun(sender, args);
        } else if (type.equals("ammo")) {
            return handleGiveAmmo(sender, args);
        } else {
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.usage"));
            return true;
        }
    }

    private boolean handleGiveGun(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.gun.usage"));
            return true;
        }

        String weaponId = args[2];
        String playerName = args[3];
        Player target = Bukkit.getPlayer(playerName);

        if (target == null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player%", playerName);
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.player_not_found", placeholders));
            return true;
        }

        Weapon weapon = plugin.getWeaponManager().getWeapon(weaponId);
        if (weapon == null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%weapon%", weaponId);
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.gun.not_found", placeholders));
            return true;
        }

        target.getInventory().addItem(weapon.toItemStack());

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%weapon%", weapon.getName());
        placeholders.put("%player%", target.getName());

        target.sendMessage(plugin.getLangManager().getMessage("commands.give.gun.success_target", placeholders));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.give.gun.success", placeholders));
        return true;
    }

    private boolean handleGiveAmmo(CommandSender sender, String[] args) {
        if (args.length < 4) {
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.ammo.usage"));
            return true;
        }

        String ammoId = args[2];
        String playerName = args[3];
        int amount = 1;

        if (args.length >= 5) {
            try {
                amount = Integer.parseInt(args[4]);
                if (amount < 1) amount = 1;
            } catch (NumberFormatException e) {
                sender.sendMessage(plugin.getLangManager().getMessage("commands.give.ammo.invalid_amount"));
                return true;
            }
        }

        Player target = Bukkit.getPlayer(playerName);
        if (target == null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player%", playerName);
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.player_not_found", placeholders));
            return true;
        }

        AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoId);
        if (ammo == null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%ammo%", ammoId);
            sender.sendMessage(plugin.getLangManager().getMessage("commands.give.ammo.not_found", placeholders));
            return true;
        }

        org.bukkit.inventory.ItemStack itemStack = ammo.toItemStack();
        itemStack.setAmount(Math.min(amount, ammo.getMaxStack()));

        target.getInventory().addItem(itemStack);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%ammo%", ammo.getName());
        placeholders.put("%player%", target.getName());
        placeholders.put("%amount%", String.valueOf(amount));

        target.sendMessage(plugin.getLangManager().getMessage("commands.give.ammo.success_target", placeholders));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.give.ammo.success", placeholders));
        return true;
    }

    private boolean handleLangCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%current%", plugin.getLangManager().getCurrentLang());
            sender.sendMessage(plugin.getLangManager().getMessage("commands.lang.current", placeholders));
            return true;
        }

        String newLang = args[1].toLowerCase();
        if (!newLang.equals("en_us") && !newLang.equals("ru_ru")) {
            sender.sendMessage(plugin.getLangManager().getMessage("commands.lang.invalid"));
            return true;
        }

        plugin.getLangManager().setLanguage(newLang);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%lang%", newLang);
        sender.sendMessage(plugin.getLangManager().getMessage("commands.lang.changed", placeholders));
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.header"));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.give"));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.give_gun"));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.give_ammo"));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.reload"));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.lang"));
        sender.sendMessage(plugin.getLangManager().getMessage("commands.help.help"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.add("give");
            completions.add("reload");
            completions.add("lang");
            completions.add("help");
            return filter(completions, args[0]);
        }

        if (args.length == 2 && "give".equalsIgnoreCase(args[0])) {
            completions.add("gun");
            completions.add("ammo");
            return filter(completions, args[1]);
        }

        if (args.length == 3 && "give".equalsIgnoreCase(args[0])) {
            if ("gun".equalsIgnoreCase(args[1])) {
                completions.addAll(plugin.getWeaponManager().getWeapons().keySet());
                return filter(completions, args[2]);
            } else if ("ammo".equalsIgnoreCase(args[1])) {
                completions.addAll(plugin.getWeaponManager().getAmmoTypes().keySet());
                return filter(completions, args[2]);
            }
        }

        if (args.length == 4 && "give".equalsIgnoreCase(args[0])) {
            if ("gun".equalsIgnoreCase(args[1]) || "ammo".equalsIgnoreCase(args[1])) {
                completions.addAll(Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .collect(Collectors.toList()));
                return filter(completions, args[3]);
            }
        }

        if (args.length == 5 && "give".equalsIgnoreCase(args[0]) && "ammo".equalsIgnoreCase(args[1])) {
            completions.add("1");
            completions.add("16");
            completions.add("32");
            completions.add("64");
            return filter(completions, args[4]);
        }

        return completions;
    }

    private List<String> filter(Collection<String> source, String arg) {
        return source.stream()
                .filter(s -> s.toLowerCase().startsWith(arg.toLowerCase()))
                .collect(Collectors.toList());
    }
}