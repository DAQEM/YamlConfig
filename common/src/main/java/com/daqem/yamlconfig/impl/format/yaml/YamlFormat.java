package com.daqem.yamlconfig.impl.format.yaml;

import com.daqem.yamlconfig.api.config.ConfigExtension;
import com.daqem.yamlconfig.api.format.IConfigFormat;
import com.daqem.yamlconfig.api.node.IConfigNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.api.yaml.SourceMark;
import com.daqem.yamlconfig.api.yaml.YamlDocumentException;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.composer.Composer;
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.parser.ParserImpl;
import org.snakeyaml.engine.v2.scanner.StreamReader;
import org.snakeyaml.engine.v2.schema.CoreSchema;

import java.io.Reader;
import java.io.Writer;
import java.util.List;

public class YamlFormat implements IConfigFormat {
    private final LoadSettings loadSettings = LoadSettings.builder().setParseComments(true)
            .setSchema(new CoreSchema()).build();
    private final DumpSettings dumpSettings = DumpSettings.builder().setDumpComments(true)
            .setSchema(new CoreSchema()).build();

    @Override
    public IMapNode read(Reader reader) {
        IConfigNode root = readNode(reader, "<yaml>");
        if (root instanceof IMapNode map) return map;
        throw new YamlDocumentException(root.sourceMark().orElseThrow(), "Expected a mapping");
    }

    public IConfigNode readNode(Reader reader, String source) {
        FieldComposer composer = null;
        try {
            composer = new FieldComposer(loadSettings, reader);
            return YamlNodeConverter.read(composer.getSingleNode().orElse(null), source);
        } catch (YamlEngineException e) {
            String field = composer == null ? "$" : composer.field;
            SourceMark mark = new SourceMark(source, 1, 1, field);
            if (e instanceof MarkedYamlEngineException error) {
                mark = error.getProblemMark().or(error::getContextMark)
                        .map(m -> new SourceMark(source, m.getLine() + 1, m.getColumn() + 1, field)).orElse(mark);
            }
            throw new YamlDocumentException(mark, e.getMessage());
        }
    }

    // Keep the active mapping path for syntax errors that occur before a node tree exists.
    private static final class FieldComposer extends Composer {
        private String field = "$";

        FieldComposer(LoadSettings settings, Reader reader) {
            super(settings, new ParserImpl(settings, new StreamReader(settings, reader)));
        }

        @Override
        protected void composeMappingChildren(List<NodeTuple> children, MappingNode node) {
            Node key = composeKeyNode(node);
            String parent = field;
            if (key instanceof ScalarNode name) field += "." + name.getValue();
            children.add(new NodeTuple(key, composeValueNode(node)));
            field = parent;
        }
    }

    @Override
    public void write(Writer writer, IMapNode rootNode) {
        writeNode(writer, rootNode);
    }

    public void writeNode(Writer writer, IConfigNode root) {
        new Dump(dumpSettings).dumpNode(YamlNodeConverter.write(root), new YamlWriterWrapper(writer));
    }

    @Override
    public String getExtension() {
        return ConfigExtension.YAML.getExtension();
    }
}
