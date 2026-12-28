package com.daqem.yamlconfig.api.yaml;

import com.daqem.yamlconfig.api.exception.YamlConfigException;

/** Syntax or unsupported tree error with a source location. */
public final class YamlDocumentException extends YamlConfigException {
    private final SourceMark mark;

    public YamlDocumentException(SourceMark mark, String problem) {
        super(mark + ": " + problem);
        this.mark = mark;
    }

    public SourceMark mark() { return mark; }
}
