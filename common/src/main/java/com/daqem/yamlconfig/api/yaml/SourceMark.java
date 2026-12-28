package com.daqem.yamlconfig.api.yaml;

/** Original YAML position. Line and column are one-based, list indices start at zero. */
public record SourceMark(String source, int line, int column, String field) {
    @Override
    public String toString() {
        return source + ":" + line + ":" + column + " (" + field + ")";
    }
}
