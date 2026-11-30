# Immersive Vehicles 调研报告：驾驶目标、模拟油门/刹车与连续量注入可行性

- 日期：2026-11-29
- 调研对象：`Immersive Vehicles-1.20.1-24.0.0.jar`（modid `mts`，路径 `~/.prism/instances/1.20.1-forge/minecraft/mods/`）
- 方法：CFR 0.152 全量反编译（462 个 java 到 `/tmp/iv-decomp`），逐类核对输入与控制链路
- 目的：为 `cfx-compat-vehicles` 的载具桥接提供事实依据——驾驶时 ControlFlex 拿到什么 id、原模组是否支持分级油门/刹车、能否用反射注入连续模拟量

---

## 结论速览

| 问题 | 结论 |
|---|---|
| driving 时拿到什么 id | 实体 id `mts:builder_seat`，运行时类 `mcinterface1201.BuilderEntityLinkedSeat`（**座位桥接实体**，不是载具本体） |
| 油门/刹车支持等级吗 | **支持**，手柄轴原生 0~1 连续量；键盘路径只有 0 / 0.5 / 1.0 离散值或 ±0.01 递进 |
| 能用反射注入连续量吗 | **能**，关键对象几乎全是 public，纯反射零硬依赖即可；推荐直接发包路径 |

---

## 一、driving 目标 id

ControlFlex 的驾驶采样在 `StateContextSampler.sample()`：

```java
Entity vehicle = player.getVehicle();
String drivingClass = vehicle == null ? null : vehicle.getClass().getName();
String drivingId = vehicle == null ? null : entityTypeId(vehicle.getType()); // EntityType.getKey()
```

IV 侧 `player.getVehicle()` 返回的不是载具本体，而是**座位桥接实体**。

| 采样项 | 实际值 |
|---|---|
| `drivingEntityTypeId` | `mts:builder_seat` |
| `drivingClass` | `mcinterface1201.BuilderEntityLinkedSeat` |
| 载具本体桥接实体 | `mts:builder_existing`（`BuilderEntityExisting`），玩家不骑在它上面 |
| 渲染转发实体 | `mts:builder_rendering` |
| 物品 id | `mts:<packID>.<systemName>[subName]`，属于 HOLDING 状态，driving 拿不到 |
| 方块 id | 不参与 driving |

三者以 namespace `mts` 注册于 `ABuilderEntityBase.ENTITIES`。

**骑乘调用链：**

```
PartSeat.setRider()
  → AEntityB_Existing.setRider()        // rider.setRiding(this)  line 249
    → WrapperEntity.setRiding()          // new BuilderEntityLinkedSeat + startRiding  line 137
      → WrapperEntity.getEntityRiding()  // instanceof BuilderEntityLinkedSeat 读回
```

**对 ControlFlex 的意义：**

- compat `driving` target 应写 `mts:builder_seat` 或 `class:mcinterface1201.BuilderEntityLinkedSeat`。现有 `mts.json` 用的是 `mts:builder_seat`，正确。
- 设计文档里的 `mts:vehicle_car` / `class:mts.entity.EntityVehicle` 只是占位示例，实际不匹配。
- IV 全部载具（汽车/飞机/船）共用同一个座位实体 → driving id **无法区分具体车型**。要区分需扩展采样：`BuilderEntityLinkedSeat.entity`(PartSeat) → `.vehicleOn` → `.definition.packID/systemName`。
- 附带发现：`MCCompat.isVehicleKind()` 仅 `instanceof Boat`，不含 IV 座位实体 → `DrivingStateResolver.resolve()` 对 IV 返回 `NONE`，VEHICLE 输入量化策略不生效。state adaptation 的 driving 匹配走另一套 id 命中机制，仍可工作。

---

## 二、油门 / 刹车是否支持"等级"

**支持连续模拟量。** 核心逻辑在 `minecrafttransportsimulator/systems/ControlSystem.java`。

### 输入分支对照

| 对象 | 手柄轴（模拟量） | 键盘 / 按钮（离散） |
|---|---|---|
| 汽车油门 `CAR_GAS` | `getAxisState(true)` → 直接 set 到 `throttleVar`，**连续 0~1** | 普通车辆（默认 `simpleThrottle=true`）：0 / 0.5 / 1.0；`hasIncrementalThrottle=true` 车辆：每次 ±0.01 |
| 汽车刹车 `CAR_BRAKE` | `getAxisState(true)` → **连续 0~1** | `CAR_BRAKE_DIGITAL` 或键盘：0 或 1.0 |
| 飞机油门 `AIRCRAFT_THROTTLE` | 同上，**连续 0~1** | `THROTTLE_U/D` 每次 ±0.01（限幅 0~1） |
| 飞机刹车 `AIRCRAFT_BRAKE` | 同上，**连续 0~1** | `AIRCRAFT_BRAKE_DIGITAL`：0 或 1.0 |

汽车刹车有两套独立绑定：`CAR_BRAKE`（轴）与 `CAR_BRAKE_DIGITAL`（按钮），可并存；`simpleThrottle=true` 分支里刹车同样走连续轴值。另有 `CAR_SLOW`（MOD+方向）做半油门。

### 轴值来源与处理

- `mcinterface1201.InterfaceInput` 用 GLFW `glfwGetJoystickAxes` 直接轮询。
- `ControlsJoystick.getAxisState(ignoreDeadzone)`：按 `axisMinTravel / axisMaxTravel` 把原始轴值归一化到 0~1，支持 `invertedAxis` 反转与死区。
- `throttleVar` / `brakeVar` 是 `ComputedVariable`，上限 `MAX_THROTTLE = MAX_BRAKE = 1.0`。
- 默认配置 `simpleThrottle=true`、`halfThrottle=false`、`useShifter=false`（`JSONConfigClient`）。
- `isJoystickActive()` 判定：`!joysticksInhibited && inputInterface.isJoystickPresent(config.joystickName)`。

### 关键限制

连续等级只有 **IV 自己通过 GLFW 识别到手柄** 时才有。经 ControlFlex 把手柄转成键盘按键送入（`InterfaceInputMixin.isKeyPressed`），IV 只能看到 0/0.5/1.0 或 ±0.01 递进，"轻踩/重踩"被抹平。这正是当前桥接方案的天花板。

---

## 三、反射注入连续量的可行性

**结论：可行。** 这正是现有 `InterfaceInputMixin` 所在类的下一步。

### 三条路径

| 路径 | 做法 | 评价 |
|---|---|---|
| **A. 直接发包（推荐）** | 反射拿到载具的 `throttleVar`/`brakeVar`，构造 `PacketEntityVariableSet(var, 0~1)` 发服务端 | 最简单，走 IV 自己的控制路径，值直接是连续 double |
| B. 代理 `inputInterface` | 反射替换 `InterfaceManager.inputInterface`（public static、非 final）为动态代理，拦截 `getJoystickAxisValue`/`isJoystickPresent` | 可行但麻烦，还要骗过 `axisMinTravel != axisMaxTravel` 校验 |
| C. Mixin `getJoystickAxisValue` | 在现有 `InterfaceInputMixin` 加 `@Inject(RETURN, cancellable)` | 最省事的改造，复用 IV 原生连续路径 |

### 路径 A 的反射链

```
mc.player.getVehicle()
  └─ BuilderEntityLinkedSeat          // .entity 字段 public，实际是 PartSeat
       └─ PartSeat.vehicleOn           // public final，EntityVehicleF_Physics
            ├─ .throttleVar            // public final ComputedVariable
            └─ .brakeVar               // public final ComputedVariable

InterfaceManager.packetInterface       // public static IInterfacePacket
  .sendToServer(new PacketEntityVariableSet(var, value))
```

发包后服务端 `handle()` 执行 `getOrCreateVariable(key).setTo(value, false)`，再由 `APacketEntity.handle()` 广播所有客户端——与 IV 自身 `ControlSystem` 发油门包同一条路，服务端物理、引擎响应曲线自动生效。

字段均 public，`Class.forName` + `getField` 即可，无需 `setAccessible(true)`，不引入对 IV 的编译期硬依赖。

### 路径 A 的风险：与 IV 自身发包竞争

`ControlSystem.controlCar` 每 tick 也在发油门/刹车包，但有 `throttleRequestLastCheck` / `brakeRequestLastCheck` 门控——只在请求值变化时发。连续值注入需让那边保持稳定、别来回跳，否则会被它的离散值覆盖。配合现有按键路径时，保持 gas 键持续 active 使其稳定在 1.0 是一个简单办法；更彻底的方案是路径 C，让 IV 自己读连续值。

---

## 四、落地建议

1. **短期**：保持现状（离散按键桥接），`mts.json` 的 `mts:builder_seat` target 已正确。
2. **中期**：优先评估路径 C——在 `InterfaceInputMixin` 追加 `getJoystickAxisValue` 注入，把 ControlFlex 的摇杆连续值喂给 IV，使其走原生模拟路径，从根本上解决"轻重踩"丢失问题。
3. **备选**：路径 A 直接发包，适合不想碰 IV 输入接口、只需在特定动作下精确设定油门/刹车值的场景；注意发包竞争。
4. 若需要按车型区分驾驶适配，扩展 `StateContextSampler` 读取 `PartSeat.vehicleOn.definition` 的 packID/systemName。

---

*本报告基于反编译静态分析，所有结论均以 24.0.0 版本 jar 为准；升级 IV 版本后需复核类名与字段。*
