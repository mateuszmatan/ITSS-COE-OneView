package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.user.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static org.apache.commons.lang3.StringUtils.trimToNull;

@Component
@RequiredArgsConstructor
class AgileViewer {

    static final String VIEW_AS = "X-OneView-View-As";

    private final CurrentUserProvider users;
    private final HttpServletRequest request;

    Viewer current() {
        String viewingAs = viewingAs();
        return viewingAs == null ? actual() : new Viewer(viewingAs, viewingAs, false);
    }

    Viewer actual() {
        UserProfile user = users.getCurrentUser();
        return new Viewer(user.email(), user.displayName(), user.admin());
    }

    String viewingAs() {
        return users.getCurrentUser().admin() ? trimToNull(request.getHeader(VIEW_AS)) : null;
    }
}
