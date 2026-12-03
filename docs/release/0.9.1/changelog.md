> [中文版](changelog.zh.md)

## 0.9.1 — Feature Update

New controller features for Immersive Vehicles.

### Added

*   **Dedicated vehicle actions** — `cfx_compat_vehicles:forward_throttle`, `brake_reverse`, `steer_left` and `steer_right` are registered with ControlFlex under the Immersive Vehicles group, with left-stick Main defaults and localised names.
*   **State Adaptation page** — bundled `mts.json` adds a `driving` page for `mts:builder_seat`, so throttle/brake can be moved to triggers without changing walking bindings.
*   **Continuous analog control** — with `Analog Smooth` and an analog-capable binding, ControlFlex values feed IV's joystick path; digital buttons stay discrete.
*   **Trigger throttle/brake** — LT/RT bindings are always analog, regardless of Move Mode or the global analog-movement setting.
*   **Stable seat reattach** — a mixin prevents IV's seat latch from dropping a valid seat after a client-side reload.
*   **All maintained versions** — builds for Minecraft 1.20.1, 1.21.1, 26.1.2, 1.19.2, 1.18.2, 1.16.5 and 1.12.2.

Requires **Control Flex 0.9.1+** and **Immersive Vehicles 24.x** (25.0.0 on 26.1) — optional, client-side only.
