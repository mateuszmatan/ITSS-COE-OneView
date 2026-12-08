package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.settings.port.in.ManageGlobalSettingsUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequiredArgsConstructor
public class ServiceConfigImportController {

    private final ManageGlobalSettingsUseCase settings;
    private final JsonMapper json;

    @PostMapping("/api/service-configs/import")
    public ConfigImportResponse importConfig(@Valid @RequestBody ConfigImportRequest request) {
        return new ServiceConfigReader(settings.current().values(), json)
                .read(ConfigFileParser.parse(request.content(), json), request.serviceName());
    }
}
