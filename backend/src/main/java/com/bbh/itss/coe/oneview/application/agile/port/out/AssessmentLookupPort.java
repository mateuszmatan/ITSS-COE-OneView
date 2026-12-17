package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

public interface AssessmentLookupPort {

    Map<Long, AssessmentStatus> statusOfProducts(LocalDate today);

    Set<Long> participatedProducts(String email);
}
