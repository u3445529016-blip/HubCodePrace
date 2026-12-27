package pl.hubcode.prace;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public class PraceExpansion extends PlaceholderExpansion {

    private final HubCodePrace plugin;

    public PraceExpansion(HubCodePrace plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "hubcodeprace";
    }

    @Override
    public @NotNull String getAuthor() {
        return "HubCode";
    }

    @Override
    public @NotNull String getVersion() {
        return "1.1.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "";

        String jobId = plugin.getPlayerJobId(player.getUniqueId());
        boolean bezPracy = (jobId == null || jobId.equalsIgnoreCase("brak"));

        if (params.equalsIgnoreCase("praca")) {
            if (bezPracy) {
                return color(plugin.getConfig().getString("placeholders.brak-pracy", "&cBrak pracy"));
            }
            String nazwa = plugin.getFormattedJobName(jobId);
            String format = plugin.getConfig().getString("placeholders.format-pracy", "&a%praca%");
            return color(format.replace("%praca%", nazwa));
        }

        if (params.equalsIgnoreCase("poziom")) {
            if (bezPracy) {
                return color(plugin.getConfig().getString("placeholders.brak-poziomu", "&70"));
            }
            int lvl = plugin.getPlayerJobLevel(player.getUniqueId(), jobId);
            String format = plugin.getConfig().getString("placeholders.format-poziomu", "&e%poziom%");
            return color(format.replace("%poziom%", String.valueOf(lvl)));
        }

        if (params.equalsIgnoreCase("exp")) {
            if (bezPracy) {
                return color(plugin.getConfig().getString("placeholders.brak-expa", "&70"));
            }
            int exp = plugin.getPlayerJobExp(player.getUniqueId(), jobId);
            String format = plugin.getConfig().getString("placeholders.format-expa", "&b%exp%");
            return color(format.replace("%exp%", String.valueOf(exp)));
        }

        if (params.equalsIgnoreCase("max_exp")) {
            if (bezPracy) {
                return color(plugin.getConfig().getString("placeholders.brak-expa", "&70"));
            }
            int lvl = plugin.getPlayerJobLevel(player.getUniqueId(), jobId);
            return String.valueOf(lvl * 100);
        }

        if (params.equalsIgnoreCase("wyplata")) {
            if (bezPracy) {
                return color(plugin.getConfig().getString("placeholders.brak-wyplaty", "&70.00$"));
            }
            double pay = plugin.getPlayerJobPay(player.getUniqueId(), jobId);
            String format = plugin.getConfig().getString("placeholders.format-wyplaty", "&2%kwota%$");
            return color(format.replace("%kwota%", String.format("%.2f", pay)));
        }

        return null;
    }

    private String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
