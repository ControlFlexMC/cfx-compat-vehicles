package com.ifels.cfx.vehicles.mixin;

import net.minecraft.launchwrapper.Launch;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.jar.JarFile;

/**
 * Makes the Immersive Vehicles jar visible to the launch classloader <b>before</b> Mixin resolves
 * this config's target class.
 *
 * <h2>Why this is needed</h2>
 * {@code cfx-compat-vehicles.mixins.json} targets {@code mcinterface1122.InterfaceInput}, a class
 * that belongs to another mod (Immersive Vehicles), not to this jar. On 1.12.2 Mixin prepares every
 * registered config, targets included, during the FIRST class transform -- which happens while
 * Minecraft is still launching, before FML adds the mod jars to the classloader. The lookup fails,
 * and launchwrapper remembers the failure in {@code LaunchClassLoader.negativeResourceCache}. When
 * FML later loads the class for real, {@code getClassBytes} returns {@code null} from that cache,
 * {@code runTransformers} returns {@code null}, and {@code defineClass} throws
 * {@code NullPointerException} at {@code LaunchClassLoader.findClass:182}; FML wraps it as
 * {@code ClassNotFoundException} and the launch dies.
 *
 * <h2>Why a config plugin</h2>
 * Mixin calls {@link IMixinConfigPlugin#onLoad(String)} from {@code MixinConfig.onSelect()}, which
 * runs in {@code MixinProcessor.selectConfigs()} before {@code prepareConfigs()} resolves any
 * target. Adding the target's jar here -- and only this jar -- makes the lookup succeed, so the
 * mixin is prepared normally and applied when the class is really defined. It also avoids forcing
 * a late {@code MixinProcessor.select()} (what MixinBooter does) and avoids preloading every mod jar.
 *
 * <p>The jar is located by content, not by name: any jar under {@code mods/} that contains
 * {@code mcinterface1122/InterfaceInput.class}. A failure here is logged and does not throw; the
 * mixin is then skipped like before, and the rest of the game is unaffected.</p>
 */
public final class InterfaceInputMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LogManager.getLogger("cfx-compat-vehicles");
    private static final String TARGET_ENTRY = "mcinterface1122/InterfaceInput.class";

    /** {@code onLoad} may run once per select; the jar only needs to be added once. */
    private static boolean targetJarExposed;

    @Override
    public void onLoad(String mixinPackage) {
        exposeTargetJar();
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        // The target only loads when Immersive Vehicles is installed, so there is nothing to gate.
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    private static void exposeTargetJar() {
        if (targetJarExposed) {
            return;
        }
        targetJarExposed = true;
        try {
            File mods = modsDirectory();
            if (mods == null) {
                LOGGER.warn("[cfx-compat-vehicles] cannot locate the mods directory; "
                        + "the vehicle mixin target may stay unresolved");
                return;
            }
            File[] jars = mods.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".jar"));
            if (jars != null) {
                for (File jar : jars) {
                    if (!containsTarget(jar)) {
                        continue;
                    }
                    URL url = jar.toURI().toURL();
                    if (!Launch.classLoader.getSources().contains(url)) {
                        Launch.classLoader.addURL(url);
                        LOGGER.info("[cfx-compat-vehicles] exposed {} to the launch classloader "
                                        + "so Mixin can resolve {}", jar.getName(),
                                TARGET_ENTRY.replace('/', '.'));
                    }
                    return;
                }
            }
            LOGGER.warn("[cfx-compat-vehicles] no jar in {} contains {}; "
                    + "the vehicle mixin will be skipped", mods, TARGET_ENTRY);
        } catch (Throwable t) {
            LOGGER.warn("[cfx-compat-vehicles] could not expose the Immersive Vehicles jar: {}",
                    t.toString());
        }
    }

    /** The jar normally sits in {@code mods/}; in a dev run fall back to {@code user.dir/mods}. */
    private static File modsDirectory() {
        try {
            URL self = InterfaceInputMixinPlugin.class.getProtectionDomain().getCodeSource().getLocation();
            File location = new File(self.toURI());
            File parent = location.isFile() ? location.getParentFile() : null;
            if (parent != null && parent.isDirectory()) {
                return parent;
            }
        } catch (Throwable ignored) {
            // Fall through to the working-directory guess.
        }
        File fallback = new File(System.getProperty("user.dir", "."), "mods");
        return fallback.isDirectory() ? fallback : null;
    }

    private static boolean containsTarget(File jar) {
        try (JarFile file = new JarFile(jar)) {
            return file.getEntry(TARGET_ENTRY) != null;
        } catch (IOException ignored) {
            return false;
        }
    }
}
