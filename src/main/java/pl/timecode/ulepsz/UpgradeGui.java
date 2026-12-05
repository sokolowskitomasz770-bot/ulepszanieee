package pl.timecode.ulepsz;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static pl.timecode.ulepsz.UlepszPlugin.c;

public final class UpgradeGui implements Listener {

    public enum Mode { PLAYER, ADMIN }

    private static final class Holder implements InventoryHolder {
        final Mode mode;
        Inventory inv;
        Holder(Mode mode) { this.mode = mode; }
        @Override public Inventory getInventory() { return inv; }
    }

    private record Pending(String setId, int star, boolean sword) {}

    /** Te same sloty co w glownym menu MinestarSety (10-16, 19-23). */
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23};
    private static final int CLOSE_SLOT = 31;

    private final UlepszPlugin plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();

    public UpgradeGui(UlepszPlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ otwieranie

    public void open(Player p, Mode mode) {
        Holder h = new Holder(mode);
        String title = plugin.getConfig().getString(
                mode == Mode.ADMIN ? "gui.admin-title" : "gui.player-title", "Ulepsz");
        Inventory inv = Bukkit.createInventory(h, 36, c(title));
        h.inv = inv;

        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);

        List<MinestarBridge.Tier> tiers = plugin.bridge().tiers();
        for (int i = 0; i < tiers.size() && i < SLOTS.length; i++) {
            inv.setItem(SLOTS[i], tile(p, mode, tiers, i));
        }
        inv.setItem(CLOSE_SLOT, named(Material.BARRIER, "&c&lZamknij"));

        p.openInventory(inv);
        plugin.sound(p, "click");
    }

    private ItemStack tile(Player p, Mode mode, List<MinestarBridge.Tier> tiers, int index) {
        MinestarBridge.Tier t = tiers.get(index);
        MinestarBridge.Tier next = index + 1 < tiers.size() ? tiers.get(index + 1) : null;

        ItemStack item = plugin.bridge().create(t, 0).clone();
        ItemMeta meta = item.getItemMeta();
        meta.addItemFlags(ItemFlag.values());

        List<Component> lore = new ArrayList<>();
        lore.add(c(""));
        if (mode == Mode.ADMIN) {
            lore.add(c("&7Ulepszenie: &6★" + t.star() + " &7→ " + (next == null ? "&cbrak" : "&6★" + next.star())));
            lore.add(c("&7Cena części setu: &f" + Eco.format(plugin.prices().get(t.id(), false))));
            lore.add(c("&7Cena miecza: &f" + Eco.format(plugin.prices().get(t.id(), true))));
            lore.add(c(""));
            lore.add(c("&8» &7Lewy klik: &fzmień cenę części setu"));
            lore.add(c("&8» &7Prawy klik: &fzmień cenę miecza"));
        } else if (next == null) {
            lore.add(c("&a&lMaksymalny poziom"));
        } else {
            int setCount = countOwned(p, t, false);
            int swordCount = countOwned(p, t, true);
            lore.add(c("&7Ulepszenie: &6★" + t.star() + " &7→ &6★" + next.star()));
            lore.add(c(""));
            lore.add(c("&eCzęść setu: &f" + Eco.format(plugin.prices().get(t.id(), false)) + " &7/ szt."));
            lore.add(c("&7Masz w ekwipunku: &f" + setCount));
            lore.add(c(""));
            lore.add(c("&eMiecz: &f" + Eco.format(plugin.prices().get(t.id(), true)) + " &7/ szt."));
            lore.add(c("&7Masz w ekwipunku: &f" + swordCount));
            lore.add(c(""));
            lore.add(c("&8» &7Lewy klik: &fulepsz części setu"));
            lore.add(c("&8» &7Prawy klik: &fulepsz miecz"));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack named(Material m, String name) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(c(name));
        it.setItemMeta(meta);
        return it;
    }

    // ------------------------------------------------------------------ klikanie

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;

        int slot = e.getSlot();
        if (slot == CLOSE_SLOT) {
            p.closeInventory();
            return;
        }
        int index = -1;
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) index = i;
        if (index < 0) return;

        List<MinestarBridge.Tier> tiers = plugin.bridge().tiers();
        if (index >= tiers.size()) return;
        MinestarBridge.Tier t = tiers.get(index);
        boolean sword = e.isRightClick();

        if (h.mode == Mode.ADMIN) {
            if (!p.hasPermission("ulepsz.admin")) return;
            pending.put(p.getUniqueId(), new Pending(t.id(), t.star(), sword));
            p.closeInventory();
            plugin.msg(p, "prompt",
                    "kind", plugin.raw(sword ? "kind-sword" : "kind-set"),
                    "star", String.valueOf(t.star()));
            return;
        }

        if (index + 1 >= tiers.size()) {
            plugin.msg(p, "max-level");
            plugin.sound(p, "fail");
            return;
        }
        upgrade(p, tiers, index, sword);
        // odswiez GUI (nowe ilosci)
        Inventory top = e.getView().getTopInventory();
        List<MinestarBridge.Tier> fresh = plugin.bridge().tiers();
        for (int i = 0; i < fresh.size() && i < SLOTS.length; i++) top.setItem(SLOTS[i], tile(p, Mode.PLAYER, fresh, i));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ ulepszanie

    private int countOwned(Player p, MinestarBridge.Tier t, boolean sword) {
        int n = 0;
        for (ItemStack it : p.getInventory().getContents()) {
            if (matches(it, t, sword)) n += Math.max(1, it.getAmount());
        }
        return n;
    }

    private boolean matches(ItemStack it, MinestarBridge.Tier t, boolean sword) {
        if (it == null || it.getType().isAir()) return false;
        String id = plugin.bridge().setId(it);
        if (id == null || !id.equals(t.id())) return false;
        int idx = plugin.bridge().pieceIndex(it);
        if (idx < 0 || idx >= t.materials().size()) return false;
        return t.isSword(idx) == sword;
    }

    private void upgrade(Player p, List<MinestarBridge.Tier> tiers, int index, boolean sword) {
        MinestarBridge.Tier from = tiers.get(index);
        MinestarBridge.Tier to = tiers.get(index + 1);

        if (!plugin.eco().available()) {
            plugin.msg(p, "no-economy");
            plugin.sound(p, "fail");
            return;
        }

        PlayerInventory inv = p.getInventory();
        ItemStack[] contents = inv.getContents();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < contents.length; i++) {
            if (matches(contents[i], from, sword)) slots.add(i);
        }
        if (slots.isEmpty()) {
            plugin.msg(p, "no-pieces", "star", String.valueOf(from.star()));
            plugin.sound(p, "fail");
            return;
        }

        double total = plugin.prices().get(from.id(), sword) * slots.size();
        double balance = plugin.eco().balance(p);
        if (balance < total) {
            plugin.msg(p, "not-enough", "price", Eco.format(total), "balance", Eco.format(balance));
            plugin.sound(p, "fail");
            return;
        }
        if (total > 0 && !plugin.eco().withdraw(p, total)) {
            plugin.msg(p, "not-enough", "price", Eco.format(total), "balance", Eco.format(balance));
            plugin.sound(p, "fail");
            return;
        }

        for (int slot : slots) {
            int pieceIdx = plugin.bridge().pieceIndex(contents[slot]);
            if (pieceIdx >= to.materials().size()) pieceIdx = to.materials().size() - 1;
            inv.setItem(slot, plugin.bridge().create(to, pieceIdx));
        }
        plugin.msg(p, "upgraded",
                "count", String.valueOf(slots.size()),
                "from", String.valueOf(from.star()),
                "to", String.valueOf(to.star()),
                "price", Eco.format(total));
        plugin.sound(p, "success");
    }

    // ------------------------------------------------------------------ edycja cen (czat)

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        Pending pd = pending.get(p.getUniqueId());
        if (pd == null) return;
        e.setCancelled(true);
        pending.remove(p.getUniqueId());
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (text.equalsIgnoreCase("anuluj") || text.equalsIgnoreCase("cancel")) {
                plugin.msg(p, "prompt-cancel");
                open(p, Mode.ADMIN);
                return;
            }
            Double value = parse(text);
            if (value == null) {
                plugin.msg(p, "prompt-invalid");
                open(p, Mode.ADMIN);
                return;
            }
            plugin.prices().set(pd.setId(), pd.sword(), value);
            plugin.msg(p, "price-set",
                    "kind", plugin.raw(pd.sword() ? "kind-sword" : "kind-set"),
                    "star", String.valueOf(pd.star()),
                    "price", Eco.format(value));
            open(p, Mode.ADMIN);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
    }

    private static Double parse(String s) {
        try {
            String t = s.toLowerCase().replace(" ", "").replace(',', '.').replace("$", "");
            double mul = 1;
            if (t.endsWith("k")) { mul = 1_000; t = t.substring(0, t.length() - 1); }
            else if (t.endsWith("m")) { mul = 1_000_000; t = t.substring(0, t.length() - 1); }
            double v = Double.parseDouble(t) * mul;
            if (Double.isNaN(v) || Double.isInfinite(v) || v < 0) return null;
            return v;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
