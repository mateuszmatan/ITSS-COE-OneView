import { counted } from '@common/shared/formatting';
import { QualityApplication, QualityBusinessService } from './qa-models';

export const NOT_MAPPED = 'Not mapped';
export const NOT_ASSIGNED = 'Not assigned';

export const APOLLO_ID = /^[A-Za-z0-9][A-Za-z0-9._:-]*$/;
export const APOLLO_ID_MAX = 100;
export const APOLLO_ID_ERROR =
  'Letters, digits and . _ : - only, starting with a letter or a digit';
export const APOLLO_ID_HINT =
  'The identifier shared with DevSecOps and Agile COE; a change here shows there too';
export const APOLLO_ID_HELP =
  'The ID of the application in Apollo, the application inventory of BBH. QM Metrics, DevSecOps and Agile COE know the application by it: it is stored once, with the product, so a change here shows in all three. Grafana receives it to show the charts of this application. No two applications may carry the same one.';

export const LINE_OF_BUSINESS_MAX = 200;

export const DASHBOARD_VARIABLE = /^[A-Za-z0-9_]+$/;
export const DASHBOARD_VARIABLE_MAX = 100;
export const DASHBOARD_VARIABLE_ERROR = 'Letters, digits and _ only';
export const DEFAULT_DASHBOARD_VARIABLE = 'apollo_id';
export const DASHBOARD_EXAMPLE = 'https://grafana.bbh.com/d/abc123/quality';

export function visibility(application: QualityApplication): string {
  return application.visible ? 'Visible' : 'Hidden';
}

export function applicationsSummary(applications: readonly QualityApplication[]): string {
  const taking = applications.filter((application) => application.enabled).length;
  const hidden = applications.filter((application) => !application.visible).length;
  const part = `${taking} of ${applications.length} ${applications.length === 1 ? 'application takes' : 'applications take'} part`;
  return hidden ? `${part}, ${hidden} hidden` : part;
}

export function savedText(saved: QualityApplication): string {
  if (!saved.enabled) {
    return `${saved.name} saved. It does not take part in QM Metrics.`;
  }
  return saved.visible
    ? `${saved.name} saved. It takes part in QM Metrics.`
    : `${saved.name} saved. It takes part in QM Metrics but is hidden, so no dashboard shows it.`;
}

export function linesOfBusiness(services: readonly QualityBusinessService[]): string[] {
  const used = services
    .map((service) => service.lineOfBusiness)
    .filter((lineOfBusiness): lineOfBusiness is string => !!lineOfBusiness);
  return [...new Set(used)].sort((a, b) => a.localeCompare(b, 'en', { sensitivity: 'base' }));
}

export function businessServicesSummary(services: readonly QualityBusinessService[]): string {
  const assigned = services.filter((service) => service.lineOfBusiness).length;
  return `${assigned} of ${counted(services.length, 'business service')} ${services.length === 1 ? 'has' : 'have'} a LOB`;
}

export function lineOfBusinessReach(service: QualityBusinessService): string {
  const count = service.applicationCount;
  if (count === 0) {
    return `${service.name} has no applications in the catalog yet. Every application added to it shows this line of business in QM Metrics.`;
  }
  return `${service.name} has ${counted(count, 'application')} in the catalog. ${count === 1 ? 'It shows' : 'Each of them shows'} this line of business in QM Metrics.`;
}

export function lineOfBusinessSavedText(saved: QualityBusinessService): string {
  return saved.lineOfBusiness
    ? `${saved.name} saved. It belongs to the line of business ${saved.lineOfBusiness} now.`
    : `${saved.name} saved. It belongs to no line of business now.`;
}

export function panelsSavedText(withPanel: number, charts: number): string {
  if (withPanel === 0) {
    return 'Grafana panels saved. No chart has a panel, so every chart shows a placeholder.';
  }
  return withPanel === charts
    ? `Grafana panels saved. All ${charts} charts have a panel.`
    : `Grafana panels saved. ${withPanel} of ${charts} charts have a panel; the other charts show a placeholder.`;
}

export function cutsPanel(address: string): boolean {
  const location = address.split(/[?#]/)[0];
  const root = location.indexOf('/', location.indexOf('://') + 3);
  return root >= 0 && location.indexOf('/d/', root) >= 0;
}

type PanelFateTone = 'success' | 'warning' | 'neutral';

export interface PanelFate {
  label: 'Embedded' | 'Placeholder' | 'Not decided';
  tone: PanelFateTone;
  text: string;
}

interface PanelDraft {
  panelId: number | null;
  dashboardUrl: string | null;
  problem: string | null;
}

interface DashboardDraft {
  url: string | null;
  valid: boolean;
}

const NO_SINGLE_PANEL = 'has no /d/ part, so Grafana cannot show a single panel of it';

export function panelFate(panel: PanelDraft, standard: DashboardDraft): PanelFate {
  if (panel.problem) {
    return undecided(panel.problem);
  }
  if (panel.panelId === null) {
    return {
      label: 'Placeholder',
      tone: 'neutral',
      text: 'No panel id: QM Metrics shows a labelled placeholder in place of this chart.',
    };
  }
  const own = `an application with a dashboard of its own shows panel ${panel.panelId} of that dashboard`;
  if (panel.dashboardUrl) {
    return cutsPanel(panel.dashboardUrl)
      ? embedded(`Panel ${panel.panelId} of the dashboard of this chart is shown in QM Metrics.`)
      : waiting(`The address of the dashboard of this chart ${NO_SINGLE_PANEL}.`);
  }
  if (!standard.valid) {
    return undecided('Correct the address of the default dashboard first.');
  }
  if (!standard.url) {
    return waiting(`No default dashboard is set. Only ${own}.`);
  }
  return cutsPanel(standard.url)
    ? embedded(
        `Panel ${panel.panelId} of the default dashboard is shown in QM Metrics; ${own} instead.`,
      )
    : waiting(`The address of the default dashboard ${NO_SINGLE_PANEL}. Only ${own}.`);
}

function embedded(text: string): PanelFate {
  return { label: 'Embedded', tone: 'success', text };
}

function waiting(text: string): PanelFate {
  return { label: 'Placeholder', tone: 'warning', text };
}

function undecided(text: string): PanelFate {
  return { label: 'Not decided', tone: 'neutral', text };
}
