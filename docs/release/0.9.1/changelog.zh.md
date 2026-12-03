> [English](changelog.md)

## 0.9.1 — 功能更新

Immersive Vehicles 手柄驾驶新增功能。

### 新增

*   **专属载具动作** —— `cfx_compat_vehicles:forward_throttle`、`brake_reverse`、`steer_left`、`steer_right` 注册到 ControlFlex 的 Immersive Vehicles 组，Main 默认绑左摇杆方向，并带本地化名称。
*   **状态适配页** —— 随包 `mts.json` 为 `mts:builder_seat` 增加 `driving` 页面，可把油门/刹车改到扳机而不影响走路绑定。
*   **连续模拟控制** —— 在 `Analog Smooth` 且动作绑定到可模拟输入时，ControlFlex 的连续值会送入 IV 摇杆路径；普通按钮仍走离散按键。
*   **扳机油门/刹车** —— LT/RT 绑定始终走模拟量，不受移动模式和全局「模拟移动」开关限制。
*   **座椅重连稳定** —— mixin 避免客户端重载后 IV 的座椅闩锁丢弃有效座椅。
*   **覆盖全部维护版本** —— Minecraft 1.20.1、1.21.1、26.1.2、1.19.2、1.18.2、1.16.5、1.12.2 均有构建。

需要 **Control Flex 0.9.1+** 与 **Immersive Vehicles 24.x**（26.1 为 25.0.0）—— 可选，仅客户端生效。
