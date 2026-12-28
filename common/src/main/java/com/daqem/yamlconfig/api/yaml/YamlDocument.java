package com.daqem.yamlconfig.api.yaml;

import com.daqem.yamlconfig.api.node.IConfigNode;
import com.daqem.yamlconfig.api.node.IListNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.impl.format.yaml.YamlFormat;
import com.daqem.yamlconfig.impl.node.BaseConfigNode;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** A mutable single YAML document. Keep it on one thread. */
public final class YamlDocument {
    private IConfigNode root;

    public YamlDocument(IConfigNode root) {
        this.root = Objects.requireNonNull(root);
    }

    public static YamlDocument read(Path path) throws IOException {
        return parse(path.toString(), Files.readString(path));
    }

    public static YamlDocument parse(String yaml) {
        return parse("<yaml>", yaml);
    }

    public static YamlDocument parse(String source, String yaml) {
        return new YamlDocument(new YamlFormat().readNode(new StringReader(yaml), source));
    }

    public IConfigNode root() { return root; }

    public IMapNode mapping() {
        if (root instanceof IMapNode map) return map;
        throw new YamlDocumentException(root.sourceMark().orElse(new SourceMark("<yaml>", 1, 1, "$")),
                "Expected a mapping");
    }

    public <T> DataResult<T> decode(Codec<T> codec) {
        return decode(codec, YamlOps.INSTANCE);
    }

    public <T> DataResult<T> decode(Codec<T> codec, DynamicOps<IConfigNode> ops) {
        return codec.parse(ops, root).mapError(message -> root.sourceMark()
                .filter(mark -> !message.contains(mark.source() + ":"))
                .map(mark -> mark + ": " + message).orElse(message));
    }

    /** Merge only a successful encoding. Use mapping().remove(key) to delete omitted optional fields. */
    public <T> DataResult<YamlDocument> update(Codec<T> codec, DynamicOps<IConfigNode> ops, T value) {
        DataResult<IConfigNode> encoded = codec.encodeStart(ops, value);
        if (encoded.isError()) return DataResult.error(() -> encoded.error().orElseThrow().message());
        merge(encoded.getOrThrow());
        return DataResult.success(this);
    }

    /** Overlay mappings recursively. Replace sequences by index, keeping comments on surviving elements. */
    public void merge(IConfigNode patch) {
        root = merge(root, Objects.requireNonNull(patch), true);
    }

    /** Replace a field including its contents, retaining presentation for matching keys and indices. */
    public static void replace(IMapNode parent, String key, IConfigNode value) {
        parent.put(key, merge(parent.get(key), Objects.requireNonNull(value), false));
    }

    private static IConfigNode merge(IConfigNode old, IConfigNode patch, boolean keepUnknown) {
        if (old == null || patch == old) return patch;
        if (old instanceof IMapNode map && patch instanceof IMapNode changes) {
            if (!keepUnknown) map.getValue().keySet().retainAll(changes.getValue().keySet());
            changes.entrySet().forEach(e -> map.put(e.getKey(), merge(map.get(e.getKey()), e.getValue(), keepUnknown)));
            return old;
        }
        if (old instanceof IListNode list && patch instanceof IListNode changes) {
            for (int i = 0; i < changes.size(); i++) {
                if (i < list.size()) list.getValue().set(i, merge(list.get(i), changes.get(i), keepUnknown));
                else list.add(changes.get(i));
            }
            list.getValue().subList(changes.size(), list.size()).clear();
            return old;
        }
        if (patch instanceof BaseConfigNode base) base.inheritPresentation(old);
        return patch;
    }

    public String render() {
        StringWriter writer = new StringWriter();
        new YamlFormat().writeNode(writer, root);
        return writer.toString();
    }

    public void save(Path path) throws IOException {
        ConfigFiles.writeAtomic(path, render());
    }
}
