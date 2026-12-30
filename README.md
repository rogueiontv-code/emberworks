# Emberworks

A tech mod that runs on heat, for Fabric and NeoForge, by RogueIon. Get it burning, and let your factory do the rest.

In development for Minecraft 26.4.1 and Java 25.

## Building

```powershell
.\gradlew build
```

The jars are written to `fabric/build/libs` and `neoforge/build/libs`.

Most of the code is in `common`. `fabric` and `neoforge` only connect it to each loader.
The heat math in `common/.../heat` is plain Java with no Minecraft in it, so its tests run in seconds: `.\gradlew :common:test`

Project setup based on [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template).
