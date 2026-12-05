# Hybrid server-side eye: design

## Intent
Let players who don't have the mod join a server that has it, and still see and feel the eye.
Players who do have it keep the full HDR version. Nobody is refused, nothing must be installed.

## Goals
- Server-only operation: no registry entries (blocks, items, block entities, creative tabs),
  every network payload optional, so clients without the mod pass NeoForge negotiation.
- Block-like use: get an eye item, right-click to place, punch to break and get it back.
- Players without the mod: animated fire-eye via a server-sent resource pack; gaze effect from
  vanilla parts (Darkness effect + heartbeat sound), no physical effect.
- Players with the mod: same eyes rendered with the existing HDR pipeline, custom gaze overlay;
  the vanilla fallback (resource pack, Darkness) is skipped for them.

## Non-goals
- Converting eye blocks placed with the old block-based version (user didn't ask).
- Fully vanilla (non-NeoForge) clients on the user's modpack server: the rest of the pack already
  requires the modpack.

## Approaches considered
1. Server-only, vanilla visuals for all: loses HDR/bloom/rays/overlay for everyone.
2. Client-required (today): players without the mod are refused.
3. **Hybrid (chosen):** server-side entities + resource pack as the fallback, optional client mod
   upgrades the same entities to the full renderer.

## How it works
- **Item:** `minecraft:ender_eye` with `custom_data {eyeofsauron:{color:"red"}}`,
  `custom_model_data` 1-16 (resource-pack model) and an item name. `/eye give <targets> <color> [count]`
  (permission 2). Clients with the mod also get the 16 items in a vanilla creative tab.
- **Place:** right-clicking a block with the item (server event, cancels the ender-eye throw / portal
  frame use) puts an eye centred 1 block from the clicked face:
  - `minecraft:light[level=15]` at the eye position (invisible, no collision, white light);
  - `item_display` (billboard center, brightness 15/15, scale ~3.75, view_range 4) carrying the item;
  - `interaction` entity (1x1) for hit detection.
  Entities are tagged `eyeofsauron.eye` and linked by the eye's block position.
- **Break:** attacking the interaction entity (or the display) removes display, interaction and the
  light block and drops the item (not in creative).
- **Gaze (server):** each player tick, angle + line-of-sight test from the player's eyes to every eye
  in the player's level (same maths as the client GazeTracker). Players without the mod who are
  gazing get Darkness (short, refreshed, no particles) and a heartbeat sound sent only to them.
- **Has-the-mod detection:** an optional payload channel `eyeofsauron:hello` registered by the mod;
  the server checks `NetworkRegistry.hasChannel` for each player. Present => skip resource pack and
  Darkness.
- **Resource pack:** built by Gradle from `src/resourcepack/`, attached to a GitHub release; URL and
  SHA-1 in the server config (defaults point at the release). Pushed with
  `ClientboundResourcePackPushPacket` on login to players without the mod (not required, with prompt).
  The same item models ship in the mod's own assets so modded clients show the icons.
- **Client (optional):** on an `item_display` joining the client level whose item carries the eye
  custom data, register it as an eye (position, colour, seed) and clear its item locally so the
  vanilla sprite is hidden; remove on leave. The existing HDR renderer, light pass and gaze overlay
  read from this registry instead of block entities.

## Constraints
- Display entities are tracked within 10 chunks (160 blocks), so modded clients draw eyes up to that
  range (was: render distance). Server-side gaze works at any distance within loaded chunks.
- Must keep full compatibility with the modpack in CLAUDE.md.

## Left to the builder
Texture animation frames/size, exact display scale, Darkness timing, command syntax details.
