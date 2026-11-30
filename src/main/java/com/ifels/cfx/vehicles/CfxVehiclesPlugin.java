package com.ifels.cfx.vehicles;

import com.ifels.controlflex.api.ActionLayer;
import com.ifels.controlflex.api.ActionRegistration;
import com.ifels.controlflex.api.BindingLayer;
import com.ifels.controlflex.api.ControlFlexApi;
import com.ifels.controlflex.api.DefaultBinding;
import com.ifels.controlflex.api.IActionRegistrar;
import com.ifels.controlflex.api.IControlFlexAction;
import com.ifels.controlflex.api.IControlFlexPlugin;
import com.ifels.controlflex.api.ICompatAssetInstaller;
import com.ifels.controlflex.api.TriggerMode;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ControlFlex SPI 入口（Minecraft 1.12.2 / Forge 14+）。
 *
 * <p>这里注册 4 个载具动作，并把随 jar 打包的 compat JSON 安装到
 * {@code config/controlflex/compat/mods/mts.json}（保留本分支的 SHA-1 覆盖门控）。
 * 真正的输入读取仍然在 {@code InterfaceInputMixin} 里按需计算。</p>
 */
public class CfxVehiclesPlugin implements IControlFlexPlugin {

    private static final Logger LOGGER = LogManager.getLogger("cfx-compat-vehicles");

    public static final String COMPAT_FILE_NAME = CompatConfigInstaller.COMPAT_FILE_NAME;
    private static final String COMPAT_RESOURCE =
            "/assets/cfx_compat_vehicles/compat/" + COMPAT_FILE_NAME;

    private static final Map<String, IControlFlexAction> ACTIONS = new LinkedHashMap<>();

    @Override
    public String getModId() {
        return CfxVehiclesMod.MOD_ID;
    }

    @Override
    public void onInstallCompatConfigs(ICompatAssetInstaller installer) {
        Path modsDir = resolveModsDir();
        byte[] bundled = readResource(COMPAT_RESOURCE);
        if (bundled == null) {
            LOGGER.warn("[cfx-compat-vehicles] Bundled compat resource missing: {}", COMPAT_RESOURCE);
            return;
        }
        Path dest = modsDir == null ? null : modsDir.resolve(COMPAT_FILE_NAME);
        if (dest != null && !CompatConfigInstaller.needsOverwrite(bundled, dest)) {
            return;
        }
        if (installer.install(COMPAT_RESOURCE, COMPAT_FILE_NAME)) {
            LOGGER.info("[cfx-compat-vehicles] Installed {} (SHA-1 differed or file missing)",
                    COMPAT_FILE_NAME);
        } else {
            LOGGER.warn("[cfx-compat-vehicles] Failed to install {}", COMPAT_FILE_NAME);
        }
    }

    @Override
    public void onRegisterActions(IActionRegistrar registrar) {
        ACTIONS.clear();
        if (!Loader.isModLoaded("mts")) {
            LOGGER.info("[cfx-compat-vehicles] MTS not loaded; vehicle actions not registered");
            return;
        }
        if (!requireApiVersion("0.9.2.5")) {
            LOGGER.warn("[cfx-compat-vehicles] ControlFlex API is too old for layer-scoped "
                    + "vehicle actions; registration skipped");
            return;
        }
        for (VehicleControl control : VehicleControl.values()) {
            IControlFlexAction handle = registrar.register(
                    ActionRegistration.builder(control.actionId())
                            .nameKey(control.nameKey())
                            .groupModId("mts")
                            .layer(ActionLayer.IN_GAME)
                            .defaultBinding(DefaultBinding.of(control.defaultButton(),
                                            TriggerMode.HOLD)
                                    .inLayer(BindingLayer.MAIN))
                            .build());
            ACTIONS.put(control.actionId(), handle);
            LOGGER.info("[cfx-compat-vehicles] Registered {} ({})", control.nameKey(),
                    control.actionId());
        }
    }

    /** Registered-action state used by the IV input mixin. */
    public static boolean isActionActive(String actionId) {
        IControlFlexAction handle = ACTIONS.get(actionId);
        return handle != null && handle.isActive();
    }

    @Override
    public void onControlFlexReady() {
        if (!ControlFlexApi.isAvailable()) {
            LOGGER.warn("[cfx-compat-vehicles] ControlFlex API not available — vehicle bridge disabled");
        }
    }

    private static Path resolveModsDir() {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.gameDir == null) {
                return null;
            }
            return mc.gameDir.toPath().resolve(CompatConfigInstaller.MODS_RELATIVE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] readResource(String path) {
        try (InputStream in = CfxVehiclesPlugin.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }
}
