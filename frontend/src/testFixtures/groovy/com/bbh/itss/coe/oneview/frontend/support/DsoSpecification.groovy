package com.bbh.itss.coe.oneview.frontend.support

import com.microsoft.playwright.Locator

abstract class OvSpecification extends GuiSpecification {

    static final List<String> MENU = ['Pipelines', 'Self-service', 'Pipeline Monitoring', 'OWASP SAMM']

    static final List<String> AREAS = ['DevSecOps', 'QM Metric Tool', 'Agile Assessment & Adoption']

    static final List<String> TOOLS = ['Action history', 'Admin']

    static final List<String> SIDE_MENU = ['Main Landing Page'] + AREAS + TOOLS

    @Override
    StubApi newApi() {
        new OneViewStubApi()
    }

    Locator contextBar() {
        page.locator('ov-context-bar')
    }

    void chooseBusinessService(String name) {
        choose(contextBar(), 'Business service', name)
    }

    void chooseApplication(String name) {
        choose(contextBar(), 'Application', name)
    }
}
