package com.bbh.itss.coe.oneview.application.jenkins.port.in;

import com.bbh.itss.coe.oneview.application.automation.ConnectionCheck;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomation;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomationSettings;

public interface JenkinsAutomationUseCase {

    JenkinsAutomation current();

    JenkinsAutomation update(Long expectedVersion, JenkinsAutomationSettings settings);

    ConnectionCheck check(String jenkinsUrl);
}
