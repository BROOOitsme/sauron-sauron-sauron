# Sauron Sauron Sauron

A NeoForge 1.21.1 mod that adds a giant flaming eye in all 16 dye colours.

**Works server-side.** Put it on the server and everyone can join, mod or not:

- **Players with the mod** see the full eye: HDR glow, bloom, light rays, coloured light, heat haze and the custom screen effect.
- **Players without the mod** are offered a small resource pack on join and see an animated fire-eye sprite. Staring at it gives them the vanilla Darkness effect and a heartbeat.

- **The eye** - a ~3.75-block fireball with a black slit pupil, outward-flowing flames, embers and heat haze. It always faces the viewer.
- **It sees you** - look at it from any distance and the screen closes in: burning vignette, colour wash, heartbeat, tunnel vision and a faint tremble. Purely visual; no damage or physics.
- **Real light** - rendered in HDR with physically based bloom (13-tap downsample / tent upsample chain) and ACES filmic tone mapping, plus screen-space light rays and coloured light on nearby blocks.

## Getting and placing eyes

- `/eye give <players> <color> [count]` (operators). Players with the mod also find the eyes in the Functional Blocks creative tab.
- Right-click a block with an eye to place it. Punch it to break it and get it back.

Under the hood an eye is three vanilla things: an invisible level-15 light block, a camera-facing `item_display` and an `interaction` entity. The mod registers no blocks or items of its own.

## Configuration

- Client (`eyeofsauron-client.toml`, also in the in-game config screen): brightness, bloom, light rays, coloured light, heat haze, and each part of the screen effect.
- Server (`eyeofsauron-common.toml`): the resource pack URL and SHA-1 offered to players without the mod, and whether they get Darkness and the heartbeat.

## Building

```bash
./gradlew build
```

The jar is written to `build/libs/`. The resource pack for players without the mod is built with `./gradlew resourcePackZip` into `build/resourcepack/`. If you change its textures (`python3 -I tools/gen_pack_textures.py`), update the SHA-1 default in `EyeServerConfig`.

Tests: `./gradlew test` (unit) and `./gradlew runGameTestServer` (in-world GameTests). Dev client: `./gradlew runClient`.

`tools/` holds Python scripts used during development: the resource-pack texture generator and offline NumPy previews of the shaders.

## License

GPL-3.0-only. See [LICENSE](LICENSE).
