package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileRolesView;
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentCommand;
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentView;
import com.bbh.itss.coe.oneview.domain.agile.AgileRole;
import com.bbh.itss.coe.oneview.domain.agile.PermissionCell;
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry;
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileAccessController {

    private static final String ROLE = "AGILE_ROLE";

    private final AgileAccessUseCase access;
    private final AgileViewer viewers;
    private final ActionRecorder actions;

    @GetMapping("/access")
    public AccessResponse access() {
        return AccessResponse.of(access.access(viewers.current()), viewers.viewingAs(),
                access.people(viewers.actual()));
    }

    @GetMapping("/roles")
    public RolesResponse roles() {
        return RolesResponse.of(access.roles(viewers.current()));
    }

    @PostMapping("/roles/assignments")
    @ResponseStatus(CREATED)
    public AssignmentResponse assign(@RequestBody AssignmentRequest request) {
        Viewer viewer = viewers.current();
        return AssignmentResponse.of(actions.record(
                ActionRecord.of("CREATE_AGILE_ROLE", ROLE, request.email(), request.departmentId())
                        .withProductId(request.productId()),
                () -> access.assign(viewer, request.command()),
                (action, saved) -> action.withResourceName(saved.assignment().email())
                        .done("Is " + saved.description() + " in Agile COE")));
    }

    @PutMapping("/roles/assignments/{id}")
    public AssignmentResponse changeAssignment(@PathVariable long id, @RequestBody AssignmentRequest request) {
        Viewer viewer = viewers.current();
        RoleAssignmentView current = access.assignment(viewer, id);
        return AssignmentResponse.of(actions.record(record("UPDATE_AGILE_ROLE", current),
                () -> access.changeAssignment(viewer, id, request.version(), request.command()),
                (action, saved) -> action.withResourceName(saved.assignment().email())
                        .withDepartmentId(saved.assignment().departmentId())
                        .withProductId(saved.assignment().productId())
                        .done("Was " + current.description() + ", is " + saved.description() + " in Agile COE")));
    }

    @DeleteMapping("/roles/assignments/{id}")
    @ResponseStatus(NO_CONTENT)
    public void removeAssignment(@PathVariable long id) {
        Viewer viewer = viewers.current();
        RoleAssignmentView current = access.assignment(viewer, id);
        actions.record(record("DELETE_AGILE_ROLE", current), () -> access.removeAssignment(viewer, id),
                "Is no longer " + current.description() + " in Agile COE");
    }

    @PutMapping("/roles/matrix")
    public RolesResponse changeMatrix(@RequestBody MatrixRequest request) {
        Viewer viewer = viewers.current();
        return actions.record(ActionRecord.of("UPDATE_AGILE_PERMISSIONS", "AGILE_PERMISSIONS",
                        "Agile COE permissions", null),
                () -> RolesResponse.of(access.changeMatrix(viewer, request.entries())),
                (action, saved) -> action.done("Saved the permissions of the roles of Agile COE: "
                        + changed(saved) + " differ from the default"));
    }

    private static long changed(RolesResponse roles) {
        return roles.matrix().stream().filter(cell -> cell.allowed() != cell.byDefault()).count();
    }

    private static ActionRecord record(String actionType, RoleAssignmentView view) {
        return ActionRecord.of(actionType, ROLE, view.assignment().email(), view.assignment().departmentId())
                .withProductId(view.assignment().productId());
    }

    public record UserResponse(String email, String displayName) {
    }

    public record RoleResponse(AgileRole role, String pillar, Long departmentId, String departmentName,
                               Long productId, String productName, boolean departmentDashboard) {

        static RoleResponse of(RoleAssignmentView view, boolean departmentDashboard) {
            RoleAssignment assignment = view.assignment();
            return new RoleResponse(assignment.role(), assignment.pillar(), assignment.departmentId(),
                    view.departmentName(), assignment.productId(), view.productName(), departmentDashboard);
        }
    }

    public record AccessResponse(UserResponse user, String viewingAs, boolean administrator, List<RoleResponse> roles,
                                 boolean executive, boolean configure, List<String> people) {

        static AccessResponse of(AgileAccessView view, String viewingAs, List<String> people) {
            return new AccessResponse(new UserResponse(view.viewer().email(), view.viewer().displayName()), viewingAs,
                    view.administrator(),
                    view.roles().stream().map(role -> RoleResponse.of(role, view.opensDepartments(role))).toList(),
                    view.executive(),
                    view.configure(), people);
        }
    }

    public record AssignmentRequest(String email, AgileRole role, String pillar, Long departmentId, Long productId,
                                    Long version) {

        RoleAssignmentCommand command() {
            return new RoleAssignmentCommand(email, role, pillar, departmentId, productId);
        }
    }

    public record AssignmentResponse(long id, String email, AgileRole role, String pillar, Long departmentId,
                                     String departmentName, Long productId, String productName, long version) {

        static AssignmentResponse of(RoleAssignmentView view) {
            RoleAssignment assignment = view.assignment();
            return new AssignmentResponse(assignment.id(), assignment.email(), assignment.role(), assignment.pillar(),
                    assignment.departmentId(), view.departmentName(), assignment.productId(), view.productName(),
                    assignment.version());
        }
    }

    public record MatrixRequest(List<PermissionEntry> entries) {
    }

    public record RolesResponse(List<AssignmentResponse> assignments, List<PermissionCell> matrix) {

        static RolesResponse of(AgileRolesView view) {
            return new RolesResponse(view.assignments().stream().map(AssignmentResponse::of).toList(), view.matrix());
        }
    }
}
