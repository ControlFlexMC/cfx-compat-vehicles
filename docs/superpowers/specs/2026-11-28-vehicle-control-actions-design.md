# Vehicle Control Actions — Design

Date: 2026-11-28
Status: reviewed twice; approved for implementation planning
Repositories: `control-flex-api`, `control-flex-1.20.1`, `cfx-compat-vehicles`

## Goal

Register four vehicle-control actions with ControlFlex and make them the bridge's
actual vehicle signal source:

- Forward / Throttle
- Brake / Reverse
- Steer Left
- Steer Right

The actions are `IN_GAME` actions, belong to the `mts` adaptation card, and have
Main-Layer default bindings on the left stick. They replace the bridge's current
use of `move_forward` / `move_backward` / `move_left` / `move_right` as the
vehicle signal.

## Why the API must change

`DefaultBinding` currently has no layer scope. `BindingSerializer` applies a
registered action's default binding to every game layer. Registering a Main-only
default is therefore impossible without binding SHIFT1–4 as well.

The API needs an opt-in layer filter. Existing two-argument defaults must keep
their current all-layer behavior.

## 1. control-flex-api

### DefaultBinding

Add an optional immutable layer set:

```java
public static DefaultBinding of(String button, TriggerMode mode) // all layers
public DefaultBinding inLayer(String layer)                      // returns a copy
public Set<String> layers()
public boolean appliesTo(String layer)
```

- No layers means all layers.
- `inLayer` accepts `BindingLayer` constants and can be called repeatedly.
- `appliesTo` returns true when no layers are declared.
- API remains Java 8 compatible.

### Version

Bump `api_version` from the current line to `0.9.2.4`.
Publish to mavenLocal for the cross-repository build; JitPack publication follows
the normal release flow.

`DefaultBinding.of(button, mode)` must remain source- and behavior-compatible:
no layer set means all layers. `inLayer` only adds a filter for new callers.

## 2. control-flex-1.20.1

Bump `cfx_api_version` to `0.9.2.4`.

Apply `appliesTo(layer)` wherever a registered action's declaration is used as a
default:

- `BindingSerializer` game-layer load path.
- `RegisteredActionResolver` screen/overlay default path.
- `EntryConfigScreen.globalBinding` fallback used by the editor.

When the default does not apply to the queried layer, the layer remains unbound
and no stored binding is overwritten. An explicit stored value always wins over
a declaration, including an explicit empty value.

No changes to state adaptation, class targets, or the four built-in movement
actions are required.

## 3. cfx-compat-vehicles

### Action IDs

| Slot | Action ID | Default button | Mode |
|---|---|---|---|
| Forward / Throttle | `cfx_compat_vehicles:forward_throttle` | `leftStickUp` | `HOLD` |
| Brake / Reverse | `cfx_compat_vehicles:brake_reverse` | `leftStickDown` | `HOLD` |
| Steer Left | `cfx_compat_vehicles:steer_left` | `leftStickLeft` | `HOLD` |
| Steer Right | `cfx_compat_vehicles:steer_right` | `leftStickRight` | `HOLD` |

Registration:

- `ActionRegistration.builder(id)`
- `nameKey` pointing at bridge language assets
- `groupModId("mts")`
- `layer(ActionLayer.IN_GAME)`
- `defaultBinding(DefaultBinding.of(button, TriggerMode.HOLD)
  .inLayer(BindingLayer.MAIN))`

### Names

Add bridge `en_us` and `zh_cn` language files:

- Forward / Throttle / 前进 / 油门
- Brake / Reverse / 刹车 / 倒车
- Steer Left / 左转
- Steer Right / 右转

### Signal integration

- `VehicleControl` uses the four new action IDs.
- `onRegisterActions` stores each returned `IControlFlexAction` handle in the
  plugin/vehicle-action registry.
- `InterfaceInputMixin` continues to map IV key codes to vehicle slots, but
  `cfx$actionHeld` queries those registered handles' `isActive()` state rather
  than `IActionStateProvider.isGameActionActive`. Registered actions are dispatched
  through `RegisteredActionDispatcher`, not `ActionStateTracker`, so the old API
  path would always see them as inactive.
- Player impulse remains the first, analog-aware signal; the registered handle is
  the fallback when simulated movement is disabled.
- Physical keyboard input still wins because the injection never suppresses an
  already-true return value.
- Registration is skipped when `mts` is not loaded, so users without the target
  mod do not get orphaned `mts` actions.

### mts.json

Add one driving state entry:

```json
"driving": [{
  "targets": ["mts:builder_seat"],
  "overrideActions": [
    "cfx_compat_vehicles:forward_throttle",
    "cfx_compat_vehicles:brake_reverse",
    "cfx_compat_vehicles:steer_left",
    "cfx_compat_vehicles:steer_right"
  ],
  "defaults": {
    "main": {
      "cfx_compat_vehicles:forward_throttle": "leftStickUp|HOLD",
      "cfx_compat_vehicles:brake_reverse": "leftStickDown|HOLD",
      "cfx_compat_vehicles:steer_left": "leftStickLeft|HOLD",
      "cfx_compat_vehicles:steer_right": "leftStickRight|HOLD"
    }
  }
}]
```

`mts:builder_seat` is the concrete DRIVING entity id used by IV vehicles; class
targets are not used.

The registration defaults cover normal gameplay. The driving state defaults
ensure the same Main-Layer mapping while a vehicle state is active.

## Testing

- API: `DefaultBinding` keeps all-layer behavior; `inLayer` filters; `appliesTo`.
- Core: a registered Main-only default is present on MAIN and absent on SHIFT1;
  no stored layer value is overwritten.
- Bridge: VehicleControl maps to the four new IDs; registration uses Main scope.
- Bridge: returned handles report active for a held Main binding.
- Bridge: `mts.json` has the driving entry with `mts:builder_seat` and the four
  Main defaults.
- Build API mavenLocal -> core -> bridge; deploy Forge; smoke test in a vehicle.
- Verify Main has the default and SHIFT1 does not; a user-clear value is not
  overwritten by the declaration.

## Out of scope

- New actions for non-MTS vehicle mods.
- Changing ControlFlex's built-in movement actions.
- Compatibility with previously generated state names/IDs.
