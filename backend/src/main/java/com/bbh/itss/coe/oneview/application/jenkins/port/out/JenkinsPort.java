package com.bbh.itss.coe.oneview.application.jenkins.port.out;

import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobAddress;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec;

public interface JenkinsPort {

    String whoAmI(String jenkinsUrl, GenericLogin login);

    boolean exists(JenkinsJobAddress job, GenericLogin login);

    void createJob(JenkinsJobAddress folder, JenkinsJobSpec job, GenericLogin login);
}
