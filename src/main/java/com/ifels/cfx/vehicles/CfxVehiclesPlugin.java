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
import net.minecraftforge.fml.ModList;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ControlFlex SPI 入口。
 *
 * <p>这里注册 4 个载具动作，并把随 jar 打包的 compat JSON 安装到 ControlFlex 的
 * mods 适配目录。真正的输入读取仍然在 {@code InterfaceInputMixin} 里按需计算。</p>
 */
public class CfxVehiclesPlugin implements IControlFlexPlugin {

    private static final Logger LOGGER = LogManager.getLogger("cfx-compat-vehicles");

    public static final String COMPAT_FILE_NAME = "mts.json";
    private static final String COMPAT_RESOURCE =
            "/assets/cfx_compat_vehicles/compat/" + COMPAT_FILE_NAME;

    private static final Map<String, IControlFlexAction> ACTIONS = new LinkedHashMap<>();

    @Override
    public String getModId() {
        return CfxVehiclesMod.MOD_ID;
    }

    @Override
    public void onInstallCompatConfigs(ICompatAssetInstaller installer) {
        if (!installer.install(COMPAT_RESOURCE, COMPAT_FILE_NAME)) {
            LOGGER.warn("[cfx-compat-vehicles] Failed to install {} — IV's driving state "
                            + "adaptation will not be listed as a ControlFlex screen page",
                    COMPAT_FILE_NAME);
        } else {
            LOGGER.info("[cfx-compat-vehicles] Installed {}", COMPAT_FILE_NAME);
        }
    }

    @Override
    public void onRegisterActions(IActionRegistrar registrar) {
        ACTIONS.clear();
        if (!ModList.get().isLoaded("mts")) {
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
}
