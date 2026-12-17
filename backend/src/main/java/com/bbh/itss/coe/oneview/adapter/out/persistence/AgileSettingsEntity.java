package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_SETTINGS")
@NoArgsConstructor(access = PROTECTED)
public class AgileSettingsEntity extends SingletonEntity {

    private int participationThreshold;
    private int validityMonths;
    private int reminderAfterDays;
    private int responseDays;
    private String coachEmail;
    private String portalUrl;
    private String invitationText;

    static AgileSettingsEntity create() {
        return new AgileSettingsEntity();
    }

    AgileSettings toDomain() {
        return new AgileSettings(participationThreshold, validityMonths, reminderAfterDays, responseDays, coachEmail,
                portalUrl, invitationText, version());
    }

    void apply(AgileSettings settings) {
        participationThreshold = settings.participationThreshold();
        validityMonths = settings.validityMonths();
        reminderAfterDays = settings.reminderAfterDays();
        responseDays = settings.responseDays();
        coachEmail = settings.coachEmail();
        portalUrl = settings.portalUrl();
        invitationText = settings.invitationText();
    }
}
