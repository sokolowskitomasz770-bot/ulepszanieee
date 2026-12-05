package pl.timecode.ulepsz;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class UlepszPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    private static final LegacyComponentSerializer LEG =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private MinestarBridge bridge;
    private Eco eco;
    private Prices prices;
    private UpgradeGui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        Plugin ms = getServer().getPluginManager().getPlugin("TimeCode-MinestarSety");
        if (ms == null || !ms.isEnabled()) {
            getLogger().severe("Brak pluginu TimeCode-MinestarSety - wylaczam.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            bridge = MinestarBridge.create(ms);
        } catch (Exception e) {
            getLogger().severe("Nie udalo sie podpiac pod TimeCode-MinestarSety (zla wersja?): " + e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        eco = new Eco();
        prices = new Prices(this);
        prices.load(bridge.tiers());
        gui = new UpgradeGui(this);
        getServer().getPluginManager().registerEvents(gui, this);

        for (String name : new String[]{"ulepsz", "aulepsz"}) {
            var cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(this);
                cmd.setTabCompleter(this);
            }
        }
        if (!eco.available()) {
            getLogger().warning("Nie znaleziono Vault/ekonomii - ulepszanie bedzie dzialac dopiero po jej zaladowaniu.");
        }
    }

    public MinestarBridge bridge() { return bridge; }
    public Eco eco() { return eco; }
    public Prices prices() { return prices; }

    public static Component c(String s) {
        return LEG.deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public String raw(String key) {
        return getConfig().getString("messages." + key, "&c[brak: " + key + "]");
    }

    public void msg(Player p, String key, String... kv) {
        String s = raw(key);
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace("{" + kv[i] + "}", kv[i + 1]);
        p.sendMessage(c(raw("prefix") + s));
    }

    public void sound(Player p, String key) {
        try {
            Sound s = Sound.valueOf(getConfig().getString("gui.sounds." + key, "UI_BUTTON_CLICK"));
            p.playSound(p.getLocation(), s, 1f, 1f);
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        boolean admin = cmd.getName().equalsIgnoreCase("aulepsz");
        if (!sender.hasPermission(admin ? "ulepsz.admin" : "ulepsz.use")) {
            sender.sendMessage(c(raw("prefix") + raw("no-permission")));
            return true;
        }
        if (admin && args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            prices.load(bridge.tiers());
            sender.sendMessage(c(raw("prefix") + raw("reloaded")));
            return true;
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage(c(raw("prefix") + raw("only-player")));
            return true;
        }
        gui.open(p, admin ? UpgradeGui.Mode.ADMIN : UpgradeGui.Mode.PLAYER);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (cmd.getName().equalsIgnoreCase("aulepsz") && args.length == 1 && sender.hasPermission("ulepsz.admin")) {
            return "reload".startsWith(args[0].toLowerCase()) ? List.of("reload") : List.of();
        }
        return List.of();
    }
}
