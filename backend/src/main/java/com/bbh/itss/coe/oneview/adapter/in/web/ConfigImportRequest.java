package com.bbh.itss.coe.oneview.adapter.in.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import static com.bbh.itss.coe.oneview.adapter.in.web.ConfigFileParser.MAX_LENGTH;

public record ConfigImportRequest(
        @NotBlank @Size(max = MAX_LENGTH) String content,
        @Size(max = 100) String serviceName) {
}
