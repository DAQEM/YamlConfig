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
