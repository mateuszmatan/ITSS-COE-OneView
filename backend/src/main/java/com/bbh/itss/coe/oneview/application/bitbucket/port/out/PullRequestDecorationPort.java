package com.bbh.itss.coe.oneview.application.bitbucket.port.out;

import com.bbh.itss.coe.oneview.domain.bitbucket.PullRequestDecoration;

import java.util.List;

public interface PullRequestDecorationPort {

    PullRequestDecoration save(PullRequestDecoration decoration);

    List<PullRequestDecoration> findRecentByPipelineId(long pipelineId, int limit);
}
