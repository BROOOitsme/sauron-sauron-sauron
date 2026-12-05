# Hybrid Server-Side Eye Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the eye from a registered block into server-side entities + a vanilla item so players without the mod can join, while players with the mod keep the full HDR rendering.

**Architecture:** The server places an invisible light block, an `item_display` and an `interaction` entity per eye, and drives a vanilla gaze effect for players without the mod. A server-pushed resource pack gives those players the eye texture. The optional client side recognises the display entities, hides their vanilla sprite and feeds the existing HDR renderer.

**Tech Stack:** Java 21, NeoForge 21.1.x (ModDevGradle), Minecraft 1.21.1, JUnit 5 for pure logic, NeoForge GameTests for world behaviour, Python 3 (tools/) for textures, `gh` for the release.

**Spec:** `docs/superpowers/specs/2026-12-05-hybrid-server-side-design.md`

## Global Constraints

- Minecraft 1.21.1, NeoForge `[21.1.0,)`; must stay compatible with every mod in `CLAUDE.md`.
- Zero registry entries from this mod (no blocks, items, block entities, creative tabs, sounds, effects).
- Every network payload registered `.optional()`.
- Eye item = `minecraft:ender_eye` + `custom_data {eyeofsauron:{color:"<name>"}}` + `custom_model_data` = `EyeColor.ordinal() + 1` (1..16) + `item_name` "<Pretty> Eye of Sauron".
- Entity tag on both eye entities: `eyeofsauron.eye`.
- Light block: `minecraft:light[level=15]`.
- Display: billboard `center`, brightness `{sky:15,block:15}`, uniform scale `3.75`, `view_range` `4.0`.
- Resource pack: `pack_format` 34; asset `sauron-resourcepack.zip` on GitHub release `v2.0.0` of `BROOOitsme/sauron-sauron-sauron`.
- License GPL-3.0-only.

## Review Focus

1. Placing where the target spot isn't air/replaceable → nothing placed, item not consumed (Task 3 test `placeRejectsOccupiedSpot`).
2. Eye whose light block was removed by other means (`/fill`, `/setblock`) → its entities are cleaned up within 1 s, no orphan sprite (Task 3 test `orphanEntitiesRemovedWhenLightGone`).
3. Breaking in creative → eye removed, no item dropped (Task 3 test `creativeBreakDropsNothing`).
4. Chunk unload/reload → eye registry holds no stale entities and the eye still works after reload (Task 3 test `registryDropsUnloadedEyes`).
5. Player who has the mod → no resource-pack push and no Darkness (Task 5 test `moddedPlayerGetsNoVanillaFallback`).

---

### Task 1: Remove registries; eye item helpers; test harness

**Files:**
- Delete: `src/main/java/dev/eyeofsauron/EyeBlock.java`, `EyeBlockEntity.java`; blockstates/, models/block/, loot_table/, `data/minecraft/tags/block/mineable/pickaxe.json`
- Modify: `src/main/java/dev/eyeofsauron/EyeOfSauron.java` (drop all DeferredRegisters), `build.gradle` (JUnit 5 `testImplementation`, `test { useJUnitPlatform() }`)
- Create: `src/main/java/dev/eyeofsauron/EyeItems.java`, `src/main/java/dev/eyeofsauron/test/EyeGameTests.java`

**Interfaces:**
- Produces: `EyeItems.create(EyeColor color, int count) -> ItemStack`; `EyeItems.colorOf(ItemStack) -> Optional<EyeColor>`; `EyeColor.byName(String) -> Optional<EyeColor>`; `EyeColor.customModelData() -> int`.

- [ ] **Step 1: GameTests** `itemRoundTrips` (every colour: `colorOf(create(c,1)) == Optional.of(c)`, item is ender_eye, `custom_model_data == c.ordinal()+1`) and `plainEnderEyeIsNotAnEye` (`colorOf(new ItemStack(Items.ENDER_EYE)).isEmpty()`), registered via `@GameTestHolder(MODID)` + `@PrefixGameTestTemplate(false)` with an empty 1x1x1 template.
- [ ] **Step 2: Run** `./gradlew runGameTestServer` → fails to compile (EyeItems missing).
- [ ] **Step 3: Implement** `EyeItems` and the two `EyeColor` methods; remove block/BE/creative-tab registration.
- [ ] **Step 4: Run** `./gradlew runGameTestServer` → "All 2 required tests passed".
- [ ] **Step 5: Commit** `feat: replace eye block registry with tagged ender-eye item`

### Task 2: Pure gaze maths

**Files:**
- Create: `src/main/java/dev/eyeofsauron/GazeMath.java`, `src/test/java/dev/eyeofsauron/GazeMathTest.java`
- Modify: `client/GazeTracker.java` to call it

**Interfaces:**
- Produces: `GazeMath.score(double fx,fy,fz, double lx,ly,lz, double ex,ey,ez) -> double` (angle / cone; `<= 1` means gazing, `Double.POSITIVE_INFINITY` if closer than 0.75); constants `EYE_RADIUS = 1.7`, `MIN_ANGLE_RAD = Math.toRadians(1.2)`.

- [ ] **Step 1: JUnit tests** `lookingStraightAtEyeIsGazing` (score 0 at 10 blocks), `lookingAwayIsNot` (90° off → > 1), `farEyeUsesMinimumCone` (1000 blocks, 1.0° off → ≤ 1; 1.5° off → > 1), `tooCloseIsIgnored` (0.5 blocks → +∞).
- [ ] **Step 2: Run** `./gradlew test` → FAIL (class missing).
- [ ] **Step 3: Implement** `GazeMath.score` (same maths as current `GazeTracker.findGazedEye`); make `GazeTracker` use it.
- [ ] **Step 4: Run** `./gradlew test` → PASS.
- [ ] **Step 5: Commit** `refactor: extract gaze maths with unit tests`

### Task 3: Placing, breaking and the server eye registry

**Files:**
- Create: `src/main/java/dev/eyeofsauron/EyePlacement.java`, `src/main/java/dev/eyeofsauron/EyeRegistry.java`, `src/main/java/dev/eyeofsauron/EyeEvents.java`
- Modify: `EyeGameTests.java`

**Interfaces:**
- Produces: `EyePlacement.place(ServerLevel, BlockPos, EyeColor) -> boolean`; `EyePlacement.remove(ServerLevel, BlockPos, boolean dropItem) -> boolean`; `EyeRegistry.eyes(Level) -> Collection<EyeRegistry.Eye>` with `record Eye(BlockPos pos, EyeColor color, Display.ItemDisplay display)`; `EyeRegistry.isEyeEntity(Entity) -> boolean`. Registry is fed by `EntityJoinLevelEvent` / `EntityLeaveLevelEvent` on both logical sides (Task 6 reuses it on the client).

- [ ] **Step 1: GameTests** `placeSpawnsLightDisplayAndInteraction`, `placeRejectsOccupiedSpot`, `removeClearsEverythingAndDrops` (drops one eye item of that colour), `creativeBreakDropsNothing` (mock creative player attacks the interaction entity), `orphanEntitiesRemovedWhenLightGone` (setblock air, wait 25 ticks, no tagged entities), `registryDropsUnloadedEyes` (discard entity → `eyes(level)` empty).
- [ ] **Step 2: Run** `./gradlew runGameTestServer` → those 6 fail.
- [ ] **Step 3: Implement.** Placement target = clicked pos offset by clicked face; build entities from SNBT via `EntityType.loadEntityRecursive` using the Global Constraints values; interaction 1×1 centred on the light block. `EyeEvents`: `RightClickBlock` with an eye item → place, shrink stack unless creative, cancel; `RightClickItem` with an eye item → cancel (no throw); `AttackEntityEvent` on a tagged entity → `remove(..., !creative)`; `LevelTickEvent.Post` every 20 ticks → remove eyes whose light block is gone.
- [ ] **Step 4: Run** `./gradlew runGameTestServer` → all 8 pass.
- [ ] **Step 5: Commit** `feat: place and break eyes as server-side entities`

### Task 4: `/eye give` command

**Files:**
- Create: `src/main/java/dev/eyeofsauron/EyeCommand.java`
- Modify: `EyeEvents.java` (register on `RegisterCommandsEvent`), `EyeGameTests.java`

**Interfaces:**
- Produces: command `eye give <targets:players> <color:word with suggestions> [count:int 1..64]`, permission level 2.

- [ ] **Step 1: GameTest** `giveCommandGivesTaggedEyes`: run `eye give <mock player> blue 3` as the server; player inventory holds 3 items whose `colorOf` is BLUE. Unknown colour returns failure.
- [ ] **Step 2: Run** → fails.
- [ ] **Step 3: Implement** with Brigadier; colour suggestions from `EyeColor` names.
- [ ] **Step 4: Run** → passes.
- [ ] **Step 5: Commit** `feat: add /eye give command`

### Task 5: Mod detection, vanilla gaze fallback, resource-pack push

**Files:**
- Create: `src/main/java/dev/eyeofsauron/net/HelloPayload.java`, `src/main/java/dev/eyeofsauron/ServerGaze.java`, `src/main/java/dev/eyeofsauron/EyeServerConfig.java`
- Modify: `EyeOfSauron.java` (register payload `.optional()` on `RegisterPayloadHandlersEvent`, server config), `EyeEvents.java`, `src/main/templates/META-INF/neoforge.mods.toml` (`displayTest = "IGNORE_ALL_VERSION"`)

**Interfaces:**
- Produces: `ModPresence.has(ServerPlayer) -> boolean` = `NetworkRegistry.hasChannel(player.connection, HelloPayload.TYPE.id())`; server config `resourcePackUrl`, `resourcePackSha1`, `vanillaGazeDarkness` (default true), `vanillaGazeHeartbeat` (default true).

- [ ] **Step 1: GameTests** `vanillaPlayerGazingGetsDarkness` (mock player 8 blocks from an eye, rotated to face it, 5 ticks → has `MobEffects.DARKNESS`), `vanillaPlayerLookingAwayGetsNothing`, `moddedPlayerGetsNoVanillaFallback` (presence overridden true via package-private test hook → no Darkness).
- [ ] **Step 2: Run** → fail.
- [ ] **Step 3: Implement.** `ServerGaze` on `PlayerTickEvent.Post` (server, every 2 ticks): best `GazeMath.score` over `EyeRegistry.eyes(level)` with `ClipContext.Block.VISUAL` line of sight; gazing → Darkness 60 ticks, ambient, no particles, no icon, refreshed when < 20 left; heartbeat via `player.connection.send(ClientboundSoundPacket)` of `WARDEN_HEARTBEAT` every 16 ticks while gazing. `PlayerLoggedInEvent` → if `!ModPresence.has(p)` and URL set, send `ClientboundResourcePackPushPacket(UUID.nameUUIDFromBytes("eyeofsauron-pack"), url, sha1, false, Optional.of(prompt))`.
- [ ] **Step 4: Run** → pass.
- [ ] **Step 5: Commit** `feat: vanilla gaze fallback and resource-pack push for players without the mod`

### Task 6: Resource pack build and release asset

**Files:**
- Create: `src/resourcepack/pack.mcmeta`, `tools/gen_pack_textures.py` (writes `src/resourcepack/assets/eyeofsauron/textures/item/eye_<color>.png` + `.mcmeta`, 24 frames of 128×128, frametime 2, from `tools/preview_hdr.py` tone-mapped with alpha), `src/resourcepack/assets/minecraft/models/item/ender_eye.json` (16 `custom_model_data` overrides → `eyeofsauron:item/eye_<color>`), `src/resourcepack/assets/eyeofsauron/models/item/eye_<color>.json`
- Modify: `build.gradle` (task `resourcePackZip` → `build/resourcepack/sauron-resourcepack.zip`; copy `src/resourcepack/assets` into the mod jar too), `EyeServerConfig.java` defaults

**Interfaces:**
- Produces: release asset URL `https://github.com/BROOOitsme/sauron-sauron-sauron/releases/download/v2.0.0/sauron-resourcepack.zip`; its SHA-1 is the `resourcePackSha1` default.

- [ ] **Step 1: Generate** textures: `python3 -I tools/gen_pack_textures.py` → 16 PNG + 16 mcmeta.
- [ ] **Step 2: Build** `./gradlew resourcePackZip` → zip contains `pack.mcmeta`, `assets/minecraft/models/item/ender_eye.json`, 16 models, 16 textures.
- [ ] **Step 3: Validate** every JSON parses; `sha1sum` of the zip copied into the config default; rebuild jar contains the same assets.
- [ ] **Step 4: Commit** `feat: server resource pack with animated eye textures`

### Task 7: Client reads entity eyes

**Files:**
- Modify: `client/EyeWorldRenderer.java`, `client/GazeTracker.java`, `client/EyeOfSauronClient.java` (register `HelloPayload` client side; `BuildCreativeModeTabContentsEvent` adds the 16 items to `FUNCTIONAL_BLOCKS`), `EyeConfig.java` comments
- Create: `client/ClientEyeHider.java`

**Interfaces:**
- Consumes: `EyeRegistry.eyes(Level)`, `EyeRegistry.Eye`, `EyeItems.colorOf`.
- Produces: on client join of a tagged `item_display`, its `getSlot(0)` is set to `ItemStack.EMPTY` after the registry has read the colour.

- [ ] **Step 1: Implement** renderer and gaze tracker iterate `EyeRegistry.eyes(mc.level)` (centre = `Vec3.atCenterOf(eye.pos())`, seed from pos as before); `ClientEyeHider` on `EntityJoinLevelEvent` (client, LOW priority, after registry).
- [ ] **Step 2: Run** `./gradlew build` → BUILD SUCCESSFUL; all shaders still pass `glslangValidator`.
- [ ] **Step 3: Manual check (user):** dev client — `/eye give @s red`, place, see HDR eye, punch it, item drops.
- [ ] **Step 4: Commit** `feat: client renders server-side eye entities with the HDR pipeline`

### Task 8: Release and docs

**Files:**
- Modify: `gradle.properties` (`mod_version=2.0.0`), `README.md` (server-only/hybrid section, `/eye give`), Modrinth description text (user pastes)

- [ ] **Step 1: Build** `./gradlew build resourcePackZip` → jar + zip.
- [ ] **Step 2: Release** `gh release create v2.0.0 build/libs/eyeofsauron-2.0.0.jar build/resourcepack/sauron-resourcepack.zip --title "2.0.0 - works server-side" --notes-file <notes>`; then `curl -sL <asset url> | sha1sum` equals the config default.
- [ ] **Step 3: Push** `git push`.
