package com.example.crophud.client;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;

/**
 * Shared helpers for reflecting into {@code net.minecraft.*} classes/members whose names
 * differ between this mod's "named" (Yarn) source and a launched game's actual runtime names.
 *
 * <p>In a Loom dev environment, Minecraft classes are loaded under "named"/Yarn mappings, so a
 * literal {@code Class.forName("net.minecraft.client.render.RenderLayer")} happens to resolve.
 * But a distributed mod jar is remapped by {@code remapJar} from named to <em>intermediary</em>
 * at build time — a translation that only rewrites ordinary compile-time type/method/field
 * references (imports, {@code Foo.class}, method calls), never a bare string literal. So in a
 * real launched game, no class is actually named "net.minecraft.client.render.RenderLayer" and
 * {@code Class.forName} on that literal throws {@code ClassNotFoundException}.</p>
 *
 * <p>The fix is {@link FabricLoader}'s {@link MappingResolver}: look up the stable
 * <em>intermediary</em> ID (e.g. {@code net.minecraft.class_1921}, {@code method_62277} —
 * found once from this mod's local Yarn mapping files, not guessed) and translate it to
 * whatever name is active at runtime. Ordinary compile-time references (like
 * {@code DrawContext.class} or an already-resolved instance's {@code .getClass()}) don't need
 * this at all — only bare reflective name strings do.</p>
 */
final class MinecraftReflect {
    private MinecraftReflect() {
    }

    /** Resolves a class from its stable intermediary binary name, e.g. {@code "net.minecraft.class_1921"}. */
    static Class<?> resolveClass(String namedName, String intermediaryName) throws ClassNotFoundException {
        MappingResolver resolver = FabricLoader.getInstance().getMappingResolver();
        String runtimeName = resolver.mapClassName("intermediary", intermediaryName);
        try {
            return Class.forName(runtimeName);
        } catch (ClassNotFoundException e) {
            // Fall back to the named form in case this environment's resolver has no
            // intermediary mapping data (e.g. an unusual dev setup) but does recognize named.
            return Class.forName(resolver.mapClassName("named", namedName));
        }
    }

    /** Maps an intermediary method name (owner/name/descriptor all in intermediary form) to its runtime name. */
    static String mapMethodName(String ownerIntermediary, String nameIntermediary, String descriptorIntermediary) {
        return FabricLoader.getInstance().getMappingResolver()
                .mapMethodName("intermediary", ownerIntermediary, nameIntermediary, descriptorIntermediary);
    }

    /** Maps an intermediary field name (owner/name/descriptor all in intermediary form) to its runtime name. */
    static String mapFieldName(String ownerIntermediary, String nameIntermediary, String descriptorIntermediary) {
        return FabricLoader.getInstance().getMappingResolver()
                .mapFieldName("intermediary", ownerIntermediary, nameIntermediary, descriptorIntermediary);
    }
}
