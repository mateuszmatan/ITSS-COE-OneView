package com.bbh.itss.coe.oneview.application.pipeline.port.in;

import com.bbh.itss.coe.oneview.domain.catalog.Product;
import com.bbh.itss.coe.oneview.domain.pipeline.PipelineSettings;
import com.bbh.itss.coe.oneview.domain.pipeline.PipelineType;

import java.util.List;

public interface PipelinesUseCase {

    List<ServicePipelinesView> listForProduct(long productId);

    PipelineView get(long id);

    Product productOfService(long serviceId);

    PipelineView create(long serviceId, PipelineType type, PipelineSettings settings);

    List<PipelineView> createMissing(long productId, List<Long> serviceIds, PipelineType type,
                                     List<String> agentLabels);

    void requireRunnablePipelines(Product product);

    PipelineView update(long id, Long version, PipelineType type, PipelineSettings settings);

    void delete(long id);

    PipelineView issueKey(long pipelineId);

    PipelineView revokeKey(long pipelineId, String reason);

    long authorizeKey(String keyValue);
}
