package com.daqem.yamlconfig.impl.format.yaml;

import com.daqem.yamlconfig.api.yaml.SourceMark;
import org.snakeyaml.engine.v2.comments.CommentLine;
import org.snakeyaml.engine.v2.common.FlowStyle;
import org.snakeyaml.engine.v2.common.ScalarStyle;

import java.util.List;

/** Presentation attached to a value, including the mapping key that owns it. */
public record YamlLayout(SourceMark mark, List<CommentLine> beforeKey, List<CommentLine> afterKey,
                         List<CommentLine> inline, List<CommentLine> end, FlowStyle flow, ScalarStyle style) {
}
