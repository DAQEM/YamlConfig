# YAML Config

## Codecs on either loader

Use `com.daqem.yamlconfig.api.yaml.YamlOps` with Minecraft codecs. The tree uses
`com.daqem.yamlconfig.api.node.IConfigNode`, ordered string keys and distinct
string, number, boolean and null values. Parsing a quoted number as an integer
returns a codec error. Operations on a prefix leave the prefix intact.

```java
var ops = YamlOps.withRegistries(server.registryAccess());
IConfigNode encoded = Quest.CODEC.encodeStart(ops, quest).getOrThrow();
DataResult<Quest> result = Quest.CODEC.parse(ops, encoded);
```

For plain data use `YamlOps.INSTANCE`. Use `node.sourceMark()` for the
original file name, one-based line and column, and field path when available.

Type mismatches on parsed nodes include the field location. For custom
validation, wrap the field codec before calling `fieldOf`. For example,
`YamlOps.located(Codec.intRange(1, 10)).fieldOf("count")` reports the
location of `$.goals[0].count` when the first goal exceeds the limit.
`YamlDocument.decode` supplies the root location if the codec gives no
more specific location.

## Editing a document

`YamlDocument` in the same package supports mapping, sequence and scalar roots. For clipboard text use
`YamlDocument.parse(sourceName, text)` and `render()`. For files use UTF-8.

```java
var doc = YamlDocument.read(path);
var ops = YamlOps.withRegistries(server.registryAccess());
Quest quest = doc.decode(Quest.CODEC, ops).getOrThrow();
doc.update(Quest.CODEC, ops, editedQuest).getOrThrow();
doc.mapping().remove("obsolete");
doc.save(path);
```

`merge(patch)` and `update` overlay maps in place, append new keys and match
list elements by position, honoring the new list length. Omitted keys survive.
Explicitly remove fields reset to omitted defaults. For a complete field
replacement use `YamlDocument.replace(doc.mapping(), "goals", encodedGoals)`.
The existing node interfaces remain mutable. Direct `put` of a fresh node
discards the replaced node's presentation. Reordering a list also moves
the association with its unknown fields and comments unless you move whole
nodes. The writer preserves quoted strings such as `"001"` and `"true"` and
uses literal blocks for multiline text where YAML allows. Indentation and
other formatting can change. Keys must be scalar and are treated as strings.
Aliases expand to values and recursive aliases are rejected.

Syntax and duplicate-key failures throw `YamlDocumentException` with a
`mark()`. Codec failures return a `DataResult`. Failed encodings leave the
document unchanged. A source mark describes the original input, so reparse
after edits to refresh positions. Registered YAML configs reread existing
files on save to retain comments and unregistered fields. Keys inside typed
map entries are owned by the entry. All formats use `ConfigFiles.writeAtomic`
and require a filesystem supporting same-directory atomic replacement.

## Server permissions

Knot checks `yamlconfig.config.view` for listing and opening server and common
configs, and `yamlconfig.config.edit` on every save. Both fall back to operator
level 2. Grant both to editors. The server uses its registered config path,
entry types, registry and constraints. A rejected edit cannot trigger the
update event or a sync. Custom entry serializers must treat network input as
untrusted and implement their constraints in `IConfigEntry.validate`.

## Registry fields in the editor

When UILib provides `SearchPicker.registry`, use **Pick** to search the
registry and copy an identifier into the field. Pending changes stay in
the editor until you save. With UILib 23.1.1 you can still enter identifiers
directly. The picker is loaded only on the client.

The default `mc-test` suite runs with the pinned UILib release. With a build
that provides the picker, run the opt-in suite using
`mc-test run . --suite mc-test/registry-picker --loaders fabric,neoforge`.
It selects an item by identifier and checks that saving also preserves a
pending edit to another field.

## Reloading edited config files

Registered configs reload when their file is edited outside the game. YAML
Config checks each file about once a second and reads it after it has stayed
unchanged for half a second. Its own saves never count as edits. Server and
common configs reload on the server thread, and a changed common config is
synced to connected players. Client configs reload on the client thread. On a
client without a local server, common configs that a server did not sync also
reload there.

A file that fails to parse keeps every current value until it is edited again.
Keys missing from the file keep their current value, and a deleted file is not
recreated until the next start. Listen for reloads, or opt out per config:

```java
ConfigEvent.registerReload(config -> {
    if (config == MyConfig.CONFIG) MyConfig.apply();
});
IConfigBuilder builder = new ConfigBuilder("example", "example-client", ConfigType.CLIENT)
        .setWatched(false); // Define entries, then build().
```

Server-side reloads also call the `ConfigEvent.register` listeners with the
overworld, as a save from the config screen does. `IConfig#reload()` rereads a
file on demand.

## Enum names in the editor

The config screen shows a translation for each enum constant if one exists,
`yamlconfig.<mod>.<config>.<path>.<constant>` with the constant in lower case,
for example `yamlconfig.example.example-client.hud.anchor.top_left`. Otherwise an
enum implementing `IConfigEnum` supplies `getDisplayName()`, and any other
constant is shown in a readable form such as `Top Left` for `TOP_LEFT`.

## Watching one file

```java
ConfigWatcher watcher = ConfigFiles.watch(path, Duration.ofMillis(250),
        changed -> server.execute(() -> reloadQuest(changed)));
// When the editor closes or the server stops
watcher.close();
```

The parent directory must exist. The callback receives the normalized absolute
path for creation, modification, deletion or replacement after a quiet period.
It runs on a virtual thread. Dispatch game state changes to the game thread.
Writes through this library are suppressed while the bytes match the latest
local write. A subsequent external change is still delivered. Close the handle
to cancel pending callbacks and release the watch service. Exceptions thrown
by the callback are logged and later edits can still trigger a reload.
