package com.bbh.itss.coe.oneview.application.qa.port.in;

public record QualityBusinessServiceView(long departmentId, String name, String lineOfBusiness, int applicationCount,
                                         Long version) {
}
