package com.github.whuttiphat.generator;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class GeneratorListener implements Listener {
    private final GeneratorPlugin plugin;
    private final Map<UUID, RepairSession> activeSessions = new HashMap<>();

    public GeneratorListener(GeneratorPlugin plugin) {
        this.plugin = plugin;
    }

    public void removeSession(Player player) {
        activeSessions.remove(player.getUniqueId());
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (plugin.getGeneratorManager().isGeneratorItem(item)) {
            Block block = event.getBlockPlaced();
            // Add as broken generator (progress 0%)
            plugin.getGeneratorManager().addGenerator(block.getLocation(), false, 0.0);
            
            Player player = event.getPlayer();
            player.sendMessage("§eGenerator placed! Right-click to repair it.");
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        // Only trigger on right-click of a block
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        
        // Prevent double execution from both hands
        if (event.getHand() != EquipmentSlot.HAND) return;

        Block block = event.getClickedBlock();
        if (block == null) return;

        Generator gen = plugin.getGeneratorManager().getGenerator(block.getLocation());
        if (gen == null) return;

        event.setCancelled(true);
        Player player = event.getPlayer();

        if (gen.isWorking()) {
            // Right click while working -> break it back to broken state
            plugin.getGeneratorManager().setGeneratorWorking(gen, false);
            
            Location loc = gen.getLocation();
            loc.getWorld().playSound(loc, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.8f, 0.7f);
            loc.getWorld().playSound(loc, Sound.BLOCK_ANVIL_LAND, 0.4f, 0.7f);
            loc.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, loc.clone().add(0.5, 1.0, 0.5), 10, 0.3, 0.3, 0.3, 0.0);
            
            player.sendMessage("§cYou broke the generator! It is now broken.");
        } else {
            // Right click while broken -> start repair minigame
            if (activeSessions.containsKey(player.getUniqueId())) {
                return; // Already repairing (shouldn't happen, but safety first)
            }

            // Check if someone else is repairing
            for (RepairSession session : activeSessions.values()) {
                if (session.getGenerator().getLocation().equals(gen.getLocation())) {
                    player.sendMessage("§cSomeone else is already repairing this generator!");
                    return;
                }
            }

            // Open repair GUI
            RepairSession session = new RepairSession(plugin, player, gen);
            activeSessions.put(player.getUniqueId(), session);
            player.openInventory(session.getInventory());
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();

        RepairSession session = activeSessions.get(player.getUniqueId());
        if (session != null) {
            // Cancel all clicking to prevent item moving/stealing
            event.setCancelled(true);
            
            // Handle skillcheck click check
            session.handleInput();
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Player player = (Player) event.getPlayer();

        RepairSession session = activeSessions.remove(player.getUniqueId());
        if (session != null) {
            session.close(false);
            player.sendMessage("§cYou stopped repairing the generator.");
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        RepairSession session = activeSessions.remove(player.getUniqueId());
        if (session != null) {
            session.close(false);
        }
    }

    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();
        
        // Interrupt repairing if player gets damaged
        RepairSession session = activeSessions.get(player.getUniqueId());
        if (session != null) {
            player.closeInventory();
            player.sendMessage("§cRepair interrupted by damage!");
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (plugin.getGeneratorManager().isGenerator(block.getLocation())) {
            // Drop custom generator item instead of normal blocks
            event.setDropItems(false);
            plugin.getGeneratorManager().removeGenerator(block.getLocation());
            
            Location dropLoc = block.getLocation().add(0.5, 0.5, 0.5);
            ItemStack item = plugin.getGeneratorManager().createGeneratorItem(1);
            dropLoc.getWorld().dropItemNaturally(dropLoc, item);
            
            event.getPlayer().sendMessage("§cGenerator destroyed.");
        }
    }

    @EventHandler
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) {
            if (plugin.getGeneratorManager().isGenerator(block.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block block : event.getBlocks()) {
            if (plugin.getGeneratorManager().isGenerator(block.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }
}
