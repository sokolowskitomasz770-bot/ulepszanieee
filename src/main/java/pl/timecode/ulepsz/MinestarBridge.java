package pl.timecode.ulepsz;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Most do TimeCode-MinestarSety przez refleksje (nie trzeba dolaczac jara MinestarSety do kompilacji).
 */
public final class MinestarBridge {

    public record Tier(Object def, String id, int star, List<Material> materials) {
        public boolean isSword(int pieceIndex) {
            return pieceIndex >= 0 && pieceIndex < materials.size()
                    && materials.get(pieceIndex) == Material.NETHERITE_SWORD;
        }
    }

    private final Object manager;
    private final Method mSets, mGetSetId, mGetPieceIndex, mCreatePiece;
    private final Method sId, sStar, sItems, iMaterial;

    private MinestarBridge(Object manager, Method mSets, Method mGetSetId, Method mGetPieceIndex,
                           Method mCreatePiece, Method sId, Method sStar, Method sItems, Method iMaterial) {
        this.manager = manager;
        this.mSets = mSets;
        this.mGetSetId = mGetSetId;
        this.mGetPieceIndex = mGetPieceIndex;
        this.mCreatePiece = mCreatePiece;
        this.sId = sId;
        this.sStar = sStar;
        this.sItems = sItems;
        this.iMaterial = iMaterial;
    }

    public static MinestarBridge create(Plugin ms) throws Exception {
        ClassLoader cl = ms.getClass().getClassLoader();
        Object manager = ms.getClass().getMethod("getSetManager").invoke(ms);
        Class<?> mgrClass = manager.getClass();
        Class<?> setDef = Class.forName("pl.timecode.minestarsety.SetManager$SetDef", true, cl);
        Class<?> itemDef = Class.forName("pl.timecode.minestarsety.SetManager$ItemDef", true, cl);

        Method mSets = mgrClass.getMethod("sets");
        Method mGetSetId = mgrClass.getMethod("getSetId", ItemStack.class);
        Method mGetPieceIndex = mgrClass.getMethod("getPieceIndex", ItemStack.class);
        Method mCreatePiece = mgrClass.getMethod("createPiece", setDef, int.class);
        Method sId = setDef.getMethod("id");
        Method sStar = setDef.getMethod("star");
        Method sItems = setDef.getMethod("items");
        Method iMaterial = itemDef.getMethod("material");
        for (Method m : new Method[]{mSets, mGetSetId, mGetPieceIndex, mCreatePiece, sId, sStar, sItems, iMaterial}) {
            m.setAccessible(true);
        }
        return new MinestarBridge(manager, mSets, mGetSetId, mGetPieceIndex, mCreatePiece, sId, sStar, sItems, iMaterial);
    }

    /** Swieza lista setow posortowana od najmniejszej gwiazdki do najwiekszej. */
    public List<Tier> tiers() {
        List<Tier> out = new ArrayList<>();
        try {
            Collection<?> col = (Collection<?>) mSets.invoke(manager);
            for (Object def : col) {
                String id = (String) sId.invoke(def);
                int star = (Integer) sStar.invoke(def);
                List<?> items = (List<?>) sItems.invoke(def);
                List<Material> mats = new ArrayList<>();
                for (Object it : items) mats.add((Material) iMaterial.invoke(it));
                out.add(new Tier(def, id, star, mats));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Blad odczytu setow z MinestarSety", e);
        }
        out.sort(Comparator.comparingInt(Tier::star));
        return out;
    }

    /** Id seta, do ktorego nalezy przedmiot (null jesli to nie jest czesc seta). */
    public String setId(ItemStack item) {
        if (item == null || item.getType().isAir()) return null;
        try {
            return (String) mGetSetId.invoke(manager, item);
        } catch (Exception e) {
            return null;
        }
    }

    public int pieceIndex(ItemStack item) {
        try {
            Object r = mGetPieceIndex.invoke(manager, item);
            return r instanceof Integer i ? i : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    public ItemStack create(Tier tier, int pieceIndex) {
        try {
            return (ItemStack) mCreatePiece.invoke(manager, tier.def(), pieceIndex);
        } catch (Exception e) {
            throw new IllegalStateException("Nie mozna utworzyc czesci " + tier.id() + "#" + pieceIndex, e);
        }
    }
}
