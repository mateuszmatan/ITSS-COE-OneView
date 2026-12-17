import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import { MetricEvidenceLink, MetricPreview, PREVIEW_NOTE } from './metrics-evidence';

describe('MetricEvidenceLink', () => {
  let fixture: ComponentFixture<MetricEvidenceLink>;

  beforeEach(() => {
    fixture = TestBed.createComponent(MetricEvidenceLink);
  });

  async function render(label: string | null, url: string) {
    fixture.componentRef.setInput('evidence', { label, url });
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).querySelector('a')!;
  }

  it('links the evidence in a new tab with the kind of system and its label', async () => {
    const link = await render('Lead time report', 'https://app.powerbi.com/groups/me/reports/1');

    expect(link.getAttribute('href')).toBe('https://app.powerbi.com/groups/me/reports/1');
    expect(link.getAttribute('target')).toBe('_blank');
    expect(link.getAttribute('rel')).toBe('noopener noreferrer');
    expect(link.getAttribute('title')).toBe('https://app.powerbi.com/groups/me/reports/1');
    expect(text(link.querySelector('.type'))).toBe('Power BI');
    expect(text(link.querySelector('.label'))).toBe('Lead time report');
  });

  it('shows the address without its scheme when the evidence has no label', async () => {
    const link = await render(null, 'https://tools.bbh.com/browse/CERT-1');

    expect(text(link)).toBe('Jira tools.bbh.com/browse/CERT-1');
  });
});

describe('MetricPreview', () => {
  let fixture: ComponentFixture<MetricPreview>;

  beforeEach(() => {
    fixture = TestBed.createComponent(MetricPreview);
  });

  const page = () => fixture.nativeElement as HTMLElement;

  async function render(url: string) {
    fixture.componentRef.setInput('evidence', { label: 'Board', url });
    await fixture.whenStable();
  }

  it('embeds the preview address of a Grafana dashboard and links the original', async () => {
    await render('https://grafana.bbh.com/d/lead-time?orgId=1');

    const frame = page().querySelector('iframe')!;
    expect(frame.getAttribute('src')).toBe('https://grafana.bbh.com/d/lead-time?orgId=1&kiosk');
    expect(frame.getAttribute('title')).toBe('Preview of Board');
    expect(frame.getAttribute('referrerpolicy')).toBe('no-referrer');
    expect(frame.getAttribute('sandbox')).toBe(
      'allow-scripts allow-same-origin allow-forms allow-popups',
    );
    expect(text(page().querySelector('.note'))).toContain(PREVIEW_NOTE);
    const open = page().querySelector<HTMLAnchorElement>('.note a')!;
    expect(text(open)).toBe('Open in a new tab');
    expect(open.getAttribute('href')).toBe('https://grafana.bbh.com/d/lead-time?orgId=1');
  });

  it('embeds Power BI and SharePoint office links as the mockup builds them', async () => {
    await render('https://app.powerbi.com/groups/7f1/reports/9ab');
    expect(page().querySelector('iframe')!.getAttribute('src')).toBe(
      'https://app.powerbi.com/reportEmbed?reportId=9ab&groupId=7f1&autoAuth=true',
    );

    await render('https://bbh.sharepoint.com/:w:/r/sites/team/brief.docx?web=1');
    expect(page().querySelector('iframe')!.getAttribute('src')).toBe(
      'https://bbh.sharepoint.com/:w:/r/sites/team/brief.docx?web=1&action=embedview',
    );
  });

  it('shows nothing for a link that cannot be previewed', async () => {
    await render('https://tools.bbh.com/confluence/spaces/DW');

    expect(page().querySelector('iframe')).toBeNull();
  });

  it('hides the preview on request', async () => {
    const closed = vi.fn();
    fixture.componentInstance.closed.subscribe(closed);
    await render('https://grafana.bbh.com/d/lead-time');

    buttonOf(page(), 'Hide preview').click();

    expect(closed).toHaveBeenCalledTimes(1);
  });
});
