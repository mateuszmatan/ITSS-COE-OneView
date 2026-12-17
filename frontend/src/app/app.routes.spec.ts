import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Route, Router, Routes, provideRouter } from '@angular/router';
import { AdminPage, adminParts } from '@common/admin/admin-page';
import { routes } from './app.routes';
import { ONEVIEW_ADMIN } from './core/sections';
import { PipelineDepartments } from './departments/pipeline-departments';
import { MonitoringOverview } from './monitoring/monitoring-overview';
import { PipelineMonitoringPage } from './monitoring/pipeline-monitoring';
import { ProductMonitoringPage } from './monitoring/product-monitoring';
import { PipelineList } from './pipelines/pipeline-list';
import { PipelinePage } from './pipelines/pipeline-page';
import { ProductDetail } from './products/product-detail';
import { ProductEditor } from './products/product-editor';
import { ProductList } from './products/product-list';
import { SelfService } from './self-service/self-service';
import { ActionHistoryPage } from './history/action-history';
import { GlobalSettingsPage } from './settings/global-settings';
import { BitbucketAutomationPage } from './settings/bitbucket-automation-page';
import { JenkinsAutomationPage } from './settings/jenkins-automation-page';
import { ServiceTemplatePage } from './settings/service-template-page';
import { SammOverviewPage } from './samm/samm-overview';
import { QaOverviewPage } from './qa/qa-overview';
import { AgileOverviewPage } from './agile/agile-overview';
import { AgileQuestionnairePage } from './agile/questionnaire-page';
import { AgileAdminDepartments } from './agile/agile-admin-departments';
import { AgileAdminQuestionnaire } from './agile/agile-admin-questionnaire';
import { AgileAdminRoles } from './agile/agile-admin-roles';
import { AgileAdminSettings } from './agile/agile-admin-settings';
import { AgileAdminTeams } from './agile/agile-admin-teams';
import { QaAdmin } from './qa/qa-admin';
import { QaAdminBusinessServices } from './qa/qa-admin-business-services';
import { QaAdminGrafana } from './qa/qa-admin-grafana';
import { LandingPage } from './landing/landing-page';

@Component({ template: '' })
class Blank {}

const stubbed = (list: Routes): Routes =>
  list.map(({ loadComponent, canDeactivate, children, ...route }) => ({
    ...route,
    ...(loadComponent ? { component: Blank } : {}),
    ...(children ? { children: stubbed(children) } : {}),
  }));

describe('routes', () => {
  const flattened = (list: Routes, parent = ''): [string, Route][] =>
    list.flatMap((route) => {
      const path = [parent, route.path].filter(Boolean).join('/');
      return [[path, route] as [string, Route], ...flattened(route.children ?? [], path)];
    });

  it('loads the page of every section lazily', async () => {
    const pages = await Promise.all(
      flattened(routes)
        .filter(([, route]) => route.loadComponent)
        .map(async ([path, route]) => [path, await route.loadComponent!()]),
    );

    expect(Object.fromEntries(pages)).toEqual({
      '': LandingPage,
      pipelines: PipelineList,
      'pipelines/:id': PipelinePage,
      'self-service': SelfService,
      monitoring: MonitoringOverview,
      'monitoring/products/:id': ProductMonitoringPage,
      'monitoring/pipelines/:id': PipelineMonitoringPage,
      samm: SammOverviewPage,
      qa: QaOverviewPage,
      agile: AgileOverviewPage,
      'agile/questionnaire': AgileQuestionnairePage,
      'agile/questionnaire/:token': AgileQuestionnairePage,
      history: ActionHistoryPage,
      'admin/products/new': ProductEditor,
      'admin/products/:id': ProductDetail,
      'admin/products/:id/edit': ProductEditor,
      admin: AdminPage,
      'admin/departments': PipelineDepartments,
      'admin/products': ProductList,
      'admin/template': ServiceTemplatePage,
      'admin/settings': GlobalSettingsPage,
      'admin/bitbucket': BitbucketAutomationPage,
      'admin/jenkins': JenkinsAutomationPage,
      'admin/qa/applications': QaAdmin,
      'admin/qa/business-services': QaAdminBusinessServices,
      'admin/qa/grafana': QaAdminGrafana,
      'admin/agile/teams': AgileAdminTeams,
      'admin/agile/departments': AgileAdminDepartments,
      'admin/agile/questionnaire': AgileAdminQuestionnaire,
      'admin/agile/roles': AgileAdminRoles,
      'admin/agile/settings': AgileAdminSettings,
    });
  });

  it('opens the questionnaire with and without a personal link, without the business service bar', () => {
    const questionnaire = flattened(routes).filter(([path]) =>
      path.startsWith('agile/questionnaire'),
    );

    expect(
      questionnaire.map(([path, route]) => [path, route.title, route.data?.['context']]),
    ).toEqual([
      ['agile/questionnaire', 'Questionnaire · Agile COE', undefined],
      ['agile/questionnaire/:token', 'Questionnaire · Agile COE', undefined],
    ]);
  });

  it('gives the admin area its tabs', () => {
    expect(routes.find((route) => route.path === 'admin')?.data).toEqual({ area: ONEVIEW_ADMIN });
  });

  it('has three pages in the QM Metrics part of the admin area, each with a route and a title of its own', () => {
    const part = adminParts(ONEVIEW_ADMIN.tabs).find((entry) => entry.label === 'QM Metrics')!;
    const titles = new Map(flattened(routes).map(([path, route]) => [`/${path}`, route.title]));

    expect(part.path).toBe('/admin/qa/applications');
    expect(part.tabs.map((tab) => [tab.label, tab.path, titles.get(tab.path)])).toEqual([
      [
        'Applications and targets',
        '/admin/qa/applications',
        'Applications and targets · QM Metrics · OneView Admin',
      ],
      [
        'Business services',
        '/admin/qa/business-services',
        'Business services · QM Metrics · OneView Admin',
      ],
      ['Grafana panels', '/admin/qa/grafana', 'Grafana panels · QM Metrics · OneView Admin'],
    ]);
  });

  it('has five pages in the Agile COE part of the admin area, each with a route and a title of its own', () => {
    const part = adminParts(ONEVIEW_ADMIN.tabs).find((entry) => entry.label === 'Agile COE')!;
    const titles = new Map(flattened(routes).map(([path, route]) => [`/${path}`, route.title]));

    expect(part.path).toBe('/admin/agile/teams');
    expect(part.tabs.map((tab) => [tab.label, tab.path, titles.get(tab.path)])).toEqual([
      ['Teams', '/admin/agile/teams', 'Teams · Agile COE · OneView Admin'],
      ['Departments', '/admin/agile/departments', 'Departments · Agile COE · OneView Admin'],
      ['Questionnaire', '/admin/agile/questionnaire', 'Questionnaire · Agile COE · OneView Admin'],
      [
        'Roles and permissions',
        '/admin/agile/roles',
        'Roles and permissions · Agile COE · OneView Admin',
      ],
      ['Settings', '/admin/agile/settings', 'Settings · Agile COE · OneView Admin'],
    ]);
  });

  it('has a route for every tab of the admin area', () => {
    const pages = new Set(
      flattened(routes)
        .filter(([, route]) => route.loadComponent)
        .map(([path]) => `/${path}`),
    );

    expect(ONEVIEW_ADMIN.tabs.filter((tab) => !pages.has(tab.path))).toEqual([]);
  });

  it('shows the business service and application bar above the pages that sum up applications', () => {
    expect(
      flattened(routes)
        .filter(([, route]) => route.data?.['context'] === true)
        .map(([path]) => path),
    ).toEqual([
      '',
      'pipelines',
      'monitoring',
      'samm',
      'qa',
      'agile',
      'history',
      'admin/products',
      'admin/qa/applications',
      'admin/agile/teams',
    ]);
  });

  it('guards the editors against leaving with unsaved changes', () => {
    expect(
      flattened(routes)
        .filter(([, route]) => route.canDeactivate)
        .map(([path]) => path),
    ).toEqual([
      'self-service',
      'admin/products/new',
      'admin/products/:id/edit',
      'admin/template',
      'admin/settings',
      'admin/bitbucket',
      'admin/jenkins',
      'admin/qa/applications',
      'admin/qa/grafana',
      'admin/agile/roles',
      'admin/agile/settings',
    ]);
  });

  it.each([
    ['/admin', '/admin/products'],
    ['/products', '/admin/products'],
    ['/products/new', '/admin/products/new'],
    ['/products/5/edit', '/admin/products/5/edit'],
    ['/settings', '/admin/settings'],
    ['/admin/qa', '/admin/qa/applications'],
    ['/admin/qa?range=30d', '/admin/qa/applications?range=30d'],
    ['/admin/agile', '/admin/agile/teams'],
    ['/evidence', '/'],
    ['/beadle/changes', '/'],
  ])('sends %s to %s', async (from, to) => {
    TestBed.configureTestingModule({ providers: [provideRouter(stubbed(routes))] });
    const router = TestBed.inject(Router);

    await router.navigateByUrl(from);

    expect(router.url).toBe(to);
  });
});
