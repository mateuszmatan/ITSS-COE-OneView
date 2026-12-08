package com.bbh.itss.coe.oneview.application.catalog.port.in;

import com.bbh.itss.coe.oneview.domain.catalog.ProductDetails;
import com.bbh.itss.coe.oneview.domain.catalog.ServiceDraft;
import com.bbh.itss.coe.oneview.domain.pipeline.PipelineType;

import java.util.List;

import static com.bbh.itss.coe.oneview.domain.shared.Text.clean;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record ProductCommand(Long version, ProductDetails details, List<ServiceDraft> services,
                             PipelineType pipelineType, List<String> agentLabels) {

    public ProductCommand {
        services = List.copyOf(emptyIfNull(services));
        agentLabels = clean(agentLabels);
    }
}
