package com.daqem.yamlconfig;

import com.daqem.yamlconfig.api.node.IListNode;
import com.daqem.yamlconfig.api.node.IMapNode;
import com.daqem.yamlconfig.api.yaml.*;
import com.mojang.serialization.Codec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class YamlDocumentTest {
    @Test void documentRoundTrip(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("quest.yaml");
        Files.writeString(file, """
                # header
                id: "001" # padded
                enabled: 'true'
                goals: # header on list
                  - count: 2 # target
                    # nested
                    extra: [true, "02"] # flow
                # text
                description: old
                big: 9223372036854775807
                empty: null
                # footer
                """);
        var doc = YamlDocument.read(file);
        doc.merge(YamlDocument.parse("goals:\n  - count: 3\n").root());
        doc.update(Codec.STRING.fieldOf("description").codec(), YamlOps.INSTANCE, "one\ntwo").getOrThrow();
        doc.save(file);
        String output = Files.readString(file);
        for (String part : List.of("# header", "\"001\" # padded", "'true'", "# header on list", "3 # target",
                "# nested", "# flow", "# text", "description: |-", "# footer")) {
            assertTrue(output.contains(part), output);
        }
        var copy = YamlDocument.read(file);
        assertEquals(output, copy.render());
        var map = copy.mapping();
        assertEquals(List.of("id", "enabled", "goals", "description", "big", "empty"), List.copyOf(map.getValue().keySet()));
        assertEquals("001", map.get("id").getValue());
        assertEquals("true", map.get("enabled").getValue());
        assertEquals(Long.MAX_VALUE, map.get("big").getValue());
        assertNull(map.get("empty").getValue());
        assertEquals("one\ntwo", map.get("description").getValue());
        var goal = (IMapNode) ((IListNode) map.get("goals")).get(0);
        assertEquals("02", ((IListNode) goal.get("extra")).get(1).getValue());
    }

    @Test void diagnosticsAndRecovery(@TempDir Path directory) throws IOException {
        Path file = directory.resolve("bad.yaml");
        Files.writeString(file, "goals:\n  - count: 'oops'\n");
        var doc = YamlDocument.read(file);
        var codec = Codec.INT.fieldOf("count").codec().listOf().fieldOf("goals").codec();
        String error = doc.decode(codec).error().orElseThrow().message();
        assertTrue(error.contains("bad.yaml:2:") && error.contains("$.goals[0].count"), error);
        String original = doc.render();
        assertTrue(doc.update(Codec.intRange(0, 1), YamlOps.INSTANCE, 4).isError());
        assertEquals(original, doc.render());
        var duplicate = assertThrows(YamlDocumentException.class, () -> YamlDocument.parse("foo: 1\nfoo: 2"));
        assertEquals(new SourceMark("<yaml>", 2, 1, "$.foo"), duplicate.mark());
        Files.writeString(file, "bad: [");
        assertThrows(YamlDocumentException.class, () -> YamlDocument.read(file));
        assertEquals("bad: [", Files.readString(file));
        doc.save(file);
        assertEquals(original, YamlDocument.read(file).render());
    }

    @Test void syntaxAndSemanticErrorsIncludeFieldContext() {
        var syntax = assertThrows(YamlDocumentException.class,
                () -> YamlDocument.parse("quest.yaml", "goal:\n  count: [1,}"));
        assertEquals("$.goal.count", syntax.mark().field());
        assertEquals(2, syntax.mark().line());
        var doc = YamlDocument.parse("quest.yaml", "goals:\n  - count: 99");
        var codec = YamlOps.located(Codec.intRange(1, 10)).fieldOf("count").codec().listOf().fieldOf("goals").codec();
        String message = doc.decode(codec).error().orElseThrow().message();
        assertTrue(message.contains("quest.yaml:2:") && message.contains("$.goals[0].count"), message);
    }

    @Test void multilineEditKeepsInlineCommentOnHeader() {
        var doc = YamlDocument.parse("text: old # important\nother: yes\n");
        doc.update(Codec.STRING.fieldOf("text").codec(), "first\nsecond").getOrThrow();
        assertTrue(doc.render().startsWith("text: |- # important\n"), doc.render());
        assertEquals(doc.render(), YamlDocument.parse(doc.render()).render());
    }

    @Test void scalarAndSequenceRoots() {
        var strings = List.of("true", "001", "0", "null", "", "foo\nbar\n");
        var codec = Codec.STRING.listOf();
        var doc = new YamlDocument(codec.encodeStart(YamlOps.INSTANCE, strings).getOrThrow());
        assertEquals(strings, YamlDocument.parse(doc.render()).decode(codec).getOrThrow());
        assertEquals(true, YamlDocument.parse("true").decode(Codec.BOOL).getOrThrow());
    }
}
