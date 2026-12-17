package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.EmailAddress;
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry;
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix;
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.AuditedEntity.current;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

@Component
@RequiredArgsConstructor
class AgileAccessPersistenceAdapter implements AgileAccessRepositoryPort {

    private final AgileRoleAssignmentJpaRepository assignments;
    private final AgileRolePermissionJpaRepository permissions;

    @Override
    public List<RoleAssignment> findAssignments() {
        return assignments.findAll().stream().map(AgileRoleAssignmentEntity::toDomain).toList();
    }

    @Override
    public List<RoleAssignment> findAssignmentsOf(String email) {
        String address = EmailAddress.normalised(email);
        return address == null ? List.of() : assignments.findByEmailOrderById(address).stream()
                .map(AgileRoleAssignmentEntity::toDomain).toList();
    }

    @Override
    public Optional<RoleAssignment> loadAssignment(long id) {
        return assignments.findById(id).map(AgileRoleAssignmentEntity::toDomain);
    }

    @Override
    public RoleAssignment saveAssignment(RoleAssignment assignment) {
        AgileRoleAssignmentEntity entity = assignment.id() == null ? new AgileRoleAssignmentEntity()
                : current(assignments.findById(assignment.id()), assignment.version());
        entity.apply(assignment);
        return assignments.saveAndFlush(entity).toDomain();
    }

    @Override
    public void deleteAssignment(long id) {
        assignments.findById(id).ifPresent(assignments::delete);
    }

    @Override
    public PermissionMatrix loadMatrix() {
        return PermissionMatrix.of(permissions.findAll().stream().map(AgileRolePermissionEntity::toDomain).toList());
    }

    @Override
    public PermissionMatrix saveMatrix(PermissionMatrix matrix) {
        Map<AgileRolePermissionId, PermissionEntry> overrides = matrix.overrides().stream()
                .collect(toMap(AgileRolePermissionEntity::idOf, identity()));
        Map<AgileRolePermissionId, AgileRolePermissionEntity> stored = permissions.findAll().stream()
                .collect(toMap(AgileRolePermissionEntity::id, identity()));
        stored.forEach((id, entity) -> {
            if (!overrides.containsKey(id)) {
                permissions.delete(entity);
            }
        });
        overrides.forEach((id, entry) -> {
            AgileRolePermissionEntity entity = stored.get(id);
            if (entity == null) {
                permissions.save(AgileRolePermissionEntity.of(entry));
            } else {
                entity.allow(entry.allowed());
            }
        });
        permissions.flush();
        return loadMatrix();
    }
}
