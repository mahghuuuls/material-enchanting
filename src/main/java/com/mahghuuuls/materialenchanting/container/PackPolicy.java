package com.mahghuuuls.materialenchanting.container;

import java.lang.reflect.Method;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;

/** Server-only optional policy lookups. An unsupported installed policy cannot authorize a debit. */
final class PackPolicy {
    private static final boolean LIMITED = Loader.isModLoaded("onlysomanyenchants");
    private static final boolean CONTROLLED = Loader.isModLoaded("enchcontrol");
    private static final Method CAP = method(LIMITED, "com.mahghuuuls.onlysomanyenchants.config.ModConfig", "getEffectiveCap");
    private static final Method COUNT = method(LIMITED, "com.mahghuuuls.onlysomanyenchants.core.ItemEnchantmentSanitizer",
            "countDistinctEnchantments", ItemStack.class);
    private static final String WRAPPER = "austeretony.enchcontrol.common.enchantment.EnchantmentWrapper";
    private static final Method GET = method(CONTROLLED, WRAPPER, "get", Enchantment.class);
    private static final Method ENABLED = method(CONTROLLED, WRAPPER, "isEnabled");

    private static Method method(boolean present, String type, String name, Class<?>... args) {
        if (!present) return null;
        try { return Class.forName(type).getMethod(name, args); }
        catch (ReflectiveOperationException | LinkageError ex) { return null; }
    }

    static boolean enabled(Enchantment enchant) {
        if (!CONTROLLED) return true;
        if (GET == null || ENABLED == null) return false;
        try {
            Object wrapper = GET.invoke(null, enchant);
            return wrapper == null || Boolean.TRUE.equals(ENABLED.invoke(wrapper));
        } catch (ReflectiveOperationException | LinkageError ex) { return false; }
    }

    static String capReason(ItemStack gear, boolean upgrade) {
        if (!LIMITED) return "";
        if (CAP == null || COUNT == null) return "policy_error";
        try {
            int cap = (Integer) CAP.invoke(null);
            long after = (Integer) COUNT.invoke(null, gear) + (upgrade ? 0L : 1L);
            return after > cap ? "cap" : "";
        } catch (ReflectiveOperationException | LinkageError ex) { return "policy_error"; }
    }

    private PackPolicy() {}
}
