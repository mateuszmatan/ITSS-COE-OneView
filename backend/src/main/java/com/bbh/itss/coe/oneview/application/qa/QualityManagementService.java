package com.bbh.itss.coe.oneview.application.qa;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityManagementUseCase;
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort;
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment;
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;

import java.util.List;

@UseCase
public class QualityManagementService implements QualityManagementUseCase {

    private final QualityRepositoryPort repository;
    private final QualityDirectory directory;

    public QualityManagementService(QualityRepositoryPort repository, ProductRepositoryPort products,
                                    DepartmentRepositoryPort departments) {
        this.repository = repository;
        this.directory = new QualityDirectory(repository, products, departments);
    }

    @Override
    @ReadOnly
    public QualityDefaults defaults() {
        return directory.defaults();
    }

    @Override
    public QualityDefaults changeDefaults(Long version, QualityTargets targets) {
        return repository.saveDefaults(defaults().change(version, targets));
    }

    @Override
    @ReadOnly
    public List<QualityApplicationView> applications() {
        return directory.applications();
    }

    @Override
    @ReadOnly
    public QualityApplicationView application(long productId) {
        return directory.application(productId);
    }

    @Override
    public QualityApplicationView change(long productId, Long version, QualityProfile changed) {
        ProductSummary product = directory.product(productId);
        QualityProfile saved = repository.saveProfile(directory.profile(productId).change(version, changed));
        return directory.application(product, saved);
    }

    @Override
    @ReadOnly
    public List<QualityBusinessServiceView> businessServices() {
        return directory.businessServices();
    }

    @Override
    @ReadOnly
    public QualityBusinessServiceView businessService(long departmentId) {
        return directory.businessService(departmentId);
    }

    @Override
    public QualityBusinessServiceView changeBusinessService(long departmentId, Long version, String lineOfBusiness) {
        QualityBusinessServiceView current = directory.businessService(departmentId);
        QualityDepartment saved = repository.saveDepartment(
                new QualityDepartment(departmentId, current.lineOfBusiness(), current.version())
                        .change(version, lineOfBusiness));
        return new QualityBusinessServiceView(departmentId, current.name(), saved.lineOfBusiness(),
                current.applicationCount(), saved.version());
    }

    @Override
    @ReadOnly
    public QualityGrafana grafana() {
        return repository.loadGrafana().orElse(QualityGrafana.NONE);
    }

    @Override
    public QualityGrafana changeGrafana(Long version, String dashboardUrl, String variable,
                                        List<QualityPanelMapping> panels) {
        return repository.saveGrafana(grafana().change(version, dashboardUrl, variable, panels));
    }
}
