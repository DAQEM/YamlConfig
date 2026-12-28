package com.daqem.yamlconfig.impl.node;

import com.daqem.yamlconfig.api.node.IConfigNode;

import com.daqem.yamlconfig.api.yaml.SourceMark;
import com.daqem.yamlconfig.impl.format.yaml.YamlLayout;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

public abstract class BaseConfigNode implements IConfigNode {

    private List<String> comments = new ArrayList<>();
    private YamlLayout layout;

    @Override
    public Optional<SourceMark> sourceMark() {
        return Optional.ofNullable(layout).map(YamlLayout::mark);
    }

    public YamlLayout layout() { return layout; }
    public void setLayout(YamlLayout layout) { this.layout = layout; }

    public void inheritPresentation(IConfigNode original) {
        if (original instanceof BaseConfigNode base) layout = base.layout;
        if (!original.getComments().isEmpty() || layout != null) setComments(original.getComments());
    }

    @Override
    public List<String> getComments() {
        return comments;
    }

    @Override
    public void setComments(List<String> comments) {
        this.comments = comments != null ? new ArrayList<>(comments) : new ArrayList<>();
    }
}