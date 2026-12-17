package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.MetricsCataloguePort;
import com.bbh.itss.coe.oneview.domain.agile.MetricsCatalogue;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

@Component
class MetricsCatalogueAdapter implements MetricsCataloguePort {

    static final String RESOURCE = "agile/metrics-catalogue.json";

    private final byte[] content;
    private final MetricsCatalogue catalogue;

    MetricsCatalogueAdapter() {
        this(read(RESOURCE));
    }

    MetricsCatalogueAdapter(byte[] content) {
        this.content = content.clone();
        this.catalogue = parse(JsonMapper.builder().build().readTree(content));
    }

    @Override
    public MetricsCatalogue catalogue() {
        return catalogue;
    }

    @Override
    public byte[] content() {
        return content.clone();
    }

    static MetricsCatalogue parse(JsonNode root) {
        List<MetricsCatalogue.Perspective> perspectives = new ArrayList<>();
        root.path("perspectives").forEach(node -> perspectives.add(new MetricsCatalogue.Perspective(
                node.path("key").asString(), node.path("name").asString(node.path("key").asString()))));
        List<MetricsCatalogue.Entry> metrics = new ArrayList<>();
        root.path("metrics").forEach(node -> {
            String code = node.path("code").asString();
            List<String> keys = new ArrayList<>();
            node.path("perspectives").forEach(key -> keys.add(key.asString()));
            metrics.add(new MetricsCatalogue.Entry(code, node.path("title").asString(code), keys));
        });
        return new MetricsCatalogue(root.path("source").asString(null), perspectives, metrics);
    }

    private static byte[] read(String resource) {
        try (InputStream input = MetricsCatalogueAdapter.class.getClassLoader().getResourceAsStream(resource)) {
            if (input == null) {
                throw new IllegalStateException("The metrics catalogue " + resource + " is missing.");
            }
            return input.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
