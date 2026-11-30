package com.bbh.itss.coe.oneview.domain.jenkins;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The kinds of Jenkins job OneView creates. */
@Getter
@RequiredArgsConstructor
public enum JobKind {
    PIPELINE("Pipeline"),
    MULTIBRANCH("Multibranch Pipeline");

    private final String label;
}
