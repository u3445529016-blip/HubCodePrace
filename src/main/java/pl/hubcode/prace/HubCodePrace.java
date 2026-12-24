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
import org.bukkit.event.inventory.InventoryCloseEvent;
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
    private final Set<UUID> editingGui = new HashSet<>();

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
            addDefaultJob("gornik", "Górnik", "&b&l⛏ Górnik", "DIAMOND_PICKAXE", "kopanie", 2.5, "Kopanie kamienia i rud", 10);
            addDefaultJob("drwal", "Drwal", "&a&l🪓 Drwal", "DIAMOND_AXE", "drewno", 3.0, "Ścinanie drzew i pni", 12);
            addDefaultJob("lowca", "Łowca", "&c&l⚔ Łowca", "DIAMOND_SWORD", "potwory", 8.0, "Zabijanie potworów", 14);
            addDefaultJob("rolnik", "Rolnik", "&e&l🌾 Rolnik", "DIAMOND_HOE", "rolnictwo", 3.5, "Zbieranie dojrzałych plonów", 16);
            saveJobs();
        }
    }

    private void addDefaultJob(String id, String cleanName, String display, String icon, String type, double pay, String desc, int slot) {
        jobsConfig.set("prace." + id + ".name", cleanName);
        jobsConfig.set("prace." + id + ".display", display);
        jobsConfig.set("prace." + id + ".icon", icon);
        jobsConfig.set("prace." + id + ".type", type);
        jobsConfig.set("prace." + id + ".pay", pay);
        jobsConfig.set("prace." + id + ".desc", desc);
        jobsConfig.set("prace." + id + ".slot", slot);
    }

    private String formatJobName(String id) {
        if (id == null || id.equalsIgnoreCase("brak")) return "Brak";
        String saved = jobsConfig.getString("prace." + id + ".name");
        if (saved != null && !saved.isEmpty()) return saved;
        return id.substring(0, 1).toUpperCase() + id.substring(1).toLowerCase();
    }

    private void saveData() { try { dataConfig.save(dataFile); } catch (IOException ignored) {} }
    private void saveJobs() { try { jobsConfig.save(jobsFile); } catch (IOException ignored) {} }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private String prefix() { return color(getConfig().getString("prefix", "&8» &b&lʜᴜʙ&f&lᴄᴏᴅᴇ &8| &7")); }

    private String getJob(Player p) { return dataConfig.getString(p.getUniqueId() + ".job", "brak"); }
    private int getLevel(Player p, String job) { return Math.max(1, dataConfig.getInt(p.getUniqueId() + ".lvl." + job, 1)); }
    private int getExp(Player p, String job) { return dataConfig.getInt(p.getUniqueId() + ".exp." + job, 0); }

    private String buildProgressBar(int exp, int need) {
        int filled = Math.min(10, (int) ((exp * 10.0) / Math.max(1, need)));
        return "&b" + "■".repeat(filled) + "&8" + "□".repeat(10 - filled);
    }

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
        int fallbackSlot = 10;

        if (sec != null) {
            for (String job : sec.getKeys(false)) {
                int slot = sec.getInt(job + ".slot", fallbackSlot++);
                if (slot < 0 || slot >= 27) slot = 10;
                while (map.containsKey(slot) && slot < 26) slot++;

                Material mat = Material.matchMaterial(sec.getString(job + ".icon", "IRON_PICKAXE"));
                if (mat == null) mat = Material.IRON_PICKAXE;
                String display = sec.getString(job + ".display", "&b&l💼 " + formatJobName(job));
                String desc = sec.getString(job + ".desc", "Wykonywanie zadań");
                double base = sec.getDouble(job + ".pay", 2.0);

                int lvl = getLevel(p, job);
                int exp = getExp(p, job);
                int need = lvl * 100;
                double pay = base * (1.0 + (lvl - 1) * 0.10);
                boolean active = current.equalsIgnoreCase(job);
                String status = active ? "&a&l✔ Aktualnie zatrudniony" : "&e» Kliknij, aby dołączyć!";

                inv.setItem(slot, makeItem(mat, display, active,
                        "&8&m----------------------------",
                        "&8» &7Zadanie: &f" + desc,
                        "&8» &7Poziom: &b&l" + lvl + " &8[" + buildProgressBar(exp, need) + "&8]",
                        "&8» &7Postęp: &f" + exp + "&8/&7" + need + " EXP",
                        "&8» &7Wypłata: &a+" + String.format("%.2f$", pay) + " &7za akcję",
                        "",
                        status,
                        "&8&m----------------------------"));
                map.put(slot, job);
            }
        }
        slotMap.put(p.getUniqueId(), map);

        String currDisplay = current.equalsIgnoreCase("brak") ? "&cBrak" : "&b&l" + formatJobName(current);
        inv.setItem(31, makeItem(Material.BARRIER, "&c&l✖ Zwolnij się z pracy", false,
                "&8» &7Aktualna praca: " + currDisplay,
                "&8» &7Kliknij, aby zrezygnować z zatrudnienia!"));

        if (p.hasPermission("hubcode.prace.admin")) {
            inv.setItem(35, makeItem(Material.ANVIL, "&e&l⚙ Edytuj ułożenie slotów", false,
                    "&8» &7Kliknij, aby przesuwać prace myszką!"));
        }
        p.openInventory(inv);
    }

    public void openEditLayoutGUI(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, color("&8» &e&lᴇᴅʏᴛᴏʀ ꜱʟᴏᴛᴏᴡ ᴘʀᴀᴄ"));
        ConfigurationSection sec = jobsConfig.getConfigurationSection("prace");
        if (sec != null) {
            for (String job : sec.getKeys(false)) {
                int slot = Math.min(26, Math.max(0, sec.getInt(job + ".slot", 10)));
                Material mat = Material.matchMaterial(sec.getString(job + ".icon", "IRON_PICKAXE"));
                if (mat == null) mat = Material.IRON_PICKAXE;
                inv.setItem(slot, makeItem(mat, "&b&l" + job.toLowerCase(), false,
                        "&8» &7Przeciągnij na dowolny slot",
                        "&8» &7i zamknij okno (ESC), aby zapisać!"));
            }
        }
        editingGui.add(p.getUniqueId());
        p.openInventory(inv);
    }

    private void triggerAction(Player p, String actionType) {
        String job = getJob(p);
        if (job.equalsIgnoreCase("brak") || !jobsConfig.contains("prace." + job)) return;
        String jobType = jobsConfig.getString("prace." + job + ".type", "");
        if (!jobType.equalsIgnoreCase(actionType)) return;

        String niceName = formatJobName(job);
        int lvl = getLevel(p, job);
        int exp = getExp(p, job) + 1;
        int need = lvl * 100;

        if (exp >= need) {
            lvl++;
            exp = 0;
            dataConfig.set(p.getUniqueId() + ".lvl." + job, lvl);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
            p.sendMessage(prefix() + color("&aAwansowałeś na &b&l" + lvl + " poziom &7w pracy &f&l" + niceName + "&a!"));
        }
        dataConfig.set(p.getUniqueId() + ".exp." + job, exp);
        saveData();

        double base = jobsConfig.getDouble("prace." + job + ".pay", 2.0);
        double pay = Math.round(base * (1.0 + (lvl - 1) * 0.10) * 100.0) / 100.0;
        econ.depositPlayer(p, pay);
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(color(
                "&b&lPraca: " + niceName + " &8(&7Lvl " + lvl + "&8) » &a+" + String.format("%.2f$", pay) + " &8| &7EXP: &e" + exp + "/" + (lvl * 100))));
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

        if (s == 35 && p.hasPermission("hubcode.prace.admin")) {
            openEditLayoutGUI(p);
            return;
        }

        if (s == 31) {
            if (current.equalsIgnoreCase("brak")) {
                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
                p.sendMessage(prefix() + color("&cNie jesteś obecnie zatrudniony w żadnej pracy!"));
                p.closeInventory();
                return;
            }
            String oldName = formatJobName(current);
            dataConfig.set(p.getUniqueId() + ".job", "brak");
            saveData();
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1.0f);
            p.sendMessage(prefix() + color("&cZwolniłeś się z pracy: &f" + oldName + "&c!"));
            p.closeInventory();
            return;
        }

        Map<Integer, String> map = slotMap.get(p.getUniqueId());
        if (map == null || !map.containsKey(s)) return;
        String chosen = map.get(s);
        String chosenName = formatJobName(chosen);

        if (current.equalsIgnoreCase(chosen)) {
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
            p.sendMessage(prefix() + color("&cJuż pracujesz w zawodzie: &f&l" + chosenName + "&c!"));
            p.closeInventory();
            return;
        }
        dataConfig.set(p.getUniqueId() + ".job", chosen);
        saveData();
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
        p.sendMessage(prefix() + color("&aZatrudniłeś się w pracy: &b&l" + chosenName + "&a!"));
        p.closeInventory();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        if (!editingGui.remove(p.getUniqueId())) return;

        for (int i = 0; i < 27; i++) {
            ItemStack item = e.getInventory().getItem(i);
            if (item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                String jobId = ChatColor.stripColor(item.getItemMeta().getDisplayName()).toLowerCase().trim();
                if (jobsConfig.contains("prace." + jobId)) {
                    jobsConfig.set("prace." + jobId + ".slot", i);
                }
            }
        }
        saveJobs();
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.3f);
        p.sendMessage(prefix() + color("&aZapisano nowe ułożenie slotów w GUI!"));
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
            if (!sender.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cNie masz uprawnień!")); return true; }
            reloadConfig();
            setupFiles();
            sender.sendMessage(prefix() + color("&aPrzeładowano pliki &b&lHubCodePrace&a!"));
            return true;
        }

        if (sub.equals("edytuj") || sub.equals("edit")) {
            if (!(sender instanceof Player p) || !p.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cNie masz uprawnień!")); return true; }
            openEditLayoutGUI(p);
            return true;
        }

        if (sub.equals("slot")) {
            if (!sender.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cNie masz uprawnień!")); return true; }
            if (listArgs.size() < 3) { sender.sendMessage(prefix() + color("&cUżycie: &f/praca slot (nazwa) (0-26)")); return true; }
            String name = listArgs.get(1).toLowerCase();
            if (!jobsConfig.contains("prace." + name)) { sender.sendMessage(prefix() + color("&cTaka praca nie istnieje!")); return true; }
            try {
                int slot = Integer.parseInt(listArgs.get(2));
                if (slot < 0 || slot > 26) throw new NumberFormatException();
                jobsConfig.set("prace." + name + ".slot", slot);
                saveJobs();
                sender.sendMessage(prefix() + color("&aPrzeniesiono pracę &b&l" + formatJobName(name) + " &ana slot &f#" + slot + "&a!"));
            } catch (NumberFormatException e) {
                sender.sendMessage(prefix() + color("&cPodaj numer slotu od 0 do 26!"));
            }
            return true;
        }

        if (sub.equals("stworz") || sub.equals("create")) {
            if (!(sender instanceof Player p) || !p.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cNie masz uprawnień!")); return true; }
            if (listArgs.size() < 4) {
                p.sendMessage(prefix() + color("&cUżycie: &f/praca stworz (nazwa) (kopanie|drewno|potwory|rolnictwo|lowienie|zabojstwa) (wypłata)"));
                return true;
            }
            String id = listArgs.get(1).toLowerCase();
            String cleanName = id.substring(0, 1).toUpperCase() + id.substring(1);
            String type = listArgs.get(2).toLowerCase();
            if (!List.of("kopanie", "drewno", "potwory", "rolnictwo", "lowienie", "zabojstwa").contains(type)) {
                p.sendMessage(prefix() + color("&cDostępne typy: &fkopanie, drewno, potwory, rolnictwo, lowienie, zabojstwa"));
                return true;
            }
            double pay;
            try { pay = Double.parseDouble(listArgs.get(3)); } catch (NumberFormatException e) { p.sendMessage(prefix() + color("&cPodaj poprawną kwotę (np. 5.0)!")); return true; }
            String icon = p.getInventory().getItemInMainHand().getType() != Material.AIR ? p.getInventory().getItemInMainHand().getType().name() : "IRON_PICKAXE";

            addDefaultJob(id, cleanName, "&b&l💼 " + cleanName, icon, type, pay, "Praca typu: " + type, 13);
            saveJobs();
            p.sendMessage(prefix() + color("&aStworzyłeś pracę &b&l" + cleanName + " &8(&7Typ: &f" + type + "&8, &7Wypłata: &a" + pay + "$&8)!"));
            return true;
        }

        if (sub.equals("usun") || sub.equals("delete")) {
            if (!sender.hasPermission("hubcode.prace.admin")) { sender.sendMessage(prefix() + color("&cNie masz uprawnień!")); return true; }
            if (listArgs.size() < 2) { sender.sendMessage(prefix() + color("&cUżycie: &f/praca usun (nazwa)")); return true; }
            String name = listArgs.get(1).toLowerCase();
            if (!jobsConfig.contains("prace." + name)) { sender.sendMessage(prefix() + color("&cTaka praca nie istnieje!")); return true; }
            String oldName = formatJobName(name);
            jobsConfig.set("prace." + name, null);
            saveJobs();
            sender.sendMessage(prefix() + color("&cUsunięto pracę: &f" + oldName + "&c!"));
            return true;
        }

        if (sender instanceof Player p) openJobsGUI(p);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!sender.hasPermission("hubcode.prace.admin")) return List.of();
        List<String> listArgs = Arrays.asList(args);
        if (listArgs.size() == 1) return List.of("stworz", "usun", "edytuj", "slot", "reload");
        if (listArgs.size() == 2 && List.of("usun", "delete", "slot").contains(listArgs.get(0).toLowerCase())) {
            ConfigurationSection sec = jobsConfig.getConfigurationSection("prace");
            if (sec != null) return new ArrayList<>(sec.getKeys(false));
        }
        if (listArgs.size() == 3 && (listArgs.get(0).equalsIgnoreCase("stworz") || listArgs.get(0).equalsIgnoreCase("create"))) {
            return List.of("kopanie", "drewno", "potwory", "rolnictwo", "lowienie", "zabojstwa");
        }
        return List.of();
    }
}
