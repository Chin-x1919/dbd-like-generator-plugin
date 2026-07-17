package com.github.whuttiphat.generator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;

public class RepairSession {
    private final GeneratorPlugin plugin;
    private final Player player;
    private final Generator generator;
    private final Inventory inventory;
    
    private BukkitTask task;
    private int ticksSinceLastCheck = 0;
    
    // Skillcheck state variables
    private boolean skillcheckActive = false;
    private int skillcheckTicks = 0;
    private int pointerIndex = 0; // 0 to 8 (mapping to slots 9 to 17)
    private boolean warningDone = false;
    private boolean clickHandled = false;
    private int cooldownTicks = 0;

    public RepairSession(GeneratorPlugin plugin, Player player, Generator generator) {
        this.plugin = plugin;
        this.player = player;
        this.generator = generator;
        this.inventory = Bukkit.createInventory(null, 27, "§8Generator Repair");
        
        initializeInventory();
        startTask();
    }

    public Player getPlayer() {
        return player;
    }

    public Generator getGenerator() {
        return generator;
    }

    public Inventory getInventory() {
        return inventory;
    }

    private void startTask() {
        task = new BukkitRunnable() {
            @Override
            public void run() {
                // Safety Checks
                if (!player.isOnline() || player.getOpenInventory().getTopInventory() != inventory) {
                    close(true);
                    return;
                }
                
                // Distance check: If player is too far, close GUI
                Location loc = generator.getLocation();
                if (!player.getWorld().equals(loc.getWorld()) || player.getLocation().distanceSquared(loc) > 36) {
                    player.closeInventory();
                    return;
                }

                // Block check: Make sure generator block is still broken
                if (loc.getBlock().getType() != Material.COPPER_BLOCK || !plugin.getGeneratorManager().isGenerator(loc)) {
                    player.closeInventory();
                    return;
                }

                // Update Session Tick
                if (cooldownTicks > 0) {
                    cooldownTicks--;
                    // If cooldown just finished, clear visual failed state
                    if (cooldownTicks == 0) {
                        clearMiddleRow();
                    }
                } else if (skillcheckActive) {
                    skillcheckTicks++;
                    if (!warningDone) {
                        // Warning state: wait 20 ticks (1 second) before starting pointer
                        if (skillcheckTicks >= 20) {
                            warningDone = true;
                            skillcheckTicks = 0;
                            pointerIndex = 0;
                            clickHandled = false;
                        }
                    } else {
                        // Pointer movement: moves every 3 ticks
                        int tickMod = skillcheckTicks % 3;
                        if (tickMod == 0) {
                            if (pointerIndex > 8) {
                                // Pointer reached the end without player clicking -> Fail/Miss
                                failSkillcheck();
                            } else {
                                drawMiddleRow(9 + pointerIndex);
                                pointerIndex++;
                            }
                        }
                    }
                } else {
                    // Normal repairing
                    double currentProgress = generator.getProgress();
                    generator.setProgress(currentProgress + 0.2); // 0.2% per tick = 4% per second
                    updateProgressBar();
                    updateRepairUnit();

                    if (generator.getProgress() >= 100.0) {
                        completeRepair();
                        return;
                    }

                    // Random skillcheck trigger roll (every 20 ticks / 1 second)
                    ticksSinceLastCheck++;
                    if (ticksSinceLastCheck >= 20) {
                        ticksSinceLastCheck = 0;
                        if (Math.random() < 0.15) { // 15% chance per second
                            startSkillcheck();
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void initializeInventory() {
        updateProgressBar();
        clearMiddleRow();
        
        // Setup bottom row borders
        for (int i = 18; i <= 26; i++) {
            if (i == 22) continue;
            ItemStack border = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
            ItemMeta meta = border.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(" ");
                border.setItemMeta(meta);
            }
            inventory.setItem(i, border);
        }
        updateRepairUnit();
    }

    private void updateProgressBar() {
        double progress = generator.getProgress();
        int completedSlots = (int) (progress / 11.11);
        for (int i = 0; i <= 7; i++) {
            if (i < completedSlots) {
                ItemStack lime = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
                ItemMeta meta = lime.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName("§aProgress: " + String.format("%.1f", progress) + "%");
                    lime.setItemMeta(meta);
                }
                inventory.setItem(i, lime);
            } else {
                ItemStack gray = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
                ItemMeta meta = gray.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName("§8Progress: " + String.format("%.1f", progress) + "%");
                    gray.setItemMeta(meta);
                }
                inventory.setItem(i, gray);
            }
        }
        // Slot 8: Lamp indicator
        ItemStack lamp = new ItemStack(progress >= 100.0 ? Material.REDSTONE_BLOCK : Material.REDSTONE_LAMP);
        ItemMeta meta = lamp.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(progress >= 100.0 ? "§aGenerator Repaired!" : "§cGenerator Broken");
            lamp.setItemMeta(meta);
        }
        inventory.setItem(8, lamp);
    }

    private void updateRepairUnit() {
        ItemStack repairUnit = new ItemStack(Material.REPEATER);
        ItemMeta meta = repairUnit.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§eGenerator Repair Unit");
            List<String> lore = new ArrayList<>();
            lore.add("§7Repairing at §e4%/s");
            lore.add("§7Progress: §a" + String.format("%.1f", generator.getProgress()) + "%");
            lore.add("");
            lore.add("§eClick ANY slot to hit");
            lore.add("§ea skillcheck pointer!");
            meta.setLore(lore);
            repairUnit.setItemMeta(meta);
        }
        inventory.setItem(22, repairUnit);
    }

    private void clearMiddleRow() {
        for (int i = 9; i <= 17; i++) {
            inventory.setItem(i, getMiddleRowBaseItem(i));
        }
    }

    private ItemStack getMiddleRowBaseItem(int slot) {
        if (slot == 14) {
            ItemStack item = new ItemStack(Material.ORANGE_STAINED_GLASS_PANE);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§6Good Success Zone");
                item.setItemMeta(meta);
            }
            return item;
        } else if (slot == 15) {
            ItemStack item = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§aGreat Success Zone");
                item.setItemMeta(meta);
            }
            return item;
        } else {
            ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(" ");
                item.setItemMeta(meta);
            }
            return item;
        }
    }

    private void drawMiddleRow(int pointerSlot) {
        for (int i = 9; i <= 17; i++) {
            if (i == pointerSlot) {
                ItemStack pointer = new ItemStack(Material.REDSTONE_BLOCK);
                ItemMeta meta = pointer.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName("§c§lPOINTER - CLICK NOW!");
                    pointer.setItemMeta(meta);
                }
                inventory.setItem(i, pointer);
            } else {
                inventory.setItem(i, getMiddleRowBaseItem(i));
            }
        }
    }

    private void startSkillcheck() {
        skillcheckActive = true;
        skillcheckTicks = 0;
        warningDone = false;
        clickHandled = false;
        
        // Play DBD skillcheck warning ding
        Location loc = generator.getLocation();
        player.playSound(loc, Sound.BLOCK_NOTE_BLOCK_BELL, 1.0f, 1.2f);
    }

    public void handleInput() {
        if (!skillcheckActive || clickHandled) return;
        
        clickHandled = true;

        if (!warningDone) {
            // Clicked prematurely during warning duration
            failSkillcheck();
            return;
        }

        // Check pointer position
        int activeSlot = 9 + (pointerIndex - 1);
        if (activeSlot == 14) {
            // Good success
            successSkillcheck(false);
        } else if (activeSlot == 15) {
            // Great success
            successSkillcheck(true);
        } else {
            // Bad timing
            failSkillcheck();
        }
    }

    private void successSkillcheck(boolean great) {
        skillcheckActive = false;
        double boost = great ? 20.0 : 10.0;
        generator.setProgress(generator.getProgress() + boost);
        
        Location loc = generator.getLocation();
        if (great) {
            player.playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.5f);
            player.sendMessage("§a§lGreat Success! +" + boost + "% progress");
        } else {
            player.playSound(loc, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
            player.sendMessage("§aGood Success! +" + boost + "% progress");
        }
        
        clearMiddleRow();
        updateProgressBar();
        updateRepairUnit();
    }

    private void failSkillcheck() {
        skillcheckActive = false;
        cooldownTicks = 40; // 2 seconds delay
        
        generator.setProgress(generator.getProgress() - 15.0);
        
        // Visual indicator in GUI: draw middle row as red panes
        for (int i = 9; i <= 17; i++) {
            ItemStack redPane = new ItemStack(Material.RED_STAINED_GLASS_PANE);
            ItemMeta meta = redPane.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§c§lFAILED!");
                redPane.setItemMeta(meta);
            }
            inventory.setItem(i, redPane);
        }

        // Particle/Sound effects
        Location loc = generator.getLocation();
        loc.getWorld().playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.6f);
        loc.getWorld().spawnParticle(Particle.SMOKE, loc.clone().add(0.5, 1.0, 0.5), 15, 0.3, 0.3, 0.3, 0.05);
        loc.getWorld().spawnParticle(Particle.LARGE_SMOKE, loc.clone().add(0.5, 1.0, 0.5), 5, 0.2, 0.2, 0.2, 0.02);
        
        player.sendMessage("§cGenerator blew up! -15% progress");
        updateProgressBar();
        updateRepairUnit();
    }

    private void completeRepair() {
        close(false);
        player.closeInventory();
        
        // Turn block to REDSTONE_BLOCK
        plugin.getGeneratorManager().setGeneratorWorking(generator, true);
        
        Location loc = generator.getLocation();
        loc.getWorld().playSound(loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
        loc.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, loc.clone().add(0.5, 1.2, 0.5), 30, 0.5, 0.5, 0.5, 0.1);
        
        player.sendMessage("§a§lGenerator Repaired! It is now working.");
        plugin.getListener().removeSession(player);
    }

    public void close(boolean removeSession) {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (removeSession) {
            plugin.getListener().removeSession(player);
        }
    }
}
