# Anchor (Fabric mod for Minecraft 26.4.1)

Place an **Anchor Block**, link a **Teleport Rod** to it, then right-click in the air to teleport to it from anywhere, including from another dimension.

## Features
- **Anchor Block** (`anchor:anchor_block`): a plain block with no block entity. Mine it with an iron pickaxe or better and it drops itself.
- **Teleport Rod** (`anchor:teleport_rod`): looks like a fishing rod but never casts a bobber.
  - **Right-click an Anchor Block** to link the rod to it. The link is stored in the `anchor:linked_anchor` data component (a `GlobalPos`). The component is persistent and network-synced. Linking to another anchor replaces the old link.
  - **Right-click in the air** to teleport to the top-center of the linked anchor. This works across dimensions and keeps your facing. The rod is not used up and has a 2 s cooldown. Sound and portal particles play at both ends.
  - Failure messages: "Not linked", "Anchor missing" (this also clears the link), "Anchor is obstructed" (the anchor needs 2 air blocks above it), and an unknown-dimension message.
  - The tooltip shows the linked dimension and coordinates. A linked rod has the enchantment glint.
- Both items are in the **Anchor** creative tab.

## Recipes
| Anchor Block (shaped) | Teleport Rod (shapeless) |
|---|---|
| `O E O` / `E I E` / `O E O`<br>O = obsidian, E = ender pearl, I = iron block | fishing rod + ender pearl |

## Build
Requires **JDK 25**. Gradle 9.8.0 comes with the wrapper.
```bash
./gradlew build
```
The mod jar is written to `build/libs/anchor-1.0.0.jar`. A prebuilt copy is in `release/`.

## Install
1. Install **Fabric Loader 0.20.1+** for Minecraft **26.4.1** (https://fabricmc.net/use/).
2. Put **Fabric API** (0.170.0+26.4.1 or newer) and `anchor-1.0.0.jar` in `.minecraft/mods/`, or in the server's `mods/` folder. The mod is needed on both client and server.
3. Launch with Java 25.

## Tests
`src/gametest` holds automated GameTests that run on a headless dedicated server:
```bash
./gradlew runGametest
```
The tests cover linking, re-linking (overwrite), teleporting within a dimension (position, facing kept, cooldown, rod not consumed), Overworld to Nether and back, a broken anchor (drops itself, then "Anchor missing" and the link is cleared), an obstructed anchor, an unlinked rod, persistence of the component (NBT codec round-trip as used for player saves and relogs, network stream codec, dropped `ItemEntity`), and recipe loading.

To regenerate the placeholder textures: `python3 tools/gen_textures.py`.

## Toolchain
Minecraft 26.4.1 · Fabric Loader 0.20.1 · Fabric API 0.170.0+26.4.1 · Fabric Loom 1.19.7 (`net.fabricmc.fabric-loom`) · Gradle 9.8.0 · JDK 25 · Mojang official names (the game is unobfuscated, so there is no Yarn and no remapping).

## API notes and assumptions
I checked every signature with `javap` against the real 26.4.1 merged jar. Changes from 1.21.x I found:
- `ResourceLocation` is now `net.minecraft.resources.Identifier`, and `ResourceKey#location()` is now `identifier()`.
- `Block#codec()` and `simpleCodec` are gone, so a plain `Block` subclass needs no codec.
- `BlockBehaviour.Properties#sound` takes a `ResourceKey<BlockSoundSet>` (`BlockSoundSets.LODESTONE`).
- Loot tables use a single `"condition": {"type": ...}` object, as vanilla does.
- The creative tab uses Fabric's `net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab` (this replaces `FabricItemGroup`).
- `Item#appendHoverText(ItemStack, TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)` is `@Deprecated` in 26.4.1. Vanilla `ItemStack#addDetailsToTooltip` still calls it, so the mod uses it.
- Teleporting uses `ServerPlayer#teleport(TeleportTransition)` with `TeleportTransition.DO_NOTHING` and the player's current yaw and pitch.

Things I could not check:
- **The client was not run.** The build container has no GPU. The 26.4.1 renderer could not create a Vulkan surface or a GLX visual under Xvfb, so I have not seen the item and block models, textures, tooltip, particles or sounds in game. The asset JSON follows the vanilla 26.4.1 files (`items/fishing_rod.json`, `models/item/fishing_rod.json` with parent `minecraft:item/handheld_rod`, `cube_all`).
- A real relog with a client was not done. Persistence was tested through the same `ItemStack.CODEC` path the server uses to save player data.
- The toolchain asked for Loom "1.19". I used the latest 1.19.x (1.19.7), which works with 26.4.1. The current official example mod uses Loom 1.20-SNAPSHOT and Gradle 9.9.4.
