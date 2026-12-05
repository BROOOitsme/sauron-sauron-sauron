# Sauron Sauron Sauron

A NeoForge 1.21.1 mod that adds a giant flaming eye block in all 16 dye colours.

- **The eye** - a ~3.75-block fireball with a black slit pupil, outward-flowing flames, embers and heat haze. It always faces the viewer.
- **It sees you** - look at it from any distance and the screen closes in: burning vignette, colour wash, heartbeat, tunnel vision and a faint tremble. Purely visual; no damage or physics.
- **Real light** - rendered in HDR with physically based bloom (13-tap downsample / tent upsample chain) and ACES filmic tone mapping, plus screen-space light rays and coloured light on nearby blocks.

Everything is configurable from the in-game config screen.

## Building

```bash
./gradlew build
```

The jar is written to `build/libs/`. Run a dev client with `./gradlew runClient`.

`tools/` holds Python scripts used during development: asset generation and offline NumPy previews of the shaders.

## License

GPL-3.0-only. See [LICENSE](LICENSE).
