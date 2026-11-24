package com.ifels.cfx.vehicles;

import com.ifels.controlflex.api.ControlFlexApi;
import com.ifels.controlflex.api.IControlFlexPlugin;
import com.ifels.controlflex.api.ICompatAssetInstaller;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/**
 * ControlFlex SPI 入口。
 *
 * <p>输入本身是<b>被动</b>的：不注册动作、不推送玩家状态，全部逻辑都在
 * {@code InterfaceInputMixin} 里按需计算。这里只负责把随 jar 打包的 compat JSON
 * 安装到 {@code config/controlflex/compat/mods/mts.json}，让 IV 的适配页出现
 * 「状态适配」标签。</p>
 */
public class CfxVehiclesPlugin implements IControlFlexPlugin {

    private static final Logger LOGGER = LogManager.getLogger("cfx-compat-vehicles");
    private static final String COMPAT_RESOURCE =
            "/assets/cfx_compat_vehicles/compat/" + CompatConfigInstaller.COMPAT_FILE_NAME;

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
        Path dest = modsDir == null
                ? null : modsDir.resolve(CompatConfigInstaller.COMPAT_FILE_NAME);
        if (dest != null && !CompatConfigInstaller.needsOverwrite(bundled, dest)) {
            return;
        }
        if (installer.install(COMPAT_RESOURCE, CompatConfigInstaller.COMPAT_FILE_NAME)) {
            LOGGER.info("[cfx-compat-vehicles] Installed {} (SHA-1 differed or file missing)",
                    CompatConfigInstaller.COMPAT_FILE_NAME);
        } else {
            LOGGER.warn("[cfx-compat-vehicles] Failed to install {}",
                    CompatConfigInstaller.COMPAT_FILE_NAME);
        }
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
