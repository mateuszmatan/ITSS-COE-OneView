package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileConfigurationUseCase {

    AgileSettingsView settings(Viewer viewer);

    AgileSettingsView changeSettings(Viewer viewer, Long version, AgileSettings.Change changed);

    List<String> pillars();

    List<AgileDepartmentView> departments(Viewer viewer);

    AgileDepartmentView department(Viewer viewer, long departmentId);

    AgileDepartmentView changeDepartment(Viewer viewer, long departmentId, Long version, String pillar);

    List<AgileApplicationView> applications(Viewer viewer);

    AgileApplicationView application(Viewer viewer, long productId);

    AgileApplicationView changeProfile(Viewer viewer, long productId, Long version, AgileProfile changed);
}
