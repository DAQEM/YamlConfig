package com.daqem.yamlconfig.impl.format.yaml;

import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.comments.CommentLine;
import org.snakeyaml.engine.v2.comments.CommentType;
import org.snakeyaml.engine.v2.events.AliasEvent;
import org.snakeyaml.engine.v2.events.CommentEvent;
import org.snakeyaml.engine.v2.events.Event;
import org.snakeyaml.engine.v2.events.SequenceStartEvent;
import org.snakeyaml.engine.v2.nodes.*;
import org.snakeyaml.engine.v2.parser.ParserImpl;
import org.snakeyaml.engine.v2.scanner.StreamReader;

import java.io.Reader;
import java.util.*;

/**
 * SnakeYAML's composer reuses the anchored node and discards comments on each alias.
 * Record those events before composition, then attach them to distinct occurrences.
 * The composer still checks unknown anchors, recursion and the collection alias limit.
 */
final class PresentationParser extends ParserImpl {
    private record Alias(AliasEvent event, List<CommentLine> before, List<CommentLine> inline) {}

    private final Deque<Alias> aliases = new ArrayDeque<>();
    private final List<CommentLine> before = new ArrayList<>();
    private final Set<Node> anchors = Collections.newSetFromMap(new IdentityHashMap<>());
    private Alias pending;

    PresentationParser(LoadSettings settings, Reader reader) {
        super(settings, new StreamReader(settings, reader));
    }

    @Override
    public Event next() {
        Event event = super.next();
        if (event instanceof CommentEvent comment) {
            if (comment.getCommentType() != CommentType.IN_LINE) before.add(new CommentLine(comment));
            else if (pending != null) pending.inline.add(new CommentLine(comment));
        } else {
            pending = null;
            if (event instanceof AliasEvent alias) {
                pending = new Alias(alias, List.copyOf(before), new ArrayList<>());
                aliases.addLast(pending);
            }
            // The first dash in a block list comes after the comments on its first item.
            if (!(event instanceof SequenceStartEvent sequence && !sequence.isFlow())) before.clear();
        }
        return event;
    }

    // Visit in parser order, traversing each anchored collection only at its definition.
    Node restoreAliases(Node node) {
        if (aliases.isEmpty() || node == null || node.isRecursive()) return node;
        if (node.getAnchor().isPresent() && !anchors.add(node)) {
            Alias alias = aliases.removeFirst();
            var start = alias.event.getStartMark();
            var end = alias.event.getEndMark();
            Node occurrence = switch (node) {
                case ScalarNode s -> new ScalarNode(s.getTag(), true, s.getValue(), s.getScalarStyle(), start, end);
                case SequenceNode s -> new SequenceNode(s.getTag(), true, s.getValue(), s.getFlowStyle(), start, end);
                case MappingNode m -> new MappingNode(m.getTag(), true, m.getValue(), m.getFlowStyle(), start, end);
                default -> throw new IllegalStateException("Unsupported YAML alias target");
            };
            occurrence.setBlockComments(alias.before);
            occurrence.setInLineComments(alias.inline);
            return occurrence;
        }
        if (node instanceof SequenceNode list) {
            list.getValue().replaceAll(this::restoreAliases);
        } else if (node instanceof MappingNode map) {
            map.getValue().replaceAll(pair -> new NodeTuple(
                    restoreAliases(pair.getKeyNode()), restoreAliases(pair.getValueNode())));
        }
        return node;
    }
}
