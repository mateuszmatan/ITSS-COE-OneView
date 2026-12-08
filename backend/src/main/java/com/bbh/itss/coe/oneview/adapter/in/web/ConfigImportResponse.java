package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.domain.pipeline.PipelineType;
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem;

import java.util.List;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record ConfigImportResponse(List<ImportedService> services, ImportedPipeline pipeline, List<FieldProblem> notes) {

    public record ImportedService(String name, ServiceDto service, List<FieldProblem> notes) {
    }

    public record ImportedPipeline(PipelineType type, List<String> agentLabels) {

        public ImportedPipeline {
            agentLabels = List.copyOf(emptyIfNull(agentLabels));
        }
    }
}
