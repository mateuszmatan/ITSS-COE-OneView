package com.bbh.itss.coe.oneview.application.bitbucket.port.in;

import com.bbh.itss.coe.oneview.domain.bitbucket.PrDecorationRequest;
import com.bbh.itss.coe.oneview.domain.bitbucket.PrDecorationResult;
import com.bbh.itss.coe.oneview.domain.bitbucket.PullRequestDecoration;

import java.util.List;

public interface PullRequestDecorationsUseCase {

    int RECENT = 20;

    int MOST_RECENT = 100;

    PrDecorationResult record(PrDecorationRequest request);

    List<PullRequestDecoration> recent(long pipelineId, int limit);
}
