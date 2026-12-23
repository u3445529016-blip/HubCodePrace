package pl.hubcode.prace;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class HubCodePrace extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private Economy econ;
    private File dataFile;
    private FileConfiguration dataConfig;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!setupEconomy()) {
            getLogger().severe("Brak pluginu Vault! Wylaczam HubCodePrace.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        setupData();
        if (getCommand("praca") != null) {
            getCommand("praca").setExecutor(this);
            getCommand("praca").setTabCompleter(this);
        }
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    private boolean setupEconomy() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        econ = rsp.getProvider();
        return econ != null;
    }

    private void setupData() {
        dataFile = new File(getDataFolder(), "gracze.yml");
        if (!dataFile.exists()) try { dataFile.createNewFile(); } catch (IOException ignored) {}
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveData() { try { dataConfig.save(dataFile); } catch (IOException ignored) {} }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private String prefix() { return color(getConfig().getString("prefix", "&8» &b&lʜᴜʙ&f&lᴄᴏᴅᴇ &8| &7")); }

    private String getJob(Player p) { return dataConfig.getString(p.getUniqueId() + ".job", "brak"); }
    private int getLevel(Player p, String job) { return Math.max(1, dataConfig.getInt(p.getUniqueId() + ".lvl." + job, 1)); }
    private int getExp(Player p, String job) { return dataConfig.getInt(p.getUniqueId() + ".exp." + job, 0); }

    private ItemStack makeItem(Material mat, String name, boolean glow, String... loreLines) {
        ItemStack is = new ItemStack(mat);
        ItemMeta im = is.getItemMeta();
        im.setDisplayName(color(name));
        if (glow) {
            im.addEnchant(Enchantment.UNBREAKING, 1, true);
            im.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        List<String> lore = new ArrayList<>();
        for (String l : loreLines) lore.add(color(l));
        im.setLore(lore);
        is.setItemMeta(im);
        return is;
    }

    public void openJobsGUI(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, color("&8» &b&lꜱʏꜱᴛᴇᴍ ᴘʀᴀᴄ &8| &b&lʜᴜʙ&f&lᴄᴏᴅᴇ"));
        ItemStack glass = makeItem(Material.BLUE_STAINED_GLASS_PANE, "&8 ", false);
        for (int i = 0; i < 27; i++) inv.setItem(i, glass);

        String current = getJob(p);
        inv.setItem(10, buildJobIcon(p, "gornik", Material.DIAMOND_PICKAXE, "&b&l⛏ ɢᴏʀɴɪᴋ", "ᴋᴏᴘᴀɴɪᴇ ᴋᴀᴍɪᴇɴɪᴀ ɪ ʀᴜᴅ", current));
        inv.setItem(12, buildJobIcon(p, "drwal", Material.DIAMOND_AXE, "&a&l🪓 ᴅʀᴡᴀʟ", "ꜱᴄɪɴᴀɴɪᴇ ᴅʀᴢᴇᴡ ɪ ᴘɴɪ", current));
        inv.setItem(14, buildJobIcon(p, "lowca", Material.DIAMOND_SWORD, "&c&l⚔ ʟᴏᴡᴄᴀ", "ᴢᴀʙɪᴊᴀɴɪᴇ ᴘᴏᴛᴡᴏʀᴏᴡ", current));
        inv.setItem(16, buildJobIcon(p, "rolnik", Material.DIAMOND_HOE, "&e&l🌾 ʀᴏʟɴɪᴋ", "ᴢʙɪᴇʀᴀɴɪᴇ ᴅᴏᴊʀᴢᴀʟʏᴄʜ ᴘʟᴏɴᴏᴡ", current));

        String currDisplay = current.equalsIgnoreCase("brak") ? "&cʙʀᴀᴋ" : "&b&l" + current.toUpperCase();
        inv.setItem(22, makeItem(Material.BARRIER, "&c&l✖ ᴢᴡᴏʟɴɪᴊ ꜱɪᴇ ᴢ ᴘʀᴀᴄʏ", false,
                "&8» &7ᴀᴋᴛᴜᴀʟɴᴀ ᴘʀᴀᴄᴀ: " + currDisplay,
                "&8» &7ᴋʟɪᴋɴɪᴊ, ᴀʙʏ ᴢʀᴇᴢʏɢɴᴏᴡᴀᴄ ᴢ ᴢᴀᴛʀᴜᴅɴɪᴇɴɪᴀ!"));
        p.openInventory(inv);
    }
    private ItemStack buildJobIcon(Player p, String job, Material mat, String title, String desc, String current) {
        int lvl = getLevel(p, job);
        int exp = getExp(p, job);
        int need = lvl * 100;
        double base = getConfig().getDouble("wyplaty." + job, 2.0);
        double pay = base * (1.0 + (lvl - 1) * 0.10);
        boolean active = current.equalsIgnoreCase(job);
        String status = active ? "&a&l✔ ᴀᴋᴛᴜᴀʟɴɪᴇ ᴢᴀᴛʀᴜᴅɴɪᴏɴʏ" : "&e» ᴋʟɪᴋɴɪᴊ, ᴀʙʏ ᴅᴏʟᴀᴄᴢʏᴄ!";

        return makeItem(mat, title, active,
                "&8&m------------------------",
                "&8» &7ᴢᴀᴅᴀɴɪᴇ: &f" + desc,
                "&8» &7ᴘᴏᴢɪᴏᴍ: &b&l" + lvl + " &8(&7" + exp + "/" + need + " ᴇxᴘ&8)",
                "&8» &7ᴡʏᴘʟᴀᴛᴀ: &a+" + String.format("%.2f$", pay) + " &7ᴢᴀ ᴀᴋᴄᴊᴇ",
                "",
                status,
                "&8&m------------------------");
    }

    private void rewardPlayer(Player p, String job) {
        if (!getJob(p).equalsIgnoreCase(job)) return;
        int lvl = getLevel(p, job);
        int exp = getExp(p, job) + 1;
        int need = lvl * 100;

        if (exp >= need) {
            lvl++;
            exp = 0;
            dataConfig.set(p.getUniqueId() + ".lvl." + job, lvl);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
            p.sendMessage(prefix() + color("&aᴀᴡᴀɴꜱᴏᴡᴀʟᴇꜱ ɴᴀ &b&l" + lvl + " ᴘᴏᴢɪᴏᴍ &7ᴡ ᴘʀᴀᴄʏ &f&l" + job.toUpperCase() + "&a!"));
        }
        dataConfig.set(p.getUniqueId() + ".exp." + job, exp);
        saveData();

        double base = getConfig().getDouble("wyplaty." + job, 2.0);
        double pay = Math.round(base * (1.0 + (lvl - 1) * 0.10) * 100.0) / 100.0;
        econ.depositPlayer(p, pay);
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(color(
                "&b&lᴘʀᴀᴄᴀ (" + job.toUpperCase() + " Lvl " + lvl + ") &8» &a+" + String.format("%.2f$", pay) + " &8| &7ᴇxᴘ: &e" + exp + "/" + (lvl * 100))));
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (!e.isCancelled()) {
            e.getBlock().setMetadata("hubcode_placed", new FixedMetadataValue(this, true));
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (e.isCancelled()) return;
        Block b = e.getBlock();
        if (b.hasMetadata("hubcode_placed")) return;

        Player p = e.getPlayer();
        Material m = b.getType();
        String name = m.name();

        if (m == Material.STONE || m == Material.DEEPSLATE || name.endsWith("_ORE")) {
            rewardPlayer(p, "gornik");
        } else if (name.endsWith("_LOG") || name.endsWith("_WOOD")) {
            rewardPlayer(p, "drwal");
        } else if (b.getBlockData() instanceof Ageable age && age.getAge() == age.getMaximumAge()) {
            rewardPlayer(p, "rolnik");
        }
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer != null && e.getEntity() instanceof Monster) {
            rewardPlayer(killer, "lowca");
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        String title = ChatColor.stripColor(e.getView().getTitle());
        if (!title.startsWith("» ꜱʏꜱᴛᴇᴍ ᴘʀᴀᴄ")) return;

        e.setCancelled(true);
        if (e.getClickedInventory() == p.getInventory()) return;

        int s = e.getSlot();
        String current = getJob(p);

        if (s == 22) {
            if (current.equalsIgnoreCase("brak")) {
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
                p.sendMessage(prefix() + color("&cɴɪᴇ ᴊᴇꜱᴛᴇꜱ ᴏʙᴇᴄɴɪᴇ ᴢᴀᴛʀᴜᴅɴɪᴏɴʏ ᴡ ᴢᴀᴅɴᴇᴊ ᴘʀᴀᴄʏ!"));
                p.closeInventory();
                return;
            }
            dataConfig.set(p.getUniqueId() + ".job", "brak");
            saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1.0f);
            p.sendMessage(prefix() + color("&cᴢᴡᴏʟɴɪʟᴇꜱ ꜱɪᴇ ᴢ ᴘʀᴀᴄʏ &f" + current.toUpperCase() + "&c!"));
            p.closeInventory();
            return;
        }

        String chosen = switch (s) {
            case 10 -> "gornik";
            case 12 -> "drwal";
            case 14 -> "lowca";
            case 16 -> "rolnik";
            default -> null;
        };

        if (chosen != null) {
            if (current.equalsIgnoreCase(chosen)) {
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
                p.sendMessage(prefix() + color("&cᴊᴜᴢ ᴘʀᴀᴄᴜᴊᴇꜱᴢ ᴊᴀᴋᴏ &f&l" + chosen.toUpperCase() + "&c!"));
                p.closeInventory();
                return;
            }
            dataConfig.set(p.getUniqueId() + ".job", chosen);
            saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
            p.sendMessage(prefix() + color("&aᴢᴀᴛʀᴜᴅɴɪʟᴇꜱ ꜱɪᴇ ᴊᴀᴋᴏ: &b&l" + chosen.toUpperCase() + "&a!"));
            p.closeInventory();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> listArgs = Arrays.asList(args);
        if (!listArgs.isEmpty() && listArgs.get(0).equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("hubcode.prace.admin")) {
                sender.sendMessage(prefix() + color("&cɴɪᴇ ᴍᴀꜱᴢ ᴜᴘʀᴀᴡɴɪᴇɴ!"));
                return true;
            }
            reloadConfig();
            setupData();
            sender.sendMessage(prefix() + color("&aᴘʀᴢᴇʟᴀᴅᴏᴡᴀɴᴏ ᴘʟɪᴋɪ &b&lʜᴜʙᴄᴏᴅᴇᴘʀᴀᴄᴇ&a!"));
            return true;
        }
        if (sender instanceof Player p) openJobsGUI(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("hubcode.prace.admin")) return List.of("reload");
        return List.of();
    }
}
