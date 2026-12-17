package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;

import java.util.List;
import java.util.Optional;

public interface AgileRepositoryPort {

    Optional<AgileSettings> loadSettings();

    AgileSettings saveSettings(AgileSettings settings);

    List<AgileDepartment> findDepartments();

    Optional<AgileDepartment> loadDepartment(long departmentId);

    AgileDepartment saveDepartment(AgileDepartment department);

    List<AgileProfile> findProfiles();

    Optional<AgileProfile> loadProfile(long productId);

    AgileProfile saveProfile(AgileProfile profile);
}
