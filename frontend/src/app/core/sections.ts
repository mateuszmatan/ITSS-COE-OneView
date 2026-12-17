import { AdminArea, OneViewArea, OneViewSection, OneViewTab } from '@common/core/sections';

export const PIPELINES: OneViewSection = {
  path: '/pipelines',
  label: 'Pipelines',
  heading: 'DevSecOps Pipelines',
  description:
    'Every automated build, test and security pipeline of the business service or application chosen above. Open one to see its key, its Jenkinsfile and its latest runs.',
};

export const SELF_SERVICE: OneViewSection = {
  path: '/self-service',
  label: 'Self-service',
  heading: 'DevSecOps Self-service',
  description:
    'Set up the DevSecOps pipelines of your product, or change them, in five guided steps: OneView fills the settings of a service from its repository and can create the Jenkins jobs for you. No DevSecOps knowledge needed.',
};

export const MONITORING: OneViewSection = {
  path: '/monitoring',
  label: 'Pipeline Monitoring',
  heading: 'DevSecOps Pipeline Monitoring',
  description:
    'How the pipelines of every product are doing: whether their latest runs passed, and how often and how safely changes reach production.',
};

export const SAMM_MATURITY: OneViewSection = {
  path: '/samm',
  label: 'OWASP SAMM',
  heading: 'DevSecOps OWASP SAMM',
  description:
    'Software Assurance Maturity Model (OWASP SAMM v2.0) across BBH applications and business services. Continuous security posture scoring derived from pipeline health and verification gates.',
};

export const ACTION_HISTORY: OneViewSection = {
  path: '/history',
  label: 'Action history',
  heading: 'OneView Action History',
  description:
    'History and audit log of all operations in OneView, in every area: who, when, what was done and the result.',
};

export const ADMIN: OneViewSection = {
  path: '/admin',
  label: 'Admin',
  heading: 'OneView Admin',
  description:
    'Set up OneView for everyone: business services and their applications, what a new DevSecOps service gets and the settings every pipeline shares, the applications and quality targets of QM Metrics and the teams and assessments of Agile COE.',
};

export const SECTIONS: readonly OneViewSection[] = [
  PIPELINES,
  SELF_SERVICE,
  MONITORING,
  SAMM_MATURITY,
];

export const TOOLS: readonly OneViewSection[] = [ACTION_HISTORY, ADMIN];

export interface AreaSection extends OneViewSection {
  subtitle: string;
}

export const QA_METRICS: AreaSection = {
  path: '/qa',
  label: 'QM Metrics',
  heading: 'QM Metrics',
  subtitle: 'Quality Management Overview',
  description:
    'Testing and quality in one place: test executions, test automation, manual testing, defects and the manual hours saved by automation, for all business services, one business service or one application, with the charts of Grafana.',
};

export const AGILE_MATURITY: AreaSection = {
  path: '/agile',
  label: 'Agile COE',
  heading: 'Agile COE',
  subtitle: 'Agile Maturity Overview',
  description:
    'The agile maturity of every team: its maturity assessments, how far they are and what they show, for all of BBH, one department or one product.',
};

export const LANDING: OneViewSection = {
  path: '/',
  label: 'Main Landing Page',
  heading: 'ITSS COE OneView',
  description:
    'One view of the ITSS COE tools at BBH. Choose where you want to go: DevSecOps, QM Metrics or Agile COE.',
};

export const DEVSECOPS: OneViewArea = {
  key: 'devsecops',
  label: 'DevSecOps',
  path: MONITORING.path,
  description:
    'The automated build, test and security pipelines of every product: set them up in Self-service, follow their runs in Pipeline Monitoring and see the OWASP SAMM maturity of every business service.',
  sections: SECTIONS,
};
export const QA: OneViewArea = {
  key: 'qa',
  label: QA_METRICS.label,
  path: QA_METRICS.path,
  description: QA_METRICS.description,
  sections: [QA_METRICS],
};
export const AGILE: OneViewArea = {
  key: 'agile',
  label: AGILE_MATURITY.label,
  path: AGILE_MATURITY.path,
  description: AGILE_MATURITY.description,
  sections: [AGILE_MATURITY],
};

export const AREAS: readonly OneViewArea[] = [DEVSECOPS, QA, AGILE];

export const ADMIN_DEPARTMENTS: OneViewTab = {
  path: '/admin/departments',
  label: 'Business Services',
  group: 'Catalog',
};
export const ADMIN_PRODUCTS: OneViewTab = {
  path: '/admin/products',
  label: 'Products',
  group: 'Catalog',
};
export const ADMIN_TEMPLATE: OneViewTab = {
  path: '/admin/template',
  label: 'Service template',
  group: DEVSECOPS.label,
};
export const ADMIN_SETTINGS: OneViewTab = {
  path: '/admin/settings',
  label: 'Library defaults',
  group: DEVSECOPS.label,
};
export const ADMIN_BITBUCKET: OneViewTab = {
  path: '/admin/bitbucket',
  label: 'Bitbucket automation',
  group: DEVSECOPS.label,
};
export const ADMIN_JENKINS: OneViewTab = {
  path: '/admin/jenkins',
  label: 'Jenkins automation',
  group: DEVSECOPS.label,
};
export const ADMIN_QA: OneViewTab = {
  path: '/admin/qa',
  label: 'Applications and targets',
  group: QA.label,
};
export const ADMIN_QA_APPLICATIONS: OneViewTab = {
  ...ADMIN_QA,
  path: `${ADMIN_QA.path}/applications`,
};
export const ADMIN_QA_BUSINESS_SERVICES: OneViewTab = {
  path: `${ADMIN_QA.path}/business-services`,
  label: 'Business services',
  group: QA.label,
};
export const ADMIN_QA_GRAFANA: OneViewTab = {
  path: `${ADMIN_QA.path}/grafana`,
  label: 'Grafana panels',
  group: QA.label,
};
export const ADMIN_AGILE: OneViewTab = {
  path: '/admin/agile',
  label: 'Teams',
  group: AGILE.label,
};
export const ADMIN_AGILE_TEAMS: OneViewTab = {
  ...ADMIN_AGILE,
  path: `${ADMIN_AGILE.path}/teams`,
};
export const ADMIN_AGILE_DEPARTMENTS: OneViewTab = {
  path: `${ADMIN_AGILE.path}/departments`,
  label: 'Departments',
  group: AGILE.label,
};
export const ADMIN_AGILE_QUESTIONNAIRE: OneViewTab = {
  path: `${ADMIN_AGILE.path}/questionnaire`,
  label: 'Questionnaire',
  group: AGILE.label,
};
export const ADMIN_AGILE_ROLES: OneViewTab = {
  path: `${ADMIN_AGILE.path}/roles`,
  label: 'Roles and permissions',
  group: AGILE.label,
};
export const ADMIN_AGILE_SETTINGS: OneViewTab = {
  path: `${ADMIN_AGILE.path}/settings`,
  label: 'Settings',
  group: AGILE.label,
};

export const ONEVIEW_ADMIN: AdminArea = {
  section: ADMIN,
  tabs: [
    ADMIN_DEPARTMENTS,
    ADMIN_PRODUCTS,
    ADMIN_TEMPLATE,
    ADMIN_SETTINGS,
    ADMIN_BITBUCKET,
    ADMIN_JENKINS,
    ADMIN_QA_APPLICATIONS,
    ADMIN_QA_BUSINESS_SERVICES,
    ADMIN_QA_GRAFANA,
    ADMIN_AGILE_TEAMS,
    ADMIN_AGILE_DEPARTMENTS,
    ADMIN_AGILE_QUESTIONNAIRE,
    ADMIN_AGILE_ROLES,
    ADMIN_AGILE_SETTINGS,
  ],
};

export function adminProduct(id: number | string, ...rest: string[]): (string | number)[] {
  return [ADMIN_PRODUCTS.path, id, ...rest];
}

export function pipelinePage(id: number | string): (string | number)[] {
  return [PIPELINES.path, id];
}

export function monitoringProduct(id: number | string): (string | number)[] {
  return [`${MONITORING.path}/products`, id];
}

export function monitoringPipeline(id: number | string): (string | number)[] {
  return [`${MONITORING.path}/pipelines`, id];
}

export function sammPage(): (string | number)[] {
  return [SAMM_MATURITY.path];
}
