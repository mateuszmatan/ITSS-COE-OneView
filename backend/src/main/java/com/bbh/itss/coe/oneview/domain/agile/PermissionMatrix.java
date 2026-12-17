package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_METRICS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_PARTICIPANTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_REPORT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REVIEW_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.SEND_REMINDERS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.START_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_EXECUTIVE_DASHBOARD;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_REPORTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.ADMIN;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_OWNER;
import static org.apache.commons.collections4.CollectionUtils.emptyIfNull;

@EqualsAndHashCode
@ToString
public final class PermissionMatrix {

    public static final String ADMIN_IS_FIXED = "the permissions of " + ADMIN.label() + " are fixed";
    public static final PermissionMatrix DEFAULT = new PermissionMatrix(defaults());

    private final Map<AgileRole, Set<AgilePermission>> granted;

    private PermissionMatrix(Map<AgileRole, Set<AgilePermission>> granted) {
        this.granted = granted;
    }

    public static PermissionMatrix of(Collection<PermissionEntry> overrides) {
        Map<AgileRole, Set<AgilePermission>> granted = defaults();
        overrides.stream().filter(entry -> entry.role() != ADMIN).forEach(entry -> apply(granted, entry));
        return new PermissionMatrix(granted);
    }

    public static boolean allowedByDefault(AgileRole role, AgilePermission permission) {
        return DEFAULT.allows(role, permission);
    }

    public boolean allows(AgileRole role, AgilePermission permission) {
        return granted.get(role).contains(permission);
    }

    public Set<AgilePermission> permissions(AgileRole role) {
        return Collections.unmodifiableSet(granted.get(role));
    }

    public List<PermissionCell> cells() {
        return Arrays.stream(AgileRole.values())
                .flatMap(role -> Arrays.stream(AgilePermission.values())
                        .map(permission -> new PermissionCell(role, permission, allows(role, permission),
                                allowedByDefault(role, permission))))
                .toList();
    }

    public List<PermissionEntry> overrides() {
        return cells().stream()
                .filter(cell -> cell.allowed() != cell.byDefault())
                .map(cell -> new PermissionEntry(cell.role(), cell.permission(), cell.allowed()))
                .toList();
    }

    public PermissionMatrix change(List<PermissionEntry> changes) {
        ValidationProblems problems = new ValidationProblems();
        Map<AgileRole, Set<AgilePermission>> next = copy(granted);
        Set<List<Object>> named = new HashSet<>();
        List<PermissionEntry> entries = new ArrayList<>(emptyIfNull(changes));
        for (int i = 0; i < entries.size(); i++) {
            PermissionEntry entry = entries.get(i);
            ValidationProblems at = problems.at("entries[" + i + "]");
            if (entry == null || entry.role() == null) {
                at.add("role", "choose the role");
            } else if (entry.role() == ADMIN) {
                at.add("role", ADMIN_IS_FIXED);
            } else if (entry.permission() == null) {
                at.add("permission", "choose the permission");
            } else if (entry.allowed() == null) {
                at.add("allowed", "say whether the role has the permission");
            } else if (!named.add(List.of(entry.role(), entry.permission()))) {
                at.add("permission", "is listed more than once for this role");
            } else {
                apply(next, entry);
            }
        }
        problems.throwIfAny();
        return new PermissionMatrix(next);
    }

    private static void apply(Map<AgileRole, Set<AgilePermission>> granted, PermissionEntry entry) {
        if (entry.allowed()) {
            granted.get(entry.role()).add(entry.permission());
        } else {
            granted.get(entry.role()).remove(entry.permission());
        }
    }

    private static Map<AgileRole, Set<AgilePermission>> copy(Map<AgileRole, Set<AgilePermission>> granted) {
        Map<AgileRole, Set<AgilePermission>> copy = new EnumMap<>(AgileRole.class);
        granted.forEach((role, permissions) -> copy.put(role, EnumSet.copyOf(permissions)));
        return copy;
    }

    private static Map<AgileRole, Set<AgilePermission>> defaults() {
        Map<AgileRole, Set<AgilePermission>> defaults = new EnumMap<>(AgileRole.class);
        defaults.put(ADMIN, EnumSet.allOf(AgilePermission.class));
        defaults.put(EXECUTIVE, EnumSet.of(VIEW_EXECUTIVE_DASHBOARD, VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT,
                VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT));
        defaults.put(DEPARTMENT_HEAD, EnumSet.of(VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS,
                REQUEST_ASSESSMENT));
        defaults.put(SYSTEM_OWNER, EnumSet.of(VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT,
                START_ASSESSMENT, MANAGE_PARTICIPANTS, SEND_REMINDERS, REQUEST_REPORT, MANAGE_METRICS));
        defaults.put(TEAM_OWNER, EnumSet.of(VIEW_PRODUCT, VIEW_RESULTS, SEND_REMINDERS, MANAGE_METRICS));
        defaults.put(TEAM_MEMBER, EnumSet.of(VIEW_PRODUCT));
        defaults.put(AGILE_COACH, EnumSet.of(VIEW_EXECUTIVE_DASHBOARD, VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT,
                VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT, SEND_REMINDERS, REVIEW_ASSESSMENT, MANAGE_METRICS));
        return defaults;
    }
}
