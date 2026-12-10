# Changelog

## Unreleased (community port)

- New: **Advent Calendar** tracker (General). Reads today's quests from `/advent` and shows them on a HUD
  with progress and the deadline; kill quests keep counting between visits, marked `~` until the calendar
  is opened again.
- Zealot Tracker: bow kills now count, including explosive-arrow AoE kills around where the arrow lands,
  and long-range kills the server removes without a death animation.
- Zealot Tracker: bow sessions now stay on the farming clock (breaks under 90s, and every arrow fired
  in the End, count as farming), so Kills/h and Profit/h show up.

## 1.12.2+26.2 (community port)

Port of Dragsim Utils 1.12.2 to Minecraft 26.2. No features were added or removed.

- Build: Minecraft 26.2, Fabric Loader 0.20.1, Fabric API 0.161.1+26.2, Loom 1.19, Gradle 9.8.2.
- Screens: `Minecraft.screen` / `setScreen` moved to `Gui#screen()` / `Gui#setScreen`.
- HUD: chat, action bar, titles and the hide-HUD toggle moved from `Gui` to the new `Hud` class;
  the action-bar, title and hotbar mixins now target `Hud`, and the access widener follows.
- Text colours: `ChatFormatting#isColor/getColor/getChar` were removed; replaced by a small `Fmt` helper.
- Renames: `GameRenderer#getMainCamera` -> `mainCamera`, `EntityType.*` -> `EntityTypes.*`,
  `Blocks.BLACK_CONCRETE` -> `Blocks.CONCRETE.pick(DyeColor.BLACK)`, team sidebar slot via `TeamColor#displaySlot`,
  `BlockPos#getCenter` -> `Vec3.atCenterOf`, `ItemInHandRenderer#renderArmWithItem` -> `submitArmWithItem`.
- `AbstractContainerScreen#extractSnapbackItem` no longer exists; the carried-item pass covers it.
- Every mixin target and injection point was checked against the 26.2 game jar.

## 1.12.2

Removed questionable features.

## 1.12.1

Removed a questionable feature.

## 1.0.0

Initial Dragsim Utils release for Minecraft 26.1.2 on Fabric.

- Dragon, zealot, slayer and personal drop tracking.
- Dungeon map, key alerts, puzzle/terminal guidance and personal bests.
- Mining sessions, powder rates, drill fuel information and forge/recipe tools.
- Storage previews, item inspection and inventory protection options.
- Player profile browsing for inventory, pets, progression and public rankings.
- Missing collection suggestions exclude the unreleased Auto Recombobulator, Scarf's Thesis and Blaze pet.
- Customizable HUDs, themes, favorites, settings search and module shortcuts.
- Optional Discord Rich Presence with controls for shared activity details.
- One-time import of compatible Endsight settings and tracker history.
- Manual updates with readable sources and artifact verification instructions.

Networth is temporarily disabled. Remote item pricing is not included in 1.0.0.
