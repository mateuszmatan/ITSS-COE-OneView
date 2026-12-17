package com.bbh.itss.coe.oneview.adapter.out.sample;

import java.time.LocalDate;

record SampleDay(LocalDate date, long testCases, long automatedTestCases, long automatedExecutions,
                 long manualExecutions, long failed, long newDefects, long resolvedDefects, long openDefects) {

    long passed() {
        return automatedExecutions + manualExecutions - failed;
    }
}
