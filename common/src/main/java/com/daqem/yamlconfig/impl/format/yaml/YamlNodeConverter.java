package com.daqem.yamlconfig.impl.format.yaml;

import com.daqem.yamlconfig.api.node.*;
import com.daqem.yamlconfig.api.yaml.SourceMark;
import com.daqem.yamlconfig.api.yaml.YamlDocumentException;
import com.daqem.yamlconfig.impl.node.*;
import org.snakeyaml.engine.v2.comments.CommentLine;
import org.snakeyaml.engine.v2.comments.CommentType;
import org.snakeyaml.engine.v2.common.FlowStyle;
import org.snakeyaml.engine.v2.common.ScalarStyle;
import org.snakeyaml.engine.v2.nodes.*;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class YamlNodeConverter {
    public static IMapNode toGeneric(Node root) {
        return root instanceof MappingNode ? (IMapNode) read(root, "<yaml>") : new ConfigMapNode();
    }

    static IConfigNode read(Node root, String source) {
        return root == null ? new ConfigMapNode() : read(root, null, source, "$");
    }

    private static SourceMark mark(Node node, String source, String field) {
        return node.getStartMark().map(m -> new SourceMark(source, m.getLine() + 1, m.getColumn() + 1, field))
                .orElse(new SourceMark(source, 1, 1, field));
    }

    private static BaseConfigNode read(Node node, Node key, String source, String field) {
        SourceMark mark = mark(node, source, field);
        if (node.isRecursive()) throw new YamlDocumentException(mark, "Recursive alias");
        BaseConfigNode result;
        if (node instanceof ScalarNode scalar) {
            try {
                result = new ConfigValueNode<>(parseScalar(scalar));
            } catch (NumberFormatException e) {
                throw new YamlDocumentException(mark, "Invalid numeric scalar " + scalar.getValue());
            }
        } else if (node instanceof SequenceNode sequence) {
            ConfigListNode list = new ConfigListNode();
            for (Node child : sequence.getValue()) {
                list.add(read(child, null, source, field + "[" + list.size() + "]"));
            }
            result = list;
        } else if (node instanceof MappingNode mapping) {
            ConfigMapNode map = new ConfigMapNode();
            for (NodeTuple tuple : mapping.getValue()) {
                if (!(tuple.getKeyNode() instanceof ScalarNode name)) {
                    throw new YamlDocumentException(mark(tuple.getKeyNode(), source, field), "Expected scalar key");
                }
                String child = field + "." + name.getValue();
                if (map.containsKey(name.getValue())) {
                    throw new YamlDocumentException(mark(name, source, child), "Duplicate key");
                }
                map.put(name.getValue(), read(tuple.getValueNode(), name, source, child));
            }
            result = map;
        } else {
            throw new YamlDocumentException(mark, "Unsupported node");
        }
        result.setLayout(new YamlLayout(mark,
                key == null ? List.of() : comments(key.getBlockComments()),
                key == null ? List.of() : comments(key.getInLineComments()),
                comments(node.getInLineComments()), comments(node.getEndComments()),
                node instanceof CollectionNode<?> c ? c.getFlowStyle() : FlowStyle.BLOCK,
                node instanceof ScalarNode s ? s.getScalarStyle() : ScalarStyle.PLAIN));
        result.setComments(comments(node.getBlockComments()).stream().map(CommentLine::getValue).toList());
        return result;
    }

    // Drop parser marks here so comments do not retain the entire input buffer.
    private static List<CommentLine> comments(List<CommentLine> lines) {
        if (lines == null) return List.of();
        return lines.stream().map(line -> comment(line.getValue(), line.getCommentType())).toList();
    }

    private static CommentLine comment(String value, CommentType type) {
        return new CommentLine(Optional.empty(), Optional.empty(), value, type);
    }

    private static Object parseScalar(ScalarNode scalar) {
        String value = scalar.getValue();
        Tag tag = scalar.getTag();
        if (Tag.NULL.equals(tag)) return null;
        if (Tag.BOOL.equals(tag)) return Boolean.valueOf(value);
        if (Tag.INT.equals(tag)) {
            BigInteger n = value.startsWith("0x") ? new BigInteger(value.substring(2), 16)
                    : value.startsWith("0o") ? new BigInteger(value.substring(2), 8) : new BigInteger(value);
            if (n.bitLength() < 32) return n.intValue();
            if (n.bitLength() < 64) return n.longValue();
            return n;
        }
        if (Tag.FLOAT.equals(tag)) {
            return switch (value.toLowerCase(java.util.Locale.ROOT)) {
                case ".inf", "+.inf" -> Double.POSITIVE_INFINITY;
                case "-.inf" -> Double.NEGATIVE_INFINITY;
                case ".nan" -> Double.NaN;
                default -> Double.valueOf(value);
            };
        }
        return value;
    }

    public static Node fromGeneric(IMapNode root) {
        return write(root);
    }

    private static YamlLayout layout(IConfigNode node) {
        return node instanceof BaseConfigNode base ? base.layout() : null;
    }

    static Node write(IConfigNode node) {
        YamlLayout layout = layout(node);
        FlowStyle flow = layout == null ? FlowStyle.BLOCK : layout.flow();
        Node result;
        if (node instanceof IValueNode<?> value) {
            result = scalar(value.getValue(), layout);
        } else if (node instanceof IListNode list) {
            List<Node> children = new ArrayList<>();
            for (IConfigNode child : list.getValue()) {
                Node item = write(child);
                // Block collections in a sequence have no key to carry a header comment.
                if (item instanceof CollectionNode<?> collection && collection.getFlowStyle() == FlowStyle.BLOCK
                        && item.getInLineComments() != null && !item.getInLineComments().isEmpty()) {
                    var lines = new ArrayList<>(item.getBlockComments());
                    item.getInLineComments().forEach(line -> lines.add(comment(line.getValue(), CommentType.BLOCK)));
                    item.setBlockComments(lines);
                    item.setInLineComments(List.of());
                }
                children.add(item);
            }
            result = new SequenceNode(Tag.SEQ, children, flow);
        } else if (node instanceof IMapNode map) {
            List<NodeTuple> tuples = new ArrayList<>();
            for (var entry : map.entrySet()) {
                Node key = new ScalarNode(Tag.STR, entry.getKey(), ScalarStyle.PLAIN);
                YamlLayout child = layout(entry.getValue());
                if (child != null) {
                    key.setBlockComments(child.beforeKey());
                    key.setInLineComments(child.afterKey());
                }
                Node value = write(entry.getValue());
                // The emitter takes header comments for block values from their key.
                boolean blockValue = value instanceof ScalarNode scalar && scalar.getScalarStyle() == ScalarStyle.LITERAL
                        || value instanceof CollectionNode<?> collection && collection.getFlowStyle() == FlowStyle.BLOCK;
                if (blockValue && child != null && !child.inline().isEmpty() && child.afterKey().isEmpty()) {
                    key.setInLineComments(child.inline());
                    value.setInLineComments(List.of());
                }
                tuples.add(new NodeTuple(key, value));
            }
            result = new MappingNode(Tag.MAP, tuples, flow);
        } else {
            throw new IllegalArgumentException("Unknown node type: " + node.getClass());
        }
        if (layout != null) {
            result.setInLineComments(layout.inline());
            result.setEndComments(layout.end());
        }
        result.setBlockComments(node.getComments().stream()
                .map(s -> comment(s, "\n".equals(s) ? CommentType.BLANK_LINE : CommentType.BLOCK)).toList());
        return result;
    }

    private static ScalarNode scalar(Object value, YamlLayout layout) {
        String text = String.valueOf(value);
        ScalarStyle style = ScalarStyle.PLAIN;
        Tag tag = switch (value) {
            case null -> Tag.NULL;
            case Boolean b -> Tag.BOOL;
            case Byte b -> Tag.INT;
            case Short s -> Tag.INT;
            case Integer i -> Tag.INT;
            case Long l -> Tag.INT;
            case BigInteger n -> Tag.INT;
            case Number n -> Tag.FLOAT;
            default -> Tag.STR;
        };
        if (tag == Tag.STR) {
            if (text.contains("\n")) style = ScalarStyle.LITERAL;
            else if (layout != null && (layout.style() == ScalarStyle.DOUBLE_QUOTED
                    || layout.style() == ScalarStyle.SINGLE_QUOTED)) style = layout.style();
        } else if (tag == Tag.FLOAT) {
            text = switch (text) {
                case "NaN" -> ".nan";
                case "Infinity" -> ".inf";
                case "-Infinity" -> "-.inf";
                default -> text;
            };
        }
        return new ScalarNode(tag, text, style);
    }
}
