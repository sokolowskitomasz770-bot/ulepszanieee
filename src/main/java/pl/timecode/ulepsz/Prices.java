package pl.timecode.ulepsz;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

/** Ceny trzymane w config.yml: prices.<setId>.set / prices.<setId>.sword */
public final class Prices {

    private final UlepszPlugin plugin;

    public Prices(UlepszPlugin plugin) {
        this.plugin = plugin;
    }

    /** Dopisuje brakujace ceny (domyslne wg wzoru z config.yml). Nie rusza juz ustawionych. */
    public void load(List<MinestarBridge.Tier> tiers) {
        FileConfiguration c = plugin.getConfig();
        double base = c.getDouble("generator.base-price", 10000);
        double growth = c.getDouble("generator.growth", 1.35);
        double swordMul = c.getDouble("generator.sword-multiplier", 2.5);
        boolean changed = false;
        for (MinestarBridge.Tier t : tiers) {
            double set = Math.round(base * Math.pow(growth, t.star() - 10) / 100.0) * 100.0;
            double sword = Math.round(set * swordMul / 100.0) * 100.0;
            if (!c.contains("prices." + t.id() + ".set")) {
                c.set("prices." + t.id() + ".set", set);
                changed = true;
            }
            if (!c.contains("prices." + t.id() + ".sword")) {
                c.set("prices." + t.id() + ".sword", sword);
                changed = true;
            }
        }
        if (changed) plugin.saveConfig();
    }

    public double get(String setId, boolean sword) {
        return plugin.getConfig().getDouble("prices." + setId + (sword ? ".sword" : ".set"), 0);
    }

    public void set(String setId, boolean sword, double value) {
        plugin.getConfig().set("prices." + setId + (sword ? ".sword" : ".set"), value);
        plugin.saveConfig();
    }
}
