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

## Editing a document

`YamlDocument` in the same package accepts any YAML root. For clipboard text use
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
discards the replaced node's presentation. Formatting can change on output.

Syntax and duplicate-key failures throw `YamlDocumentException` with a
`mark()`. Codec failures return a `DataResult`. Failed encodings leave the
document unchanged. A source mark describes the original input, so reparse
after edits to refresh positions. Registered YAML configs reread existing
files on save to retain comments and unregistered fields. Keys inside typed
map entries are owned by the entry. All formats use `ConfigFiles.writeAtomic`
and require a filesystem supporting same-directory atomic replacement.
