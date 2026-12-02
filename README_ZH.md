# cfx-compat-vehicles

ControlFlex ↔ 载具桥接模组 — 让手柄能驾驶那些**直接轮询 GLFW 按键状态**、而不读 Minecraft 输入的模组载具。

目前支持 **Immersive Vehicles (MTS)**，对应 **Minecraft 1.19.2 / Forge**。

| 分支 | Minecraft | 加载器 |
|---|---|---|
| `1.12.2` | 1.12.2 | Forge |
| `1.16.5` | 1.16.5 | Forge |
| `1.18.2` | 1.18.2 | Forge |
| `1.19.2` | 1.19.2 | Forge |
| `1.20.1` | 1.20.1 | Forge |
| `1.21.1` | 1.21.1 | NeoForge |
| `26.1` | 26.1.x | NeoForge |

Immersive Vehicles 没有 Fabric 构建，因此每个分支都是单加载器。

[English](README.md)

## 为什么需要独立一个模组

Immersive Vehicles 的操控走 `GLFW.glfwGetKey(window, keyCode)` —— 它既不读 `KeyMapping` 也不读
`InputConstants`，所以 ControlFlex 的 `keyMapping` / `virtualKbm` / `glfwPoll` 三条通道都到不了它。
而 GLFW 这一层在 Forge 上不可注入（库类由系统类加载器加载，不经过 ModLauncher 的变换器），
因此桥必须落在载具模组自己的读键路径里。

把这段 mixin 留在 ControlFlex 核心里，意味着核心要背上第三方依赖、且失败会静默影响所有玩家；
放到独立模组后，依赖是显式的，出问题也只影响这一个适配。

## 工作原理

* `InterfaceInputMixin` 注入 `mcinterface1192.InterfaceInput#isKeyPressed`，当 ControlFlex 认为玩家在转向时，
  对四个移动键返回 `true`。
* 信号源是玩家自己的 tick 级 `input.forwardImpulse` / `leftImpulse` —— 与原生移动用的是同一个值，
  且已经过 ControlFlex 的模拟策略与响应曲线。所以"玩家在动"和"载具看到按键"不可能互相矛盾。
* 脉冲为零时回落到本模组注册的四个载具动作（`cfx_compat_vehicles:forward_throttle` 等），
  这样关掉"模拟移动"也能用 —— 那种情况摇杆走的是这些注册动作。
* 没有任何定时轮询，也不写全局键状态：只在载具真的发问时才算一次，且物理按下的键永远优先。
* 动作绑定到 **LT/RT 扳机**时，`ControlsJoystickMixin` 始终把连续值送进 IV 的摇杆路径，不受 driving
  移动模式和全局「模拟移动」开关限制。绑定到摇杆方向的动作仍要求 **Analog Smooth** 且开启「模拟移动」。
  绑定到普通按钮的动作仍走离散按键路径，因此各控制可以分别决定使用模拟还是离散。

## 驾驶布局

本桥在载具模组的适配卡片下注册四个动作：

- **前进 / 油门**（`cfx_compat_vehicles:forward_throttle`）
- **刹车 / 倒车**（`cfx_compat_vehicles:brake_reverse`）
- **左转**（`cfx_compat_vehicles:steer_left`）
- **右转**（`cfx_compat_vehicles:steer_right`）

Main Layer 默认绑定为左摇杆上 / 下 / 左 / 右，模式为 HOLD。随包安装的 `mts.json`
为 `mts:builder_seat` 的 driving 状态提供相同的 Main 默认值。

要把油门/刹车挪到扳机上，用 ControlFlex 的 **状态适配** 页（模组适配 → 载具模组 → `driving`）：

1. 把 **前进 / 油门**、**刹车 / 倒车** 改成你想要的按键。
2. 转向可以留在摇杆，也可以照同样方式改。
3. 覆盖只在骑乘载具时生效；Main 仍然保留左摇杆默认值供普通游戏使用。
4. 需要连续油门/刹车时，把动作绑定到 **LT/RT 扳机**即可，无需改移动模式；需要摇杆方向的连续转向时，
   再把 **移动模式** 设为 **Analog Smooth**。绑定到普通按钮则保持离散。

没有状态适配的 ControlFlex 版本也能通过注册的 Main 默认值工作。

## 环境要求

| | |
|---|---|
| Minecraft | 1.19.2 |
| 加载器 | Forge 43+ |
| ControlFlex | 0.9.0.3+（API 0.9.2.5+） |
| Immersive Vehicles | 24.x —— **可选**，未安装时本模组不产生任何行为 |

## 已知局限

* **Immersive Vehicles 自己的键位会被忽略。** 本桥用的是 Minecraft 的移动键。如果你在
  `config/mtsconfigclient.json` 里改过 `car.gas` / `car.turn_*`，手柄发出的键码会对不上 ——
  请把 IV 的键盘控制恢复成 `W/A/S/D`，或保持默认不动。
* **不要给 IV 绑定它自带的摇杆。** 只要有任何 IV 控件被指派到手柄轴/按键，IV 就会置 `kbOverride`
  并完全忽略键盘，本桥随之失效。
* 摇杆方向的模拟注入要求当前生效的 driving 适配为 **Analog Smooth** 且开启「模拟移动」；扳机绑定不受
  这两项限制。绑定到普通按钮时，该控制会回退到离散按键路径。
* mixin 目标是带版本戳的包名（`mcinterface1192`）。换 Minecraft 版本需要单独构建。

## 构建

```bash
./gradlew build          # 产物在 build/libs/
tools/build-forge.sh     # 构建并部署到配置好的实例
```
