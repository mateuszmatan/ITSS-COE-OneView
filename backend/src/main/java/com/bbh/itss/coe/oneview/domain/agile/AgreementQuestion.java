package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgreementQuestion {

    TEAM_RESULTS("I'd like to see the results of assessment for my team"),
    ORGANIZATION_RESULTS("I'd like to see the results of assessment for the whole organization"),
    SHARE_DETAILS("I'd like to share more details about my team's way of working");

    private final String text;
}
