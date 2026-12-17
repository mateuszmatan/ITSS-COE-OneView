package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.IntStream;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.util.Comparator.comparingInt;
import static java.util.stream.Collectors.toMap;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record MetricsCatalogue(String source, List<Perspective> perspectives, List<Entry> metrics) {

    public MetricsCatalogue {
        perspectives = List.copyOf(emptyIfNull(perspectives));
        metrics = List.copyOf(emptyIfNull(metrics));
    }

    public Optional<Entry> find(String code) {
        return metrics.stream().filter(metric -> metric.code().equals(code)).findFirst();
    }

    public Entry require(String code) {
        return find(code).orElseThrow(() -> notFound("Metric", code));
    }

    public String title(String code) {
        return find(code).map(Entry::title).orElse(code);
    }

    public List<String> perspectiveNames(String code) {
        Map<String, String> names = perspectives.stream().collect(toMap(Perspective::key, Perspective::name));
        return find(code).map(Entry::perspectives).orElse(List.of()).stream()
                .map(key -> names.getOrDefault(key, key)).toList();
    }

    public int position(String code) {
        return IntStream.range(0, metrics.size()).filter(index -> metrics.get(index).code().equals(code))
                .findFirst().orElse(metrics.size());
    }

    public List<MetricPerspective> perspectiveCounts() {
        return perspectives.stream()
                .map(perspective -> new MetricPerspective(perspective.name(), (int) metrics.stream()
                        .filter(metric -> metric.perspectives().contains(perspective.key())).count()))
                .toList();
    }

    public <T> Comparator<T> order(Function<T, String> code) {
        return comparingInt((T item) -> position(code.apply(item))).thenComparing(code);
    }

    public MetricsSummary summary(Collection<MetricUse> uses) {
        return new MetricsSummary(perspectiveCounts(), uses.stream()
                .sorted(order(MetricUse::metricCode))
                .map(use -> use.implemented(this))
                .toList());
    }

    public record Perspective(String key, String name) {
    }

    public record Entry(String code, String title, List<String> perspectives) {

        public Entry {
            perspectives = List.copyOf(emptyIfNull(perspectives));
        }
    }
}
