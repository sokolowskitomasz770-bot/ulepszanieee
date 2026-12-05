package pl.timecode.ulepsz;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;
import java.util.Locale;

/** Ekonomia przez Vault (refleksja - Vault nie jest potrzebny przy kompilacji). */
public final class Eco {

    private Object provider;
    private Method getBalance, withdraw;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private boolean ensure() {
        if (provider != null) return true;
        try {
            Class<?> eco = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider rsp = Bukkit.getServicesManager().getRegistration((Class) eco);
            if (rsp == null) return false;
            provider = rsp.getProvider();
            getBalance = eco.getMethod("getBalance", OfflinePlayer.class);
            withdraw = eco.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            return true;
        } catch (Throwable t) {
            provider = null;
            return false;
        }
    }

    public boolean available() {
        return ensure();
    }

    public double balance(OfflinePlayer p) {
        if (!ensure()) return 0;
        try {
            return ((Number) getBalance.invoke(provider, p)).doubleValue();
        } catch (Exception e) {
            return 0;
        }
    }

    public boolean withdraw(OfflinePlayer p, double amount) {
        if (!ensure()) return false;
        try {
            Object resp = withdraw.invoke(provider, p, amount);
            Method ok = resp.getClass().getMethod("transactionSuccess");
            return (Boolean) ok.invoke(resp);
        } catch (Exception e) {
            return false;
        }
    }

    public static String format(double v) {
        return String.format(Locale.US, "%,.0f", v).replace(',', ' ') + "$";
    }
}
