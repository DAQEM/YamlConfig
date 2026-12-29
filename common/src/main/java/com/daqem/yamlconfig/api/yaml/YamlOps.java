package com.daqem.yamlconfig.api.yaml;

import com.daqem.yamlconfig.api.node.IConfigNode;
import com.daqem.yamlconfig.api.node.IListNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.impl.node.BaseConfigNode;
import com.daqem.yamlconfig.impl.node.ConfigListNode;
import com.daqem.yamlconfig.impl.node.ConfigMapNode;
import com.daqem.yamlconfig.impl.node.ConfigValueNode;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.RegistryOps;

import java.util.List;
import java.util.stream.Stream;

/** Strict scalar types and ordered, string-keyed mappings over the public config tree. */
public enum YamlOps implements DynamicOps<IConfigNode> {
    INSTANCE;

    public static RegistryOps<IConfigNode> withRegistries(HolderGetter.Provider registries) {
        return RegistryOps.create(INSTANCE, registries);
    }

    /** Attach a field's location to codec-specific errors such as range or custom validation failures. */
    public static <A> Codec<A> located(Codec<A> codec) {
        return codec.mapResult(new Codec.ResultFunction<>() {
            @Override
            public <T> DataResult<Pair<A, T>> apply(DynamicOps<T> ops, T input, DataResult<Pair<A, T>> result) {
                if (!(input instanceof IConfigNode node)) return result;
                return result.mapError(message -> node.sourceMark()
                        .filter(mark -> !message.contains(mark.source() + ":"))
                        .map(mark -> mark + ": " + message).orElse(message));
            }

            @Override
            public <T> DataResult<T> coApply(DynamicOps<T> ops, A input, DataResult<T> result) {
                return result;
            }
        });
    }

    @Override public IConfigNode empty() { return new ConfigValueNode<>(null); }
    @Override public IConfigNode createNumeric(Number value) { return new ConfigValueNode<>(value); }
    @Override public IConfigNode createBoolean(boolean value) { return new ConfigValueNode<>(value); }
    @Override public IConfigNode createString(String value) { return new ConfigValueNode<>(value); }

    @Override
    public <U> U convertTo(DynamicOps<U> ops, IConfigNode input) {
        if (input instanceof IMapNode) return convertMap(ops, input);
        if (input instanceof IListNode) return convertList(ops, input);
        return switch (input.getValue()) {
            case null -> ops.empty();
            case Number n -> ops.createNumeric(n);
            case Boolean b -> ops.createBoolean(b);
            default -> ops.createString(input.getValue().toString());
        };
    }

    private static <T> DataResult<T> expected(IConfigNode input, String type) {
        return DataResult.error(() -> input.sourceMark().map(mark -> mark + ": ").orElse("")
                + "Expected " + type + ", got " + input);
    }

    @Override
    public DataResult<Number> getNumberValue(IConfigNode input) {
        return input.getValue() instanceof Number n ? DataResult.success(n) : expected(input, "number");
    }

    @Override
    public DataResult<Boolean> getBooleanValue(IConfigNode input) {
        return input.getValue() instanceof Boolean b ? DataResult.success(b) : expected(input, "boolean");
    }

    @Override
    public DataResult<String> getStringValue(IConfigNode input) {
        return input.getValue() instanceof String s ? DataResult.success(s) : expected(input, "string");
    }

    @Override
    public DataResult<IConfigNode> mergeToPrimitive(IConfigNode prefix, IConfigNode value) {
        return prefix.getValue() == null ? DataResult.success(value) : expected(prefix, "empty prefix");
    }

    @Override
    public DataResult<IConfigNode> mergeToList(IConfigNode prefix, IConfigNode value) {
        return mergeToList(prefix, List.of(value));
    }

    @Override
    public DataResult<IConfigNode> mergeToList(IConfigNode prefix, List<IConfigNode> values) {
        ConfigListNode result = new ConfigListNode();
        if (prefix instanceof IListNode list) result.getValue().addAll(list.getValue());
        else if (prefix.getValue() != null) return expected(prefix, "list");
        result.getValue().addAll(values);
        result.inheritPresentation(prefix);
        return DataResult.success(result);
    }

    @Override
    public DataResult<IConfigNode> mergeToMap(IConfigNode prefix, IConfigNode key, IConfigNode value) {
        return mergeEntries(prefix, Stream.of(Pair.of(key, value)));
    }

    @Override
    public DataResult<IConfigNode> mergeToMap(IConfigNode prefix, MapLike<IConfigNode> values) {
        return mergeEntries(prefix, values.entries());
    }

    private DataResult<IConfigNode> mergeEntries(IConfigNode prefix, Stream<Pair<IConfigNode, IConfigNode>> entries) {
        ConfigMapNode result = new ConfigMapNode();
        if (prefix instanceof IMapNode map) result.getValue().putAll(map.getValue());
        else if (prefix.getValue() != null) return expected(prefix, "mapping");
        result.inheritPresentation(prefix);
        var iterator = entries.iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (!(entry.getFirst().getValue() instanceof String key)) return expected(entry.getFirst(), "string key");
            result.put(key, withPresentation(result.get(key), entry.getSecond()));
        }
        return DataResult.success(result);
    }

    // A replacement may be shared by multiple keys or come from another document.
    // Copy its outer node before attaching the previous field's comments and mark.
    static IConfigNode withPresentation(IConfigNode previous, IConfigNode value) {
        if (previous == null || previous == value
                || (previous.sourceMark().isEmpty() && previous.getComments().isEmpty())) return value;
        BaseConfigNode copy;
        if (value instanceof IMapNode map) {
            var result = new ConfigMapNode();
            result.getValue().putAll(map.getValue());
            copy = result;
        } else if (value instanceof IListNode list) {
            var result = new ConfigListNode();
            result.getValue().addAll(list.getValue());
            copy = result;
        } else {
            copy = new ConfigValueNode<>(value.getValue());
        }
        copy.inheritPresentation(previous);
        return copy;
    }

    @Override
    public DataResult<MapLike<IConfigNode>> getMap(IConfigNode input) {
        if (!(input instanceof IMapNode map)) return expected(input, "mapping");
        return DataResult.success(new MapLike<>() {
            @Override public IConfigNode get(String key) { return map.get(key); }
            @Override public IConfigNode get(IConfigNode key) {
                return key.getValue() instanceof String s ? get(s) : null;
            }
            @Override public Stream<Pair<IConfigNode, IConfigNode>> entries() {
                return map.entrySet().stream().map(e -> Pair.of(createString(e.getKey()), e.getValue()));
            }
            @Override public String toString() { return map.sourceMark().map(SourceMark::toString).orElse("YAML map"); }
        });
    }

    @Override
    public DataResult<Stream<Pair<IConfigNode, IConfigNode>>> getMapValues(IConfigNode input) {
        return getMap(input).map(MapLike::entries);
    }

    @Override
    public IConfigNode createMap(Stream<Pair<IConfigNode, IConfigNode>> entries) {
        return mergeEntries(empty(), entries).getOrThrow();
    }

    @Override
    public DataResult<Stream<IConfigNode>> getStream(IConfigNode input) {
        return input instanceof IListNode list ? DataResult.success(list.getValue().stream()) : expected(input, "list");
    }

    @Override
    public IConfigNode createList(Stream<IConfigNode> input) {
        ConfigListNode result = new ConfigListNode();
        input.forEachOrdered(result::add);
        return result;
    }

    @Override
    public IConfigNode remove(IConfigNode input, String key) {
        if (!(input instanceof IMapNode map)) return input;
        ConfigMapNode copy = new ConfigMapNode();
        copy.inheritPresentation(map);
        copy.getValue().putAll(map.getValue());
        copy.remove(key);
        return copy;
    }
}
