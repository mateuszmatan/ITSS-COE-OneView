package com.bbh.itss.coe.oneview.domain.bitbucket;

import java.util.List;

public record PrDecorationRequest(
        String repositoryUrl,
        String pullRequestId,
        String credentialsId,
        String sourceBranch,
        String targetBranch,
        List<PrFinding> findings,
        String summary,
        String pipelineKey,
        String job,
        Long build,
        String branch,
        String commit,
        String service,
        String kind,
        String pullRequestUrl,
        String title,
        Boolean created,
        Integer lineComments,
        Integer generalComments,
        Boolean limited,
        Integer maxComments,
        Integer findingsTotal
) {
}
