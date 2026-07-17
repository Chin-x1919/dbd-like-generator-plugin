package com.github.whuttiphat.generator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

public class GeneratorManager {
    private final GeneratorPlugin plugin;
    private final Map<Location, Generator> generators = new HashMap<>();
    private File configFile;
    private FileConfiguration config;
    private final NamespacedKey generatorKey;

    public GeneratorManager(GeneratorPlugin plugin) {
        this.plugin = plugin;
        this.generatorKey = new NamespacedKey(plugin, "generator_item");
        loadGenerators();
    }

    public NamespacedKey getGeneratorKey() {
        return generatorKey;
    }

    public Collection<Generator> getGenerators() {
        return generators.values();
    }

    public Generator getGenerator(Location loc) {
        Location blockLoc = loc.getBlock().getLocation();
        return generators.get(blockLoc);
    }

    public boolean isGenerator(Location loc) {
        return getGenerator(loc) != null;
    }

    public void addGenerator(Location loc, boolean working, double progress) {
        Location blockLoc = loc.getBlock().getLocation();
        Generator gen = new Generator(blockLoc, working, progress);
        generators.put(blockLoc, gen);
        updateBlock(gen);
        saveGenerators();
    }

    public void removeGenerator(Location loc) {
        Location blockLoc = loc.getBlock().getLocation();
        generators.remove(blockLoc);
        saveGenerators();
    }

    public void setGeneratorWorking(Generator gen, boolean working) {
        gen.setWorking(working);
        if (working) {
            gen.setProgress(100.0);
        } else {
            gen.setProgress(0.0);
        }
        updateBlock(gen);
        saveGenerators();
    }

    public void updateBlock(Generator gen) {
        Location loc = gen.getLocation();
        Material targetMat = gen.isWorking() ? Material.REDSTONE_BLOCK : Material.COPPER_BLOCK;
        if (loc.getBlock().getType() != targetMat) {
            loc.getBlock().setType(targetMat);
        }
    }

    public ItemStack createGeneratorItem(int amount) {
        ItemStack item = new ItemStack(Material.REDSTONE_BLOCK, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§eGenerator");
            List<String> lore = new ArrayList<>();
            lore.add("§7Place to create a generator.");
            lore.add("§7Starts in §cBroken §7state.");
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(generatorKey, PersistentDataType.INTEGER, 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isGeneratorItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(generatorKey, PersistentDataType.INTEGER);
    }

    public void loadGenerators() {
        generators.clear();
        configFile = new File(plugin.getDataFolder(), "generators.yml");
        if (!configFile.exists()) {
            try {
                plugin.getDataFolder().mkdirs();
                configFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE, "Could not create generators.yml", e);
            }
        }
        config = YamlConfiguration.loadConfiguration(configFile);

        ConfigurationSection section = config.getConfigurationSection("generators");
        if (section == null) return;

        for (String key : section.getKeys(false)) {
            String[] parts = key.split(",");
            if (parts.length < 4) continue;
            String worldName = parts[0];
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                plugin.getLogger().warning("World " + worldName + " not loaded. Skipping generator at " + key);
                continue;
            }
            try {
                int x = Integer.parseInt(parts[1]);
                int y = Integer.parseInt(parts[2]);
                int z = Integer.parseInt(parts[3]);
                Location loc = new Location(world, x, y, z);
                boolean working = section.getBoolean(key + ".working", false);
                double progress = section.getDouble(key + ".progress", 0.0);

                Generator gen = new Generator(loc, working, progress);
                generators.put(loc, gen);
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Invalid coordinates for generator: " + key);
            }
        }
    }

    public void saveGenerators() {
        if (config == null) return;
        config.set("generators", null); // Clear existing

        for (Generator gen : generators.values()) {
            Location loc = gen.getLocation();
            String key = loc.getWorld().getName() + "," + loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ();
            config.set("generators." + key + ".working", gen.isWorking());
            config.set("generators." + key + ".progress", gen.getProgress());
        }

        try {
            config.save(configFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save generators.yml", e);
        }
    }
}
