# Analog Trigger Bypass Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make throttle/brake bound to LT/RT always use continuous analog values, while stick-bound actions remain gated by the driving Move Mode and the global analog-movement setting.

**Architecture:** Add one pure gate predicate to `VehicleAnalogInput` that classifies the action's active button as trigger or stick. In `axisValue`, resolve the binding and controller state first, then pass the button plus both gate inputs to the predicate. Triggers bypass both gates; stick directions keep requiring `StateMoveMode.ANALOG` and `IInputProvider.isAnalogMovementEnabled()`. Digital buttons still return `null` and fall through to the keyboard bridge.

**Tech Stack:** Java 8/17/21/25 per branch, JUnit 5, ControlFlex API 0.9.2.5, NeoForge/Forge.

**Spec:** `docs/superpowers/specs/` (no separate spec; the approved chat description is authoritative):
- Trigger rule: throttle/brake bound to `ButtonName.LEFT_TRIGGER` or `ButtonName.RIGHT_TRIGGER` must be analog regardless of Move Mode and the global analog-movement toggle.
- Stick rule: stick-bound actions remain analog only when Move Mode is `ANALOG` and global analog movement is enabled; other modes use the discrete key path.
- Keep requiring a connected controller, an active binding, a non-null controller state, and a riding vehicle.

## Global Constraints

- ControlFlex API version floor is `0.9.2.5` on every branch.
- `ButtonName.LEFT_TRIGGER` / `RIGHT_TRIGGER` are the only trigger inputs; stick directions are the eight `*_STICK_*` direction constants.
- No change to action IDs, compat JSON, names, or default bindings.
- Java 8 branches (1.16.5, 1.12.2) must not use `Set.of`, switch expressions, or `InputStream.readAllBytes()`.
- Branch-specific entity-id lookup must stay unchanged: `BuiltInRegistries` (1.20.1/26.1.2), `Registry` (1.19.2/1.18.2/1.16.5), `EntityList` (1.12.2), `Identifier` on 26.1.2.
- Every branch must finish with `./gradlew build --no-daemon -q` returning 0.

## Review Focus

- Throttle bound to LT with Move Mode `EIGHT_WAY` and global analog movement off → still analog (test in Task 1).
- Brake bound to RT with Move Mode `WASD` and global analog movement off → still analog (test in Task 1).
- Throttle bound to left stick up with either gate off → `null`, discrete path (test in Task 1).
- Action bound to a plain button such as `A` → `null` on all branches (test in Task 1).
- Steering bound to left/right triggers → allowed by the same trigger rule; no special-casing throttle/brake (documented call, covered by helper's generic trigger cases).

---

### Task 1: Implement and test the gate on 1.20.1

**Files:**
- Modify: `src/main/java/com/ifels/cfx/vehicles/VehicleAnalogInput.java`
- Test: `src/test/java/com/ifels/cfx/vehicles/VehicleAnalogInputTest.java`

**Interfaces:**
- Produces: `static boolean analogAllowed(String button, boolean analogMovementEnabled, StateMoveMode moveMode)` — package-private for tests; returns whether a bound analog input may feed the joystick path.

- [ ] **Step 1: Write the failing test**

Create `VehicleAnalogInputTest.java` with assertions:
- `analogAllowed(ButtonName.LEFT_TRIGGER, false, StateMoveMode.EIGHT_WAY)` is true
- `analogAllowed(ButtonName.RIGHT_TRIGGER, false, StateMoveMode.WASD)` is true
- `analogAllowed(ButtonName.LEFT_STICK_UP, true, StateMoveMode.ANALOG)` is true
- `analogAllowed(ButtonName.LEFT_STICK_UP, false, StateMoveMode.ANALOG)` is false
- `analogAllowed(ButtonName.LEFT_STICK_UP, true, StateMoveMode.EIGHT_WAY)` is false
- `analogAllowed(ButtonName.A, true, StateMoveMode.ANALOG)` is false

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew test --tests com.ifels.cfx.vehicles.VehicleAnalogInputTest --no-daemon -q`
Expected: FAIL because `analogAllowed` is not defined.

- [ ] **Step 3: Implement the gate**

In `VehicleAnalogInput.java`:
- Keep `ANALOG_BUTTONS`; add `TRIGGER_BUTTONS` containing only `ButtonName.LEFT_TRIGGER` and `ButtonName.RIGHT_TRIGGER`.
- Add `analogAllowed` returning `false` for buttons outside `ANALOG_BUTTONS`, `true` for trigger buttons regardless of both gate inputs, and `analogMovementEnabled && moveMode == StateMoveMode.ANALOG` otherwise.
- Replace the early `!input.isAnalogMovementEnabled()` / `isAnalogDriving(player)` return with: require player/vehicle/connection/state, resolve `StateMoveMode` from the driving adaptation (null when unavailable), resolve the active binding's last button, and pass it with both gates to `analogAllowed` inside `magnitude` / `turnAxis`.
- Keep `isAnalogControl` delegating to `axisValue`.

- [ ] **Step 4: Run the test and full build**

Run: `./gradlew test --tests com.ifels.cfx.vehicles.VehicleAnalogInputTest --no-daemon -q && ./gradlew build --no-daemon -q`
Expected: both exit 0.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/ifels/cfx/vehicles/VehicleAnalogInput.java src/test/java/com/ifels/cfx/vehicles/VehicleAnalogInputTest.java
git commit -m "fix: let trigger-bound vehicle actions bypass analog gates"
```

### Task 2: Propagate to 1.21.1, 26.1.2, 1.19.2, 1.18.2, 1.16.5, 1.12.2

**Files:**
- Modify: `src/main/java/com/ifels/cfx/vehicles/VehicleAnalogInput.java` on each branch
- Test: `src/test/java/com/ifels/cfx/vehicles/VehicleAnalogInputTest.java` on each branch

**Interfaces:**
- Consumes: the same `analogAllowed` signature and test assertions from Task 1.
- Produces: identical behavior on every branch.

- [ ] **Step 1: Copy the gate helper and tests to 1.21.1**

That branch already has `testImplementation` for the ControlFlex API; keep its `BuiltInRegistries` lookup unchanged.

- [ ] **Step 2: Copy to 26.1.2**

Keep that branch's `Identifier` entity-id lookup unchanged.

- [ ] **Step 3: Copy to 1.19.2 and 1.18.2**

Keep each branch's `net.minecraft.core.Registry.ENTITY_TYPE` lookup unchanged.

- [ ] **Step 4: Copy to 1.16.5 with Java 8 syntax**

Use `Collections.unmodifiableSet(new HashSet<>(Arrays.asList(...)))` for `TRIGGER_BUTTONS`; keep the branch's `net.minecraft.core.Registry` and `net.minecraft.resources.ResourceLocation` imports.

- [ ] **Step 5: Copy to 1.12.2 with Java 8 syntax**

Keep `EntityPlayerSP`, `EntityList.getKey(vehicle)`, and `getRidingEntity()`.

- [ ] **Step 6: Verify every branch**

For each of the seven branches (1.20.1, 1.21.1, 26.1.2, 1.19.2, 1.18.2, 1.16.5, 1.12.2): `git checkout <branch> && ./gradlew build --no-daemon -q`
Expected: exit 0.

- [ ] **Step 7: Commit on each branch**

Use the same commit message as Task 1, one commit per branch.
