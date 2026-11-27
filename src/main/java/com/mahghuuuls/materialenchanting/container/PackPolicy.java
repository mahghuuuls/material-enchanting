package com.mahghuuuls.materialenchanting.container;

import java.lang.reflect.Method;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;

/** Server-only optional policy lookups. An unsupported installed policy cannot authorize a debit. */
public final class PackPolicy {
    private static final boolean LIMITED = Loader.isModLoaded("onlysomanyenchants");
    private static final boolean CONTROLLED = Loader.isModLoaded("enchcontrol");
    private static final Method CAP = method(LIMITED, "com.mahghuuuls.onlysomanyenchants.config.ModConfig", "getEffectiveCap");
    private static final Method COUNT = method(LIMITED, "com.mahghuuuls.onlysomanyenchants.core.ItemEnchantmentSanitizer",
            "countDistinctEnchantments", ItemStack.class);
    private static final String WRAPPER = "austeretony.enchcontrol.common.enchantment.EnchantmentWrapper";
    private static final Method GET = method(CONTROLLED, WRAPPER, "get", Enchantment.class);
    private static final Method ENABLED = method(CONTROLLED, WRAPPER, "isEnabled");

    private static final Method MAX_LEVEL = method(CONTROLLED, WRAPPER, "getMaxLevel");

    private static Method method(boolean present, String type, String name, Class<?>... args) {
        if (!present) return null;
        try { return Class.forName(type).getMethod(name, args); }
        catch (ReflectiveOperationException | LinkageError ex) { return null; }
    }

    public enum Availability {
        ENABLED(""), DISABLED("disabled by pack policy; enable the enchantment or remove this recipe"),
        UNAVAILABLE("cannot read enchantment policy; check the installed Enchantments Control version");
        public final String diagnostic;
        Availability(String diagnostic) { this.diagnostic = diagnostic; }
    }

    public static Availability availability(Enchantment enchant) {
        if (!CONTROLLED) return Availability.ENABLED;
        if (GET == null || ENABLED == null) return Availability.UNAVAILABLE;
        try {
            Object wrapper = GET.invoke(null, enchant);
            if (wrapper == null) return Availability.UNAVAILABLE;
            Object enabled = ENABLED.invoke(wrapper);
            if (!(enabled instanceof Boolean)) return Availability.UNAVAILABLE;
            return (Boolean) enabled ? Availability.ENABLED : Availability.DISABLED;
        } catch (ReflectiveOperationException | LinkageError ex) { return Availability.UNAVAILABLE; }
    }

    /** A negative result means the installed provider could not supply its limit. */
    public static int maximum(Enchantment enchant) {
        if (!CONTROLLED) return enchant.getMaxLevel();
        if (GET == null || MAX_LEVEL == null) return -1;
        try {
            Object wrapper = GET.invoke(null, enchant);
            Object value = wrapper == null ? null : MAX_LEVEL.invoke(wrapper);
            return value instanceof Integer ? (Integer) value : -1;
        } catch (ReflectiveOperationException | LinkageError ex) { return -1; }
    }

    static String capReason(ItemStack gear, boolean upgrade) {
        if (!LIMITED) return "";
        if (CAP == null || COUNT == null) return "policy_error";
        try {
            Object cap = CAP.invoke(null);
            Object count = COUNT.invoke(null, gear);
            if (!(cap instanceof Integer) || !(count instanceof Integer)) return "policy_error";
            long after = (Integer) count + (upgrade ? 0L : 1L);
            return after > (Integer) cap ? "cap" : "";
        } catch (ReflectiveOperationException | LinkageError ex) { return "policy_error"; }
    }

    private PackPolicy() {}
}
