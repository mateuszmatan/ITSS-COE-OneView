package com.bbh.itss.coe.oneview.domain.jenkins;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum JobKind {
    PIPELINE("Pipeline"),
    MULTIBRANCH("Multibranch Pipeline");

    private final String label;
}
