import {
  notInQuality,
  qualityApplication,
  qualityBusinessService,
  qualityBusinessServices,
} from '../testing/fixtures';
import {
  APOLLO_ID,
  DASHBOARD_VARIABLE,
  applicationsSummary,
  businessServicesSummary,
  cutsPanel,
  lineOfBusinessReach,
  lineOfBusinessSavedText,
  linesOfBusiness,
  panelFate,
  panelsSavedText,
  savedText,
  visibility,
} from './qa-admin-texts';

describe('QM administration texts', () => {
  it('says whether an application is visible and counts the hidden ones', () => {
    expect(visibility(qualityApplication())).toBe('Visible');
    expect(visibility(qualityApplication({ visible: false }))).toBe('Hidden');

    expect(applicationsSummary([qualityApplication(), notInQuality()])).toBe(
      '1 of 2 applications take part',
    );
    expect(applicationsSummary([qualityApplication()])).toBe('1 of 1 application takes part');
    expect(applicationsSummary([qualityApplication({ visible: false }), notInQuality()])).toBe(
      '1 of 2 applications take part, 1 hidden',
    );
    expect(applicationsSummary([])).toBe('0 of 0 applications take part');
  });

  it('says what a saved application does in QM Metrics', () => {
    expect(savedText(qualityApplication())).toBe('CertScanner saved. It takes part in QM Metrics.');
    expect(savedText(qualityApplication({ visible: false }))).toBe(
      'CertScanner saved. It takes part in QM Metrics but is hidden, so no dashboard shows it.',
    );
    expect(savedText(qualityApplication({ enabled: false, visible: false }))).toBe(
      'CertScanner saved. It does not take part in QM Metrics.',
    );
  });

  it('accepts the Apollo IDs and the variable names the portal accepts', () => {
    expect(['APM0012345', 'apl-1001', '7.a_b:c-d'].every((id) => APOLLO_ID.test(id))).toBe(true);
    expect(['-APL', 'APL 1', 'APL/1', ''].some((id) => APOLLO_ID.test(id))).toBe(false);
    expect(['apollo_id', 'App2'].every((name) => DASHBOARD_VARIABLE.test(name))).toBe(true);
    expect(['apollo-id', 'var id', ''].some((name) => DASHBOARD_VARIABLE.test(name))).toBe(false);
  });

  it('lists every line of business in use once, in alphabetical order', () => {
    expect(
      linesOfBusiness([
        qualityBusinessService({ lineOfBusiness: 'technology' }),
        qualityBusinessService({ lineOfBusiness: null }),
        qualityBusinessService({ lineOfBusiness: 'Investor Services' }),
        qualityBusinessService({ lineOfBusiness: 'technology' }),
        qualityBusinessService({ lineOfBusiness: 'Banking' }),
      ]),
    ).toEqual(['Banking', 'Investor Services', 'technology']);
    expect(linesOfBusiness([])).toEqual([]);
  });

  it('sums up the business services and says what a saved one belongs to', () => {
    expect(businessServicesSummary(qualityBusinessServices())).toBe(
      '2 of 3 business services have a LOB',
    );
    expect(businessServicesSummary([qualityBusinessService()])).toBe(
      '1 of 1 business service has a LOB',
    );
    expect(lineOfBusinessSavedText(qualityBusinessService())).toBe(
      'Corporate Technology saved. It belongs to the line of business Technology now.',
    );
    expect(lineOfBusinessSavedText(qualityBusinessService({ lineOfBusiness: null }))).toBe(
      'Corporate Technology saved. It belongs to no line of business now.',
    );
  });

  it('says which applications show the line of business of a business service', () => {
    expect(lineOfBusinessReach(qualityBusinessService({ applicationCount: 0 }))).toBe(
      'Corporate Technology has no applications in the catalog yet. Every application added to it shows this line of business in QM Metrics.',
    );
    expect(lineOfBusinessReach(qualityBusinessService({ applicationCount: 1 }))).toBe(
      'Corporate Technology has 1 application in the catalog. It shows this line of business in QM Metrics.',
    );
    expect(lineOfBusinessReach(qualityBusinessService({ applicationCount: 3 }))).toBe(
      'Corporate Technology has 3 applications in the catalog. Each of them shows this line of business in QM Metrics.',
    );
  });

  it('says how many charts have a panel once the Grafana panels are saved', () => {
    expect(panelsSavedText(3, 14)).toBe(
      'Grafana panels saved. 3 of 14 charts have a panel; the other charts show a placeholder.',
    );
    expect(panelsSavedText(14, 14)).toBe('Grafana panels saved. All 14 charts have a panel.');
    expect(panelsSavedText(0, 14)).toBe(
      'Grafana panels saved. No chart has a panel, so every chart shows a placeholder.',
    );
  });

  it.each([
    ['https://grafana.bbh.com/d/abc123/quality', true],
    ['https://grafana.bbh.com/grafana/d/abc123', true],
    ['https://grafana.bbh.com/d/abc123?orgId=1#top', true],
    ['https://grafana.bbh.com/dashboards', false],
    ['https://grafana.bbh.com', false],
    ['https://grafana.bbh.com/?next=/d/abc', false],
    ['https://d/', false],
  ])('knows whether a single panel can be shown of %s', (address, cut) => {
    expect(cutsPanel(address)).toBe(cut);
  });

  describe('what becomes of a chart', () => {
    const standard = { url: 'https://grafana.bbh.com/d/qm/quality', valid: true };
    const chart = (panelId: number | null, dashboardUrl: string | null = null) => ({
      panelId,
      dashboardUrl,
      problem: null,
    });

    it('is a placeholder without a panel id', () => {
      expect(panelFate(chart(null), standard)).toEqual({
        label: 'Placeholder',
        tone: 'neutral',
        text: 'No panel id: QM Metrics shows a labelled placeholder in place of this chart.',
      });
    });

    it('is embedded from the default dashboard, or from the dashboard of the application', () => {
      expect(panelFate(chart(12), standard)).toEqual({
        label: 'Embedded',
        tone: 'success',
        text: 'Panel 12 of the default dashboard is shown in QM Metrics; an application with a dashboard of its own shows panel 12 of that dashboard instead.',
      });
    });

    it('is embedded from the dashboard of the chart whatever the default is', () => {
      expect(
        panelFate(chart(7, 'https://grafana.bbh.com/d/defects'), { url: null, valid: true }),
      ).toEqual({
        label: 'Embedded',
        tone: 'success',
        text: 'Panel 7 of the dashboard of this chart is shown in QM Metrics.',
      });
      expect(
        panelFate(chart(7, 'https://grafana.bbh.com/d/defects'), { url: 'nonsense', valid: false })
          .label,
      ).toBe('Embedded');
    });

    it('stays a placeholder when no single panel can be shown of the dashboard', () => {
      expect(panelFate(chart(7, 'https://grafana.bbh.com/defects'), standard)).toEqual({
        label: 'Placeholder',
        tone: 'warning',
        text: 'The address of the dashboard of this chart has no /d/ part, so Grafana cannot show a single panel of it.',
      });
      expect(panelFate(chart(7), { url: 'https://grafana.bbh.com/quality', valid: true })).toEqual({
        label: 'Placeholder',
        tone: 'warning',
        text: 'The address of the default dashboard has no /d/ part, so Grafana cannot show a single panel of it. Only an application with a dashboard of its own shows panel 7 of that dashboard.',
      });
    });

    it('stays a placeholder without a default dashboard, except for applications with their own', () => {
      expect(panelFate(chart(3), { url: null, valid: true })).toEqual({
        label: 'Placeholder',
        tone: 'warning',
        text: 'No default dashboard is set. Only an application with a dashboard of its own shows panel 3 of that dashboard.',
      });
    });

    it('is not decided while a value of the chart or the default dashboard is wrong', () => {
      expect(
        panelFate(
          { panelId: 0, dashboardUrl: null, problem: 'Correct the panel id first.' },
          standard,
        ),
      ).toEqual({ label: 'Not decided', tone: 'neutral', text: 'Correct the panel id first.' });
      expect(panelFate(chart(3), { url: 'grafana', valid: false })).toEqual({
        label: 'Not decided',
        tone: 'neutral',
        text: 'Correct the address of the default dashboard first.',
      });
    });
  });
});
