# Changelog

All notable changes to YAML Config are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [2.0.0-PR1] - 2026-12-16

Backport of YAML Config 9.1.0-PR3 (Minecraft 1.21.1) to Minecraft 1.20.1 on Fabric and Forge.

### Added
- Added Knot `2.0.0-PR1` as a required dependency on both loaders. It registers and sends the packets (Fabric networking API / Forge `SimpleChannel`) and provides `StreamCodec`, `ByteBufCodecs` and `CustomPacketPayload`, which Minecraft 1.20.1 does not have.
- Added a JUnit test that sends every built-in config entry type through the sync and config screen packets and through a file in every format.

### Changed
- Ported YAML Config and `testmod` from Minecraft 1.21.1 to Minecraft 1.20.1 and Java 17 (Fabric API `0.92.13+1.20.1`, Fabric Loader `0.20.1`, Fabric Loom `1.10.5`, Forge `47.4.29`, Parchment `2023.09.03`, UILib `2.0.0-PR1`, ModDevGradle (legacy Forge) `2.0.150`, Shadow `9.2.2`, Gradle `8.14.9`).
- Replaced the NeoForge modules with Forge modules. The artifact is now `yamlconfig-forge`.
- Config entry serializers and codecs take `FriendlyByteBuf` instead of `RegistryFriendlyByteBuf`, and Knot's `StreamCodec` instead of the Minecraft one.
- The GitHub workflows run on Java 17 without the Gradle daemon and publish from `1.20.1` and `1.20.1-snapshot`.

### Fixed
- Fixed config entry types being unreadable from packets on Fabric, because Minecraft only gives a registry its values when it freezes and the config entry type registry never does.
- Fixed the game crashing while an invalid ID is typed in a registry entry on the config screen.
- Fixed synced server configs staying active on a Forge client after it leaves the server.
- Fixed the published POM and Gradle module metadata listing the libraries that are already shaded into the jar.
- Fixed the published jars missing the license of YAML Config, and line breaks inside a string in `fabric.mod.json`.

### Removed
- Removed the sending and registration methods from `IPlatformHelper`. Use Knot's networking instead.

## [9.1.0-PR3] - 2026-12-15

### Fixed
- Fixed `DateTimeConfigEntry.Serializer#fromNetwork` reading the minimum and maximum date-time twice from the buffer, which broke opening and saving a server config from the config screen when a date-time entry had a minimum or maximum. The network format is unchanged.

### Added
- Added a JUnit test for the `DateTimeConfigEntry` network round trip.

## [9.1.0-PR2] - 2026-12-15

### Changed
- Backported YAML Config `23.1.0` and `testmod` from Minecraft 26.4 to Minecraft 1.21.1 on Java 21 (Fabric API `0.116.19+1.21.1`, Fabric Loader `0.20.1`, NeoForge `21.1.268`, NeoForm `1.21.1-20240808.144430`, Parchment `2024.11.17`, UILib `9.1.0-PR2`, ModDevGradle `2.0.150`, Gradle `9.9.4`).
- Switched the Fabric modules to `net.fabricmc.fabric-loom-remap` (`1.17.21`). The published Fabric jar is now the shaded jar remapped to intermediary.
- Replaced `Identifier` with `ResourceLocation` and `GuiGraphicsExtractor` with `GuiGraphics` in all public signatures. YAML Config's own names (`defineIdentifier`, `IIdentifierConfigEntry`, `IdentifierConfigEntry`) are unchanged.
- Changed `KeyPressEvent#onKeyPress` to take `(Minecraft, int key, int scanCode, int action)`, and `YamlConfigClient.YAML_CONFIG_CATEGORY` to a `String` translation key.
- Changed `CrossButtonComponent` to extend `CustomButtonWidget`, and the reset and save buttons to override `renderWidget` instead of `extractContents`.

### Fixed
- Fixed the NeoForge `jar` and `shadowJar` tasks writing to the same file, which made the contents of the published jar depend on task order.

## [23.1.0] - 2026-12-13

### Changed
- Ported YAML Config and `testmod` from Minecraft 26.3 to Minecraft 26.4 (Fabric API `0.169.4+26.4`, Fabric Loader `0.20.1`, NeoForge `26.4.0.25-beta`, NeoForm `26.4-1`, UILib `23.1.0`, Fabric Loom `1.20.2`, ModDevGradle `2.0.150`, Gradle `9.9.4`).
- Updated `ButtonWidget#extractContents` overrides in `CrossButtonComponent`, `ResetValueButtonComponent`, and `ConfigScreen` to the new single-argument `(GuiGraphicsExtractor)` signature.
- Migrated sprite blitting in `CrossButtonComponent` and `ResetValueButtonComponent` from removed `RenderPipelines.GUI_TEXTURED` to `GuiPipeline.TEXTURED`, and updated `CrossButtonComponent` from `isHoveredOrFocused()` to `isHighlighted()`.
- Updated `CycleButtonWidget` construction in `BooleanConfigEntryComponent` and `EnumConfigEntryComponent` for UILib `23.1.0` / Minecraft `26.4` (removed duplicate `Component` argument and switched to `AbstractCycleButton.ValueListSupplier`).
- Updated `YamlOnlyConfigEntryComponent` to hide the reset button via `setVisible(false)` instead of direct `visible` field assignment.
- Updated `YamlConfigClientFabric` to pass the new `repeat` flag (`false`) to `KeyEvent`.
- Updated `yamlconfig-common.mixins.json` compatibility level to `JAVA_25` and updated `.github/workflows/publish.yml` and `.github/workflows/test.yml` branch triggers to `26.4` / `26.4-dev`.

## [22.1.0] - 2026-10-10

### Changed
- Ported YAML Config and `testmod` from Minecraft 26.2 to Minecraft 26.3 (Fabric API `0.162.0+26.3`, Fabric Loader `0.19.5`, NeoForge `26.3.0.64-beta`, NeoForm `26.3-1`, UILib `22.1.0`, Fabric Loom `1.18-SNAPSHOT`, ModDevGradle `2.0.148`, Gradle `9.8.0`).
- Switched publishing from `me.shedaniel.unified-publishing` to `me.modmuss50.mod-publish-plugin` (`2.1.1`) in `build.gradle`, `gradle/scripts/publishing.gradle`, and `.github/workflows/publish.yml`.
- Updated `YamlConfigClient.CONFIGS_KEY` from `InputConstants.Type.KEYSYM` to `InputConstants.Type.KEYBOARD`.
- Migrated packet and config entry network serialization from `FriendlyByteBuf` collection/map helpers to `ByteBufCodecs` and `StreamCodec`:
  - Added `IConfig.CONFIG_CODEC`, `IConfig.CONFIG_LIST_CODEC`, and `IComments.COMMENTS_CODEC` (`toNetwork` / `fromNetwork`).
  - Updated `ClientboundOpenConfigsScreenPacket`, `ClientboundSyncConfigPacket`, `ServerboundOpenConfigsScreenPacket`, all built-in config entry serializers (`Boolean`, `DateTime`, `Enum`, `Stack`, `String`, `Identifier`, `Registry`, numeric, list, and map entries), and `TestConfigEntrySerializer`.

### Fixed
- Updated `ClientboundSyncConfigPacket` to encode `IConfig#getSyncEntries()` instead of `IConfig#getEntries()`, excluding non-synced entries from sync packets.

## [21.1.0] - 2026-06-17

### Changed
- Ported YAML Config and `testmod` from Minecraft 26.1.1 to Minecraft 26.2 (Fabric API `0.152.1+26.2`, Fabric Loader `0.19.3`, NeoForge `26.2.0.1-beta`, NeoForm `26.2-1`, UILib `21.1.0`, Gradle `9.5.0`).
- Updated screen access in `KeyPressEvent`, `ConfigsCategoryComponent`, `ConfigScreen`, `ClientboundOpenConfigScreenPacketHandler`, and `ClientboundOpenConfigsScreenPacketHandler` from `Minecraft#screen` / `Minecraft#setScreen` to `Minecraft#gui.screen()` / `Minecraft#gui.setScreen`.
- Replaced `Tuple<EditBoxWidget, EditBoxWidget>` in `BaseMapConfigEntryComponent` and its subclasses (`StringMapConfigEntryComponent`, `DoubleMapConfigEntryComponent`, `FloatMapConfigEntryComponent`, `IntegerMapConfigEntryComponent`) with a dedicated `EditBoxPair` record.

## [20.1.2] - 2026-06-03

### Added
- Added `ConfigsScreen#addServerConfigs` to dynamically merge incoming server and common configs into an already-open `ConfigsScreen` and rebuild widgets.

### Changed
- Expanded supported Minecraft versions to include `26.1.2` (`26.1`, `26.1.1`, `26.1.2`).
- Updated `KeyPressEvent` to immediately open `ConfigsScreen` with client configs before requesting server configs, and updated `ClientboundOpenConfigsScreenPacketHandler` to append server configs when the screen is already open.

### Fixed
- Guarded `sendToServer` in `PlatformHelperFabric` (`ClientPlayNetworking.canSend`) and `PlatformHelperNeoForge` (handling `UnsupportedOperationException`) so client configs still open cleanly when connected to a server without YAML Config installed.

## [19.1.2] - 2026-06-03

### Fixed
- Fixed NeoForge `YamlConfigExpectPlatformImpl#sendToPlayer` on the Minecraft 1.21.11 branch to use `PacketDistributor.sendToPlayer` and ignore `UnsupportedOperationException` when the client does not have YAML Config installed.

## [19.1.1] - 2026-06-03

### Fixed
- Backported client-side `ConfigsScreen` handling (`KeyPressEvent`, `ConfigsScreen#addServerConfigs`, `ClientboundOpenConfigsScreenPacketHandler`, and guarded `sendToServer` on Fabric/NeoForge) to Minecraft 1.21.11 so client configs show even when the server does not have YAML Config installed.

## [9.0.0] - 2026-05-22

### Added
- Added Maven publishing configuration (`maven-publish`) for `common`, `fabric`, and `neoforge` modules on the Minecraft 1.21 / 1.21.1 branch.

### Changed
- Adopted the new versioning scheme (`9.0.0`, aligned with UILib `9.0.0`) for Minecraft 1.21 / 1.21.1.

## [20.1.1] - 2026-04-08

### Changed
- Updated to UILib `20.1.2`, removing YAML Config's internal `EmptyComponent` in favor of UILib's `EmptyComponent` and updating GUI component/screen constructors across `ConfigCategoryComponent`, `ConfigsCategoryComponent`, `MarginComponent`, `TruncatedKeyTextComponent`, entry components, `ConfigScreen`, and `ConfigsScreen`.
- Added `com.gradleup.shadow` (`9.4.1`) to `buildSrc/src/main/groovy/multiloader-loader.gradle` with `shadowBundle` dependencies in `fabric` and `neoforge`, relocating SnakeYAML, Night Config, Jankson, Configurate, Typesafe Config, and Geantyref under `com.daqem.yamlconfig.libs.*` and publishing `shadowJar` artifacts.

## [20.1.0] - 2026-04-07

### Changed
- Ported YAML Config and `testmod` from Minecraft 1.21.11 to Minecraft 26.1 / 26.1.1 (Java 25, Fabric API `0.145.3+26.1.1`, Fabric Loader `0.18.6`, NeoForge `26.1.1.1-beta`, NeoForm `26.1.1-1`, UILib `20.1.1`, Gradle `9.2.0`).
- Migrated build system from Architectury Loom to standard multiloader Gradle convention plugins (`buildSrc`, Fabric Loom `1.15.5`, ModDevGradle `2.0.141`).
- Replaced `@ExpectPlatform` (`YamlConfigExpectPlatform`) with a `ServiceLoader`-based platform abstraction (`Services.PLATFORM` / `IPlatformHelper` with `PlatformHelperFabric` and `PlatformHelperNeoForge`).
- Updated GUI rendering methods across `ConfigScreen` and GUI components for Minecraft 26.1 (`GuiGraphicsExtractor#extractContents`).

## [19.1.0] - 2026-02-20

### Changed
- Refactored Gradle configuration into shared scripts under `gradle/scripts/` (`java.gradle`, `dependencies.gradle`, `platform.gradle`, `publishing.gradle`, `maven-publishing.gradle`) and updated dependencies to UILib `19.1.0`, Fabric Loader `0.18.4`, Fabric API `0.141.3+1.21.11`, and NeoForge `21.11.38-beta`.

### Fixed
- Fixed shaded library relocations (`org.snakeyaml`, `com.electronwill.nightconfig`, `blue.endless.jankson`, `org.spongepowered.configurate`, `com.typesafe.config`, `io.leangen.geantyref`) under `com.daqem.yamlconfig.libs.*` in `gradle/scripts/platform.gradle`.
- Fixed `archiveClassifier` naming for remapped and sources jars and `neoforge_version` property expansion in `neoforge.mods.toml`.

## [19.0.1] - 2025-12-22

### Fixed
- Fixed config values being overwritten on restart in `BaseConfig#deserializeFromNode` by iterating over `stack.get()` instead of `stack.getEntries()`.

## [19.0.0] - 2025-12-20

### Added
- Added multi-format configuration support (`ConfigExtension`, `IConfigFormat`, and format-agnostic node tree `IConfigNode`, `IMapNode`, `IListNode`, `IValueNode`), adding JSON5 (`Json5Format` via Jankson), TOML (`TomlFormat` via Night Config), and HOCON/CONF (`HoconFormat` via Configurate) alongside YAML (`YamlFormat` via SnakeYAML Engine).
- Added `LongConfigEntry` (`ILongConfigEntry`, `LongConfigEntryComponent`, `ConfigEntryTypes.LONG`, and `IConfigBuilder` methods).
- Added `ConfigEvent` for listening to config updates on client save and server `ServerboundSaveConfigPacket`.
- Added custom config entry GUI component registration via `ConfigEntryComponentRegistry` and a fallback `YamlOnlyConfigEntryComponent`.
- Added `testmod-common`, `testmod-fabric`, and `testmod-neoforge` subprojects with test configs covering every entry type and file format.
- Added Javadoc across the public API.

### Changed
- Ported YAML Config to Minecraft 1.21.11 (Fabric Loader `0.18.3`, NeoForge `21.11.0-beta`), migrating `ResourceLocation` config entries and APIs to `Identifier` (`IIdentifierConfigEntry`, `IdentifierConfigEntry`, `IdentifierConfigEntryComponent`).
- Removed the Architectury API dependency, implementing networking, key mapping registration, and lifecycle/key events directly on Fabric and NeoForge.
- Preserved config entry ordering in the in-game configuration screen (`ConfigEntryComponentBuilder`, `ConfigCategoryComponent`).
- Adopted the new major version numbering scheme (`19.0.0`).

### Fixed
- Fixed `BaseConfig#serializeToNode` iterating `stack.getEntries()` instead of `stack.get()`, which broke `push`/`pop` nested config sections.
- Fixed config file creation in nested subdirectories in `BaseConfig` and `YamlFileWriter`.
- Fixed numeric config entry max input length handling in `BaseNumericConfigEntryComponent`.

## [1.3.2-1.21.9] - 2025-10-03

### Changed
- Ported YAML Config to Minecraft 1.21.9 (NeoForge `21.9.9-beta`), updating `YamlConfigClient` key mapping category, `KeyPressEvent` input handling, and `ServerboundSaveConfigPacket`.

## [1.3.2-1.21.6] - 2025-09-15

### Fixed
- Fixed dedicated server crash caused by client-only GUI component creation methods on `IConfigEntry` by moving component instantiation into `ConfigEntryComponentBuilder`.

## [1.3.1-1.21.6] - 2025-09-15

### Fixed
- Fixed dedicated server / client-only class loading crash (`#12`) by splitting client packet handlers (`ClientboundOpenConfigScreenPacketHandler`, `ClientboundOpenConfigsScreenPacketHandler`, `ClientboundSyncConfigPacketHandler`) and NeoForge client initialization (`YamlConfigNeoForgeClient`).
- Fixed category header vertical spacing in `ConfigCategoryComponent`.

## [1.3.0-1.21.6] - 2025-09-07

### Changed
- Ported YAML Config to Minecraft 1.21.6–1.21.8 (Fabric Loader `0.17.2`, Fabric API `0.128.2+1.21.6`, NeoForge `21.6.20-beta`, Architectury `17.0.6`, UILib `2.1.0-1.21.6`) and updated all config screens and entry components for UILib 2.1.
- Switched `IStackConfigEntry` / `StackConfigEntry` from `HashMap` to `LinkedHashMap` and updated network serialization to preserve entry order, default values, and comments.

## [1.2-1.21.5] - 2025-07-11

### Changed
- Version bump release (`1.2-1.21.5` and `1.2-1.21`) for republishing.

## [1.1-1.21.5] - 2025-04-03

### Fixed
- Fixed `ConcurrentModificationException` in `ConfigManager` by switching to `ConcurrentHashMap` and fixed dedicated server crash when UILib is not installed by marking `IConfigEntry#createComponent` as client-only (also released as `1.1-1.21` for Minecraft 1.21).

## [1.0-1.21.5] - 2025-03-26

### Changed
- Ported YAML Config to Minecraft 1.21.5 (Fabric Loader `0.16.10`, Fabric API `0.119.5+1.21.5`, NeoForge `21.5.2-beta`, Architectury `16.0.3`, UILib `1.0-1.21.5`), updating `RegistryConfigEntry`, `StackConfigEntry`, `ClientboundSyncConfigPacket`, and GUI components.

## [1.0-1.21] - 2025-01-25

### Fixed
- Fixed SnakeYAML not being bundled in the published Fabric and NeoForge jars.

## [0.1-1.21] - 2024-10-26

### Added
- Initial release of YAML Config for Minecraft 1.21 on Fabric and NeoForge, providing:
  - YAML-backed `CLIENT`, `COMMON`, and `SERVER` configuration files (`ConfigBuilder`, `ConfigManager`, `ClientConfig`, `CommonConfig`, `ServerConfig`) with comment support (`Comments`), nested sections (`StackConfigEntry`), and file reading/writing (`YamlFileWriter`).
  - Built-in config entry types and validation for booleans, strings, integers, floats, doubles, enums, date-times, resource locations, Minecraft registry entries, lists (string, integer, float, double), and maps (string, integer, float, double).
  - Client/server networking (`ClientboundSyncConfigPacket`, `ClientboundOpenConfigScreenPacket`, `ClientboundOpenConfigsScreenPacket`, `ServerboundOpenConfigScreenPacket`, `ServerboundOpenConfigsScreenPacket`, `ServerboundSaveConfigPacket`) for syncing configs on player join and editing server/common configs in-game.
  - In-game configuration UI (`ConfigsScreen`, `ConfigScreen`, and per-entry components powered by UILib) accessible via keybinding (`F12`).
