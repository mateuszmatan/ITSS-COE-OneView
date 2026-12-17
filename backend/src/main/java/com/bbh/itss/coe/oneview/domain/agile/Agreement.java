package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Agreement {

    YES("Yes"),
    NO("No"),
    NOT_SURE("Not sure");

    private final String label;
}
