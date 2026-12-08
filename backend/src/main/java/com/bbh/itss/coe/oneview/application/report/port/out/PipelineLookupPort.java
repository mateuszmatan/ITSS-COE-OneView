package com.bbh.itss.coe.oneview.application.report.port.out;

import java.util.Optional;

import static org.apache.commons.lang3.StringUtils.trimToNull;

public interface PipelineLookupPort {

    Optional<Long> findPipelineIdByKey(String key);

    Optional<Long> findPipelineIdByJobName(String jobName);

    default Optional<Long> findPipelineOfRun(String key, String jobName) {
        String active = trimToNull(key);
        String job = trimToNull(jobName);
        Optional<Long> byKey = active == null ? Optional.empty() : findPipelineIdByKey(active);
        return byKey.isPresent() || job == null ? byKey : findPipelineIdByJobName(job);
    }
}
