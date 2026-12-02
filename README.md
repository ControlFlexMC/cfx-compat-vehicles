# cfx-compat-vehicles

Vehicle controller bridge for [ControlFlex](https://www.curseforge.com/minecraft/mc-mods/control-flex) — lets the controller
drive vehicles from mods that **poll raw GLFW key state** instead of reading Minecraft's input.

Currently supports **Immersive Vehicles (MTS)** on **Minecraft 1.12.2 / Forge**.


| Branch | Minecraft | Loader |
|---|---|---|
| `1.12.2` | 1.12.2 | Forge |
| `1.16.5` | 1.16.5 | Forge |
| `1.18.2` | 1.18.2 | Forge |
| `1.19.2` | 1.19.2 | Forge |
| `1.20.1` | 1.20.1 | Forge |
| `1.21.1` | 1.21.1 | NeoForge |
| `26.1` | 26.1.x | NeoForge |

Immersive Vehicles ships no Fabric build, so every branch is single-loader.

[中文文档](README_ZH.md)

## Why a separate mod

Immersive Vehicles reads its controls through `GLFW.glfwGetKey(window, keyCode)` — it never looks at
`KeyMapping` or `InputConstants`, so ControlFlex's `keyMapping` / `virtualKbm` / `glfwPoll` channels
cannot reach it. The GLFW layer itself is not injectable on Forge (library classes are loaded by the
system class loader and never pass through ModLauncher's transformer), so the bridge has to sit inside
the vehicle mod's own read path.

Keeping that mixin out of ControlFlex core means the core stays free of third-party dependencies, and a
failure here is contained to this mod instead of silently affecting every player.

## How it works

* `InterfaceInputMixin` hooks `mcinterface1122.InterfaceInput#isKeyPressed` and answers `true` for the
  four movement keys when ControlFlex says the player is steering.
* The discrete signal comes only from the four registered vehicle actions
  (`cfx_compat_vehicles:forward_throttle` …). Player movement impulses are no longer consulted, so
  rebinding throttle/brake to LT/RT actually removes the left stick from the vehicle control path.

* When the impulses are zero, the bridge falls back to the four registered vehicle actions
  (`cfx_compat_vehicles:forward_throttle` …), so it keeps working with analog movement turned off —
  where the stick drives those registered actions instead.
* Nothing is polled on a timer and no global key state is written: the answer is computed only when the
  vehicle actually asks, and a physically pressed key always wins.
* A small compat JSON (`mts.json`) is installed into ControlFlex's mods config directory so IV exposes a
  driving state-adaptation page; the bridge itself still reads ControlFlex's own signals, so there are no
  key rules to keep in sync with the core mod's config format.
* When an action is bound to **LT/RT**, `ControlsJoystickMixin` always feeds the continuous trigger value
  into IV's joystick path, regardless of the driving Move Mode or the global analog-movement setting.
  Stick directions still require **Analog Smooth** and analog movement to be enabled. Digital bindings
  keep using the existing key bridge, so each control can independently stay discrete.

## Driving layout

The bridge registers four vehicle actions under the vehicle mod's adaptation card:

- **Forward / Throttle** (`cfx_compat_vehicles:forward_throttle`)
- **Brake / Reverse** (`cfx_compat_vehicles:brake_reverse`)
- **Steer Left** (`cfx_compat_vehicles:steer_left`)
- **Steer Right** (`cfx_compat_vehicles:steer_right`)

Their Main-Layer defaults are left-stick up / down / left / right, held. The bundled `mts.json`
provides the same Main defaults for the `mts:builder_seat` driving state.

To move throttle/brake onto the triggers, use ControlFlex's **State Adaptation** page
(Mod Adaptation → the vehicle mod → `driving`):

1. Set **Forward / Throttle** and **Brake / Reverse** to the buttons you want.
2. Leave steering on the stick, or remap it the same way.
3. The state overrides apply only while riding a vehicle; Main keeps the left-stick defaults for
   normal gameplay.
4. For continuous throttle/brake, bind the action to **LT/RT** — no Move Mode requirement. For continuous
   steering from a stick direction, set **Move Mode** to **Analog Smooth**. Bindings to buttons remain discrete.

A ControlFlex build without State Adaptation still works through the registered Main defaults.

## Requirements

| | |
|---|---|
| Minecraft | 1.12.2 |
| Loader | Forge 14+ |
| ControlFlex | 0.9.0.3+ (API 0.9.2.5+) |
| Immersive Vehicles | 24.x — **optional**, the mod is inert without it |

## Known limitations

* **Immersive Vehicles' own key bindings are ignored.** The bridge uses Minecraft's movement keys. If you
  remapped `car.gas` / `car.turn_*` inside `config/mtsconfigclient.json`, the controller will send the
  wrong codes — reset IV's keyboard controls to `W/A/S/D` or leave them untouched.
* **Do not bind IV's built-in joystick.** If any IV control is assigned a joystick axis/button, IV sets
  `kbOverride` and ignores the keyboard entirely, which also disables this bridge.
* Stick-based analog injection requires the effective driving adaptation to be **Analog Smooth** and
  analog movement to be enabled; trigger bindings are exempt. A digital action binding intentionally
  falls back to the discrete key path for that control.
* The mixin targets a version-stamped package (`mcinterface1122`). Another Minecraft version needs its own
   build.

## Building

```bash
./gradlew build          # jar in build/libs/
tools/build-forge.sh     # build + deploy to the configured instance
```
