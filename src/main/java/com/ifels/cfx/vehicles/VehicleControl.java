package com.ifels.cfx.vehicles;

import com.ifels.controlflex.api.ButtonName;

/**
 * 载具的四个方向槽位。纯逻辑，不依赖 Minecraft 类型，便于单测。
 *
 * <p>每个槽位只对应一个在 ControlFlex 注册的载具动作。离散按键桥只查这些动作的状态，
 * 不再读玩家的移动脉冲；因此用户把动作改绑到 LT/RT 或其他输入后，载具行为会完全跟随绑定，
 * 左摇杆不会再通过移动脉冲偷偷驱动油门/刹车/转向。连续模拟量仍由
 * {@code VehicleAnalogInput} 按当前绑定解析。</p>
 */
public enum VehicleControl {

    /** 前进 - IV 的 {@code car.gas}。 */
    FORWARD("cfx_compat_vehicles:forward_throttle",
            "cfx_compat_vehicles.action.forward_throttle", ButtonName.LEFT_STICK_UP),
    /** 后退 / 刹车 - IV 的 {@code car.brake}。 */
    BACKWARD("cfx_compat_vehicles:brake_reverse",
            "cfx_compat_vehicles.action.brake_reverse", ButtonName.LEFT_STICK_DOWN),
    /** 左转 - IV 的 {@code car.turn_l}。 */
    LEFT("cfx_compat_vehicles:steer_left",
            "cfx_compat_vehicles.action.steer_left", ButtonName.LEFT_STICK_LEFT),
    /** 右转 - IV 的 {@code car.turn_r}。 */
    RIGHT("cfx_compat_vehicles:steer_right",
            "cfx_compat_vehicles.action.steer_right", ButtonName.LEFT_STICK_RIGHT);

    private final String actionId;
    private final String nameKey;
    private final String defaultButton;

    VehicleControl(String actionId, String nameKey, String defaultButton) {
        this.actionId = actionId;
        this.nameKey = nameKey;
        this.defaultButton = defaultButton;
    }

    /** 驱动本槽位的 ControlFlex 动作。 */
    public String actionId() {
        return actionId;
    }

    /** ControlFlex 语言键。 */
    public String nameKey() {
        return nameKey;
    }

    /** Main Layer 默认手柄按钮。 */
    public String defaultButton() {
        return defaultButton;
    }
}
