package com.github.whuttiphat.generator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GeneratorPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {
    private GeneratorManager generatorManager;
    private GeneratorListener listener;

    @Override
    public void onEnable() {
        generatorManager = new GeneratorManager(this);

        listener = new GeneratorListener(this);
        getServer().getPluginManager().registerEvents(listener, this);

        if (getCommand("generator") != null) {
            getCommand("generator").setExecutor(this);
            getCommand("generator").setTabCompleter(this);
        }

        // Register custom shaped recipe: plus of Levers with Redstone Block in center
        NamespacedKey recipeKey = new NamespacedKey(this, "generator_recipe");
        Bukkit.removeRecipe(recipeKey);
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, generatorManager.createGeneratorItem(1));
        recipe.shape(
            " L ",
            "LRL",
            " L "
        );
        recipe.setIngredient('L', Material.LEVER);
        recipe.setIngredient('R', Material.REDSTONE_BLOCK);
        Bukkit.addRecipe(recipe);

        getLogger().info("Generator plugin enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (generatorManager != null) {
            generatorManager.saveGenerators();
        }
        getLogger().info("Generator plugin disabled.");
    }

    public GeneratorManager getGeneratorManager() {
        return generatorManager;
    }

    public GeneratorListener getListener() {
        return listener;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("generator.admin")) {
            sender.sendMessage("§cYou do not have permission to use this command.");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§e--- Generator Help ---");
            sender.sendMessage("§e/generator give <player> [amount] §7- Give generator item");
            sender.sendMessage("§e/generator list                  §7- List all generators");
            sender.sendMessage("§e/generator breakall              §7- Break all generators");
            return true;
        }

        String sub = args[0].toLowerCase();
        if (sub.equals("give")) {
            if (args.length < 2) {
                sender.sendMessage("§cUsage: /generator give <player> [amount]");
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage("§cPlayer not found: " + args[1]);
                return true;
            }

            int amount = 1;
            if (args.length >= 3) {
                try {
                    amount = Integer.parseInt(args[2]);
                    if (amount < 1 || amount > 64) {
                        sender.sendMessage("§cAmount must be between 1 and 64.");
                        return true;
                    }
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cInvalid amount: " + args[2]);
                    return true;
                }
            }

            ItemStack item = generatorManager.createGeneratorItem(amount);
            target.getInventory().addItem(item);
            sender.sendMessage("§aGave " + amount + " generator(s) to " + target.getName());
            target.sendMessage("§aYou received " + amount + " generator(s)!");
            return true;
        } else if (sub.equals("list")) {
            if (generatorManager.getGenerators().isEmpty()) {
                sender.sendMessage("§cNo generators found.");
                return true;
            }

            sender.sendMessage("§e--- Active Generators ---");
            for (Generator gen : generatorManager.getGenerators()) {
                Location loc = gen.getLocation();
                String locStr = loc.getWorld().getName() + " (" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")";
                String status = gen.isWorking() ? "§aWorking" : "§cBroken (" + String.format("%.1f", gen.getProgress()) + "%)";
                sender.sendMessage("§7- " + locStr + ": " + status);
            }
            return true;
        } else if (sub.equals("breakall")) {
            int count = 0;
            for (Generator gen : generatorManager.getGenerators()) {
                if (gen.isWorking()) {
                    generatorManager.setGeneratorWorking(gen, false);
                    count++;
                }
            }
            sender.sendMessage("§aBroke " + count + " working generators.");
            return true;
        }

        sender.sendMessage("§cUnknown subcommand. Use /generator for help.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("generator.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            List<String> list = new ArrayList<>();
            list.add("give");
            list.add("list");
            list.add("breakall");
            return list;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            List<String> players = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                players.add(p.getName());
            }
            return players;
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            List<String> list = new ArrayList<>();
            list.add("1");
            list.add("10");
            list.add("64");
            return list;
        }

        return Collections.emptyList();
    }
}
