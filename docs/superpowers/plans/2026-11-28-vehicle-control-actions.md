# Vehicle Control Actions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Register four Main-Layer vehicle-control actions, wire them into the vehicle bridge, and expose their driving defaults through `mts.json`.

**Architecture:** Add optional layer scoping to the public `DefaultBinding` API, apply it in ControlFlex's registered-action default paths, then register four bridge actions with Main-only left-stick defaults. The bridge's existing IV mixin switches its fallback from `move_*` to the registered action handles. The bundled MTS compat file provides driving-state defaults for `mts:builder_seat`.

**Tech Stack:** Java 8 API / Java 17 ControlFlex / Forge 1.20.1 bridge; Gradle 8.8; JUnit 5.

**Spec:** `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/docs/superpowers/specs/2026-11-28-vehicle-control-actions-design.md`

## Global Constraints

- API version: `0.9.2.4`.
- API must remain Java 8 bytecode compatible and backward compatible.
- `targets` schema stays unchanged; state class targets stay unsupported.
- Vehicle action IDs:
  - `cfx_compat_vehicles:forward_throttle`
  - `cfx_compat_vehicles:brake_reverse`
  - `cfx_compat_vehicles:steer_left`
  - `cfx_compat_vehicles:steer_right`
- All four are `ActionLayer.IN_GAME`, group `mts`, default `HOLD` on Main only.
- Driving target: `mts:builder_seat`.
- Main defaults:
  - forward: `leftStickUp|HOLD`
  - reverse: `leftStickDown|HOLD`
  - left: `leftStickLeft|HOLD`
  - right: `leftStickRight|HOLD`
- The bridge must use the registered action handles, not `IActionStateProvider.isGameActionActive`, for the new actions.
- Commit messages in English.

---

### Task 1: Add layer-scoped DefaultBinding to the API

**Files:**
- Modify: `/Users/ifels/work/mc/ControlFlexMC/control-flex-api/src/main/java/com/ifels/controlflex/api/DefaultBinding.java`
- Modify: `/Users/ifels/work/mc/ControlFlexMC/control-flex-api/gradle.properties`
- Test: `/Users/ifels/work/mc/ControlFlexMC/control-flex-api/src/test/java/com/ifels/controlflex/api/DefaultBindingLayerTest.java`

**Interfaces:**
- Produces: `DefaultBinding.inLayer(String): DefaultBinding`, `DefaultBinding.layers(): Set<String>`, `DefaultBinding.appliesTo(String): boolean`.
- Existing `DefaultBinding.of(String, TriggerMode)` keeps all-layer behavior.

- [ ] **Step 1: Write the failing test**

```java
package com.ifels.controlflex.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultBindingLayerTest {

    @Test
    void undeclaredLayersApplyEverywhere() {
        DefaultBinding binding = DefaultBinding.of(ButtonName.LEFT_STICK_UP, TriggerMode.HOLD);
        assertTrue(binding.appliesTo(BindingLayer.MAIN));
        assertTrue(binding.appliesTo(BindingLayer.SHIFT1));
    }

    @Test
    void declaredLayerAppliesOnlyThere() {
        DefaultBinding binding = DefaultBinding.of(ButtonName.LEFT_STICK_UP, TriggerMode.HOLD)
                .inLayer(BindingLayer.MAIN);
        assertTrue(binding.appliesTo(BindingLayer.MAIN));
        assertFalse(binding.appliesTo(BindingLayer.SHIFT1));
        assertFalse(binding.appliesTo(null));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd /Users/ifels/work/mc/ControlFlexMC/control-flex-api && ./gradlew test --tests '*DefaultBindingLayerTest'`
Expected: FAIL because `inLayer`, `layers`, and `appliesTo` do not exist.

- [ ] **Step 3: Implement the layer filter**

In `DefaultBinding.java`:

```java
private final Set<String> layers;

private DefaultBinding(String button, TriggerMode mode, Set<String> layers) {
    this.button = button;
    this.mode = mode == null ? TriggerMode.PRESS : mode;
    this.layers = Collections.unmodifiableSet(new LinkedHashSet<String>(layers));
}

public static DefaultBinding of(String button, TriggerMode mode) {
    return new DefaultBinding(button, mode, Collections.<String>emptySet());
}

public DefaultBinding inLayer(String layer) {
    if (layer == null || layer.isEmpty() || layers.contains(layer)) {
        return this;
    }
    Set<String> next = new LinkedHashSet<String>(layers);
    next.add(layer);
    return new DefaultBinding(button, mode, next);
}

public Set<String> layers() {
    return layers;
}

public boolean appliesTo(String layer) {
    return layers.isEmpty() || (layer != null && layers.contains(layer));
}
```

Add imports for `Collections`, `LinkedHashSet`, `Set`. Change `gradle.properties` to `api_version=0.9.2.4`.

- [ ] **Step 4: Run the test and publish locally**

Run: `cd /Users/ifels/work/mc/ControlFlexMC/control-flex-api && ./gradlew test publishToMavenLocal`
Expected: PASS; artifact `com.github.ControlFlexMC:control-flex-api:0.9.2.4` exists in mavenLocal.

- [ ] **Step 5: Commit**

```bash
cd /Users/ifels/work/mc/ControlFlexMC/control-flex-api
git add src/main/java/com/ifels/controlflex/api/DefaultBinding.java \
        src/test/java/com/ifels/controlflex/api/DefaultBindingLayerTest.java \
        gradle.properties
git commit -m "feat(api): scope default bindings by layer"
```

---

### Task 2: Apply registered default layer filters in ControlFlex

**Files:**
- Modify: `/Users/ifels/work/mc/control-flex-1.20.1/gradle.properties`
- Modify: `/Users/ifels/work/mc/control-flex-1.20.1/src/main/java/com/ifels/controlflex/binding/BindingSerializer.java`
- Modify: `/Users/ifels/work/mc/control-flex-1.20.1/src/main/java/com/ifels/controlflex/compat/RegisteredActionResolver.java`
- Modify: `/Users/ifels/work/mc/control-flex-1.20.1/src/main/java/com/ifels/controlflex/gui/screen/EntryConfigScreen.java`
- Test: `/Users/ifels/work/mc/control-flex-1.20.1/src/test/java/com/ifels/controlflex/compat/RegisteredActionDefaultLayerTest.java`

**Interfaces:**
- Consumes: `DefaultBinding.appliesTo(String)` from Task 1.
- Produces: a Main-scoped declaration is visible on `main` only; explicit stored values still win.

- [ ] **Step 1: Write the failing test**

Create a focused test using the existing registry test helpers. Register an action with `DefaultBinding.of(ButtonName.LEFT_STICK_UP, TriggerMode.HOLD).inLayer(BindingLayer.MAIN)`, open/close the registration window as the existing `RegisteredActionRegistryTest` does, then assert:

```java
assertTrue(definition.defaultBinding().isBound());
assertTrue(definition.defaultBinding().appliesTo(BindingLayer.MAIN));
assertFalse(definition.defaultBinding().appliesTo(BindingLayer.SHIFT1));
```

Add the test to a new class if the existing test fixture is private; use `RegisteredActionRegistry.getInstance().openRegistration()` / `closeRegistration()` exactly as the existing registry tests do.

- [ ] **Step 2: Run test to verify it fails**

Run: `cd /Users/ifels/work/mc/control-flex-1.20.1 && ./gradlew test --tests '*RegisteredActionDefaultLayerTest'`
Expected: FAIL until API 0.9.2.4 is used and the core dependency is bumped.

- [ ] **Step 3: Apply filters**

In `BindingSerializer.loadActionLayer`, the registered-action fallback becomes:

```java
if (definition != null
        && definition.defaultBinding().isBound()
        && definition.defaultBinding().appliesTo(layer)) {
    ActionBinding declared = definition.defaultBinding();
    storeClamped(target, new ActionBinding(declared.getActionId(),
            new java.util.ArrayList<>(declared.getControllerButtons()),
            declared.getTriggerMode()));
}
```

In `RegisteredActionResolver.resolve`, when selecting the declaration:

```java
ActionBinding declared = definition.defaultBinding();
return declared.appliesTo(bindingLayer) ? declared : unbound(actionId);
```

In `EntryConfigScreen.globalBinding`, guard the registered fallback:

```java
if (declared != null && declared.isBound() && declared.appliesTo(layerId())) {
    return declared;
}
```

Set `cfx_api_version=0.9.2.4` in `gradle.properties`.

- [ ] **Step 4: Run tests and build**

Run: `cd /Users/ifels/work/mc/control-flex-1.20.1 && ./gradlew test`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
cd /Users/ifels/work/mc/control-flex-1.20.1
git add gradle.properties \
        src/main/java/com/ifels/controlflex/binding/BindingSerializer.java \
        src/main/java/com/ifels/controlflex/compat/RegisteredActionResolver.java \
        src/main/java/com/ifels/controlflex/gui/screen/EntryConfigScreen.java \
        src/test/java/com/ifels/controlflex/compat/RegisteredActionDefaultLayerTest.java
git commit -m "feat(actions): honor layer-scoped defaults"
```

---

### Task 3: Register the four vehicle actions in the bridge

**Files:**
- Modify: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/gradle.properties`
- Modify: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/main/java/com/ifels/cfx/vehicles/CfxVehiclesPlugin.java`
- Modify: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/main/java/com/ifels/cfx/vehicles/VehicleControl.java`
- Modify: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/main/java/com/ifels/cfx/vehicles/mixin/InterfaceInputMixin.java`
- Create: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/main/resources/assets/cfx_compat_vehicles/lang/en_us.json`
- Create: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/main/resources/assets/cfx_compat_vehicles/lang/zh_cn.json`
- Test: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/test/java/com/ifels/cfx/vehicles/VehicleControlTest.java`

**Interfaces:**
- Consumes: `DefaultBinding.inLayer`, `ActionRegistration`, `IActionRegistrar`, `IControlFlexAction`.
- Produces: `VehicleControl.actionId()`, `VehicleControl.nameKey()`, `VehicleControl.defaultButton()`; `CfxVehiclesPlugin.isActionActive(String)`.

- [ ] **Step 1: Update the failing model test**

Change `VehicleControlTest.eachSlotHasItsOwnAction` to expect:

```java
assertEquals("cfx_compat_vehicles:forward_throttle", VehicleControl.FORWARD.actionId());
assertEquals("cfx_compat_vehicles:brake_reverse", VehicleControl.BACKWARD.actionId());
assertEquals("cfx_compat_vehicles:steer_left", VehicleControl.LEFT.actionId());
assertEquals("cfx_compat_vehicles:steer_right", VehicleControl.RIGHT.actionId());
```

Also assert default buttons are `leftStickUp`, `leftStickDown`, `leftStickLeft`, `leftStickRight`.

- [ ] **Step 2: Run the bridge test to verify it fails**

Run: `cd /Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles && ./gradlew test --tests '*VehicleControlTest'`
Expected: FAIL with old `move_*` ids.

- [ ] **Step 3: Implement the registry and handles**

In `VehicleControl` add fields/constructor args:

```java
FORWARD("cfx_compat_vehicles:forward_throttle",
        "cfx_compat_vehicles.action.forward_throttle", ButtonName.LEFT_STICK_UP),
BACKWARD("cfx_compat_vehicles:brake_reverse",
        "cfx_compat_vehicles.action.brake_reverse", ButtonName.LEFT_STICK_DOWN),
LEFT("cfx_compat_vehicles:steer_left",
        "cfx_compat_vehicles.action.steer_left", ButtonName.LEFT_STICK_LEFT),
RIGHT("cfx_compat_vehicles:steer_right",
        "cfx_compat_vehicles.action.steer_right", ButtonName.LEFT_STICK_RIGHT);
```

Expose `actionId()`, `nameKey()`, `defaultButton()`, and keep `isHeld`.

In `CfxVehiclesPlugin`, add:

```java
private static final java.util.Map<String, IControlFlexAction> ACTIONS =
        new java.util.LinkedHashMap<>();

@Override
public void onRegisterActions(IActionRegistrar registrar) {
    if (!net.minecraftforge.fml.ModList.get().isLoaded("mts")) {
        return;
    }
    ACTIONS.clear();
    for (VehicleControl control : VehicleControl.values()) {
        IControlFlexAction handle = registrar.register(ActionRegistration.builder(control.actionId())
                .nameKey(control.nameKey())
                .groupModId("mts")
                .layer(ActionLayer.IN_GAME)
                .defaultBinding(DefaultBinding.of(control.defaultButton(), TriggerMode.HOLD)
                        .inLayer(BindingLayer.MAIN))
                .build());
        ACTIONS.put(control.actionId(), handle);
    }
}

public static boolean isActionActive(String actionId) {
    IControlFlexAction handle = ACTIONS.get(actionId);
    return handle != null && handle.isActive();
}
```

Change `InterfaceInputMixin.cfx$actionHeld` to call `CfxVehiclesPlugin.isActionActive(actionId)`.

Set `controlflex_api_version=0.9.2.4` in the bridge `gradle.properties`.

Add lang files with the four name keys in English and Chinese.

- [ ] **Step 4: Run tests and build**

Run: `cd /Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles && ./gradlew test`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
cd /Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles
git add gradle.properties src/main/java src/main/resources/assets/cfx_compat_vehicles/lang \
        src/test/java/com/ifels/cfx/vehicles/VehicleControlTest.java
git commit -m "feat: register vehicle control actions"
```

---

### Task 4: Add the MTS driving defaults

**Files:**
- Modify: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/main/resources/assets/cfx_compat_vehicles/compat/mts.json`
- Test: `/Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles/src/test/java/com/ifels/cfx/vehicles/MtsCompatConfigTest.java`

**Interfaces:**
- Consumes: action IDs from Task 3.
- Produces: a driving state entry that ControlFlex's existing state config parser can consume.

- [ ] **Step 1: Add the config**

Add this `driving` array to the version entry (next to `inGameKeys`):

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

- [ ] **Step 2: Write the config test**

Load `/assets/cfx_compat_vehicles/compat/mts.json` from the test classpath as a string and assert it contains `mts:builder_seat`, all four action IDs, and all four default values.

- [ ] **Step 3: Run tests**

Run: `cd /Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles && ./gradlew test`
Expected: PASS.

- [ ] **Step 4: Commit**

```bash
cd /Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles
git add src/main/resources/assets/cfx_compat_vehicles/compat/mts.json \
        src/test/java/com/ifels/cfx/vehicles/MtsCompatConfigTest.java
git commit -m "feat: add MTS driving defaults"
```

---

### Task 5: Cross-repository verification and deploy

**Files:** none created.

- [ ] **Step 1: Verify API and core**

Run:
```bash
cd /Users/ifels/work/mc/ControlFlexMC/control-flex-api && ./gradlew test publishToMavenLocal
cd /Users/ifels/work/mc/control-flex-1.20.1 && ./gradlew test
```
Expected: both PASS.

- [ ] **Step 2: Build/deploy ControlFlex Forge**

Run:
```bash
cd /Users/ifels/work/mc/control-flex-1.20.1 && ./tools/build-and-deploy-forge.sh
```
Expected: deploy succeeds; version printed.

- [ ] **Step 3: Build/deploy bridge**

Run:
```bash
cd /Users/ifels/work/mc/ControlFlexMC/cfx-compat-vehicles && MC_1_20_1_FORGE_PATH=/Users/ifels/.prism/instances/1.20.1-forge ./tools/build-forge.sh
```
Expected: bridge jar deployed to the Prism instance.

- [ ] **Step 4: Smoke checks**

In game:
- MTS card shows the four vehicle actions.
- Main layer shows left-stick defaults; shift layers do not.
- Driving a vehicle with left stick works.
- Rebind one vehicle action and verify it drives the corresponding direction.

