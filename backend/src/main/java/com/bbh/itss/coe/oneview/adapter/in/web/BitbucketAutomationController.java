package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.automation.ConnectionCheck;
import com.bbh.itss.coe.oneview.application.bitbucket.port.in.BitbucketAutomationUseCase;
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

import static com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount.GENERIC_USER_MAX;
import static com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount.OIS_API_KEY_MAX;
import static com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount.OIS_HOST_MAX;
import static com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount.OIS_HOST_PATTERN;
import static com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount.OIS_HOST_RULE;
import static com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY;

/** The generic user with which OneView reads Bitbucket by itself. The OIS API key is never sent back. */
@RestController
@RequestMapping("/api/bitbucket-automation")
@RequiredArgsConstructor
public class BitbucketAutomationController {

    private final BitbucketAutomationUseCase automation;
    private final ActionRecorder actions;

    @GetMapping
    public SettingsDto get() {
        return SettingsDto.from(automation.current());
    }

    @PutMapping
    public SettingsDto update(@Valid @RequestBody SettingsDto request) {
        ActionRecord action = ActionRecord.of("UPDATE_BITBUCKET_AUTOMATION", "SETTINGS", "Bitbucket automation", null);
        return actions.record(action,
                () -> SettingsDto.from(automation.update(request.version(), request.toAccount())),
                "Updated the Bitbucket automation");
    }

    /** Fetches the secret from OIS and reads the repository with it; changes nothing. */
    @PostMapping("/check")
    public ConnectionCheck check(@Valid @RequestBody CheckRequest request) {
        return automation.check(request.repositoryUrl());
    }

    public record CheckRequest(@NotBlank @Size(max = 1000) String repositoryUrl) {
    }

    @JsonIgnoreProperties(value = {"updatedAt", "oisApiKeySet", "ready", "missing"}, allowGetters = true)
    public record SettingsDto(
            Long version,
            Instant updatedAt,
            @Size(max = GENERIC_USER_MAX) String genericUser,
            @Size(max = OIS_HOST_MAX) @Pattern(regexp = "^$|" + OIS_HOST_PATTERN, message = OIS_HOST_RULE)
            String oisHost,
            @JsonProperty(access = WRITE_ONLY) @Size(max = OIS_API_KEY_MAX) String oisApiKey,
            Boolean oisApiKeySet,
            Boolean ready,
            List<String> missing) {

        static SettingsDto from(BitbucketAutomation stored) {
            GenericUserAccount account = stored.account();
            return new SettingsDto(stored.version(), stored.updatedAt(), account.genericUser(), account.oisHost(),
                    null, account.oisApiKey() != null, account.ready(), account.missing());
        }

        GenericUserAccount toAccount() {
            return new GenericUserAccount(genericUser, oisHost, oisApiKey);
        }
    }
}
