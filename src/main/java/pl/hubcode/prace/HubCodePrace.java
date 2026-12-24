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
import org.bukkit.configuration.ConfigurationSection;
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
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerFishEvent;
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
    private File dataFile, jobsFile;
    private FileConfiguration dataConfig, jobsConfig;
    private final Map<UUID, Map<Integer, String>> slotMap = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!setupEconomy()) {
            getLogger().severe("Brak pluginu Vault! Wylaczam HubCodePrace.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        setupFiles();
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

    private void setupFiles() {
        dataFile = new File(getDataFolder(), "gracze.yml");
        if (!dataFile.exists()) try { dataFile.createNewFile(); } catch (IOException ignored) {}
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        jobsFile = new File(getDataFolder(), "prace.yml");
        boolean first = !jobsFile.exists();
        if (first) try { jobsFile.createNewFile(); } catch (IOException ignored) {}
        jobsConfig = YamlConfiguration.loadConfiguration(jobsFile);

        if (first) {
            addDefaultJob("gornik", "DIAMOND_PICKAXE", "kopanie", 2.5, "ᴋᴏᴘᴀɴɪᴇ ᴋᴀᴍɪᴇɴɪᴀ ɪ ʀᴜᴅ");
            addDefaultJob("drwal", "DIAMOND_AXE", "drewno", 3.0, "ꜱᴄɪɴᴀɴɪᴇ ᴅʀᴢᴇᴡ ɪ ᴘɴɪ");
            addDefaultJob("lowca", "DIAMOND_SWORD", "potwory", 8.0, "ᴢᴀʙɪᴊᴀɴɪᴇ ᴘᴏᴛᴡᴏʀᴏᴡ");
            addDefaultJob("rolnik", "DIAMOND_HOE", "rolnictwo", 3.5, "ᴢʙɪᴇʀᴀɴɪᴇ ᴅᴏᴊʀᴢᴀʟʏᴄʜ ᴘʟᴏɴᴏᴡ");
            saveJobs();
        }
    }

    private void addDefaultJob(String id, String icon, String type, double pay, String desc) {
        jobsConfig.set("prace." + id + ".icon", icon);
        jobsConfig.set("prace." + id + ".type", type);
        jobsConfig.set("prace." + id + ".pay", pay);
        jobsConfig.set("prace." + id + ".desc", desc);
    }

    private void saveData() { try { dataConfig.save(dataFile); } catch (IOException ignored) {} }
    private void saveJobs() { try { jobsConfig.save(jobsFile); } catch (IOException ignored) {} }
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
        Inventory inv = Bukkit.createInventory(null, 36, color("&8» &b&lꜱʏꜱᴛᴇᴍ ᴘʀᴀᴄ &8| &b&lʜᴜʙ&f&lᴄᴏᴅᴇ"));
        ItemStack glass = makeItem(Material.BLUE_STAINED_GLASS_PANE, "&8 ", false);
        for (int i = 0; i < 36; i++) inv.setItem(i, glass);

        Map<Integer, String> map = new HashMap<>();
        String current = getJob(p);
        ConfigurationSection sec = jobsConfig.getConfigurationSection("prace");
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
        int idx = 0;

        if (sec != null) {
            for (String job : sec.getKeys(false)) {
                if (idx >= slots.length) break;
                int slot = slots[idx++];
                Material mat = Material.matchMaterial(sec.getString(job + ".icon", "IRON_PICKAXE"));
                if (mat == null) mat = Material.IRON_PICKAXE;
                String desc = sec.getString(job + ".desc", "ᴡʏᴋᴏɴʏᴡᴀɴɪᴇ ᴢᴀᴅᴀɴ");
                double base = sec.getDouble(job + ".pay", 2.0);

                int lvl = getLevel(p, job);
                int exp = getExp(p, job);
                double pay = base * (1.0 + (lvl - 1) * 0.10);
                boolean active = current.equalsIgnoreCase(job);
                String status = active ? "&a&l✔ ᴀᴋᴛᴜᴀʟɴɪᴇ ᴢᴀᴛʀᴜᴅɴɪᴏɴʏ" : "&e» ᴋʟɪᴋɴɪᴊ, ᴀʙʏ ᴅᴏʟᴀᴄᴢʏᴄ!";

                inv.setItem(slot, makeItem(mat, "&b&l💼 " + job.toUpperCase(), active,
                        "&8&m------------------------",
                        "&8» &7ᴢᴀᴅᴀɴɪᴇ: &f" + desc,
                        "&8» &7ᴘᴏᴢɪᴏᴍ: &b&l" + lvl + " &8(&7" + exp + "/" + (lvl * 100) + " ᴇxᴘ&8)",
                        "&8» &7ᴡʏᴘʟᴀᴛᴀ: &a+" + String.format("%.2f$", pay) + " &7ᴢᴀ ᴀᴋᴄᴊᴇ",
                        "",
                        status,
                        "&8&m------------------------"));
                map.put(slot, job);
            }
        }
        slotMap.put(p.getUniqueId(), map);

        String currDisplay = current.equalsIgnoreCase("brak") ? "&cʙʀᴀᴋ" : "&b&l" + current.toUpperCase();
        inv.setItem(31, makeItem(Material.BARRIER, "&c&l✖ ᴢᴡᴏʟɴɪᴊ ꜱɪᴇ ᴢ ᴘʀᴀᴄʏ", false,
                "&8» &7ᴀᴋᴛᴜᴀʟɴᴀ ᴘʀᴀᴄᴀ: " + currDisplay,
                "&8» &7ᴋʟɪᴋɴɪᴊ, ᴀʙʏ ᴢʀᴇᴢʏɢɴᴏᴡᴀᴄ ᴢ ᴢᴀᴛʀᴜᴅɴɪᴇɴɪᴀ!"));
        p.openInventory(inv);
    }
    private void triggerAction(Player p, String actionType) {
        String job = getJob(p);
        if (job.equalsIgnoreCase("brak") || !jobsConfig.contains("prace." + job)) return;
        String jobType = jobsConfig.getString("prace." + job + ".type", "");
        if (!jobType.equalsIgnoreCase(actionType)) return;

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

        double base = jobsConfig.getDouble("prace." + job + ".pay", 2.0);
        double pay = Math.round(base * (1.0 + (lvl - 1) * 0.10) * 100.0) / 100.0;
        econ.depositPlayer(p, pay);
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(color(
                "&b&lᴘʀᴀᴄᴀ (" + job.toUpperCase() + " Lvl " + lvl + ") &8» &a+" + String.format("%.2f$", pay) + " &8| &7ᴇxᴘ: &e" + exp + "/" + (lvl * 100))));
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (!e.isCancelled()) e.getBlock().setMetadata("hubcode_placed", new FixedMetadataValue(this, true));
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (e.isCancelled()) return;
        Block b = e.getBlock();
        if (b.hasMetadata("hubcode_placed")) return;
        Player p = e.getPlayer();
        Material m = b.getType();
        String name = m.name();

        if (m == Material.STONE || m == Material.DEEPSLATE || name.endsWith("_ORE")) triggerAction(p, "kopanie");
        else if (name.endsWith("_LOG") || name.endsWith("_WOOD")) triggerAction(p, "drewno");
        else if (b.getBlockData() instanceof Ageable age && age.getAge() == age.getMaximumAge()) triggerAction(p, "rolnictwo");
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer != null && e.getEntity() instanceof Monster) triggerAction(killer, "potwory");
    }

    @EventHandler
    public void onPvpKill(PlayerDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer != null && killer != e.getEntity()) triggerAction(killer, "zabojstwa");
    }

    @EventHandler
    public void onFish(PlayerFishEvent e) {
        if (e.getState() == PlayerFishEvent.State.CAUGHT_FISH) triggerAction(e.getPlayer(), "lowienie");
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

        if (s == 31) {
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

        Map<Integer, String> map = slotMap.get(p.getUniqueId());
        if (map == null || !map.containsKey(s)) return;
        String chosen = map.get(s);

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

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> listArgs = Arrays.asList(args);
        if (listArgs.isEmpty()) {
            if (sender instanceof Player p) openJobsGUI(p);
            return true;
        }
        String sub = listArgs.get(0).toLowerCase();

        if (sub.equals("reload")) {
            if (!sender.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cɴɪᴇ ᴍᴀꜱᴢ ᴜᴘʀᴀᴡɴɪᴇɴ!")); return true; }
            reloadConfig();
            setupFiles();
            sender.sendMessage(prefix() + color("&aᴘʀᴢᴇʟᴀᴅᴏᴡᴀɴᴏ ᴘʟɪᴋɪ &b&lʜᴜʙᴄᴏᴅᴇᴘʀᴀᴄᴇ&a!"));
            return true;
        }

        if (sub.equals("stworz") || sub.equals("create")) {
            if (!(sender instanceof Player p) || !p.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cɴɪᴇ ᴍᴀꜱᴢ ᴜᴘʀᴀᴡɴɪᴇɴ!")); return true; }
            if (listArgs.size() < 4) {
                p.sendMessage(prefix() + color("&cᴜᴢʏᴄɪᴇ: &f/praca stworz (nazwa) (kopanie|drewno|potwory|rolnictwo|lowienie|zabojstwa) (wyplata)"));
                return true;
            }
            String name = listArgs.get(1).toLowerCase();
            String type = listArgs.get(2).toLowerCase();
            if (!List.of("kopanie", "drewno", "potwory", "rolnictwo", "lowienie", "zabojstwa").contains(type)) {
                p.sendMessage(prefix() + color("&cᴅᴏꜱᴛᴇᴘɴᴇ ᴛʏᴘʏ: &fkopanie, drewno, potwory, rolnictwo, lowienie, zabojstwa"));
                return true;
            }
            double pay;
            try { pay = Double.parseDouble(listArgs.get(3)); } catch (NumberFormatException e) { p.sendMessage(prefix() + color("&cᴘᴏᴅᴀᴊ ᴘᴏᴘʀᴀᴡɴᴀ ᴋᴡᴏᴛᴇ (ɴᴘ. 5.0)!")); return true; }
            String icon = p.getInventory().getItemInMainHand().getType() != Material.AIR ? p.getInventory().getItemInMainHand().getType().name() : "IRON_PICKAXE";

            addDefaultJob(name, icon, type, pay, "ᴘʀᴀᴄᴀ ᴛʏᴘᴜ: " + type.toUpperCase());
            saveJobs();
            p.sendMessage(prefix() + color("&aꜱᴛᴡᴏʀᴢʏʟᴇꜱ ᴘʀᴀᴄᴇ &b&l" + name.toUpperCase() + " &8(&7ᴛʏᴘ: &f" + type + "&8, &7ᴡʏᴘʟᴀᴛᴀ: &a" + pay + "$&8)!"));
            return true;
        }

        if (sub.equals("usun") || sub.equals("delete")) {
            if (!sender.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cɴɪᴇ ᴍᴀꜱᴢ ᴜᴘʀᴀᴡɴɪᴇɴ!")); return true; }
            if (listArgs.size() < 2) { sender.sendMessage(prefix() + color("&cᴜᴢʏᴄɪᴇ: &f/praca usun (nazwa)")); return true; }
            String name = listArgs.get(1).toLowerCase();
            if (!jobsConfig.contains("prace." + name)) { sender.sendMessage(prefix() + color("&cᴛᴀᴋᴀ ᴘʀᴀᴄᴀ ɴɪᴇ ɪꜱᴛɴɪᴇᴊᴇ!")); return true; }
            jobsConfig.set("prace." + name, null);
            saveJobs();
            sender.sendMessage(prefix() + color("&cᴜꜱᴜɴɪᴇᴛᴏ ᴘʀᴀᴄᴇ &f" + name.toUpperCase() + "&c!"));
            return true;
        }

        if (sender instanceof Player p) openJobsGUI(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission("hubcode.prace.admin")) return List.of();
        if (args.length == 1) return List.of("stworz", "usun", "reload");
        if (args.length == 2 && (args[0].equalsIgnoreCase("usun") || args[0].equalsIgnoreCase("delete"))) {
            ConfigurationSection sec = jobsConfig.getConfigurationSection("prace");
            if (sec != null) return new ArrayList<>(sec.getKeys(false));
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("stworz") || args[0].equalsIgnoreCase("create"))) {
            return List.of("kopanie", "drewno", "potwory", "rolnictwo", "lowienie", "zabojstwa");
        }
        return List.of();
    }
}
