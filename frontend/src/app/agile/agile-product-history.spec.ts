import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { agileProductDashboard, assessmentView, completedAssessment } from '../testing/fixtures';
import { AgileProductHistory, closedOn, participationText } from './agile-product-history';

describe('AgileProductHistory', () => {
  let fixture: ComponentFixture<AgileProductHistory>;

  beforeEach(() => {
    fixture = TestBed.createComponent(AgileProductHistory);
  });

  const page = () => fixture.nativeElement as HTMLElement;

  it('says when the product has no assessment yet', async () => {
    fixture.componentRef.setInput(
      'dashboard',
      agileProductDashboard({ current: null, history: [] }),
    );
    await fixture.whenStable();

    expect(text(page().querySelector('.card-header .muted'))).toBe('0 assessments');
    expect(text(page().querySelector('.empty'))).toBe('CertScanner has no assessment yet.');
  });

  it('marks the shown assessment and opens the others', async () => {
    const opened = vi.fn<(id: number | null) => void>();
    fixture.componentInstance.opened.subscribe(opened);
    fixture.componentRef.setInput('dashboard', agileProductDashboard());
    fixture.componentRef.setInput('shownId', 31);
    await fixture.whenStable();

    const rows = [...page().querySelectorAll<HTMLElement>('tbody tr')];
    expect(rows[1].classList).toContain('shown');
    expect(text(rows[1].querySelector('td:last-child'))).toBe('Shown');

    rows[0].querySelector<HTMLButtonElement>('button.open')!.click();
    expect(opened).toHaveBeenCalledWith(null);
  });
});

describe('participationText and closedOn', () => {
  it('sums up the participation of an assessment', () => {
    expect(participationText(assessmentView())).toBe('5 of 10 (50%)');
    expect(participationText(assessmentView({ stage: 'REQUESTED' }))).toBe('–');
    expect(participationText(assessmentView({ invited: 0, responded: 0 }))).toBe('Nobody invited');
  });

  it('says when an assessment was closed', () => {
    expect(closedOn(completedAssessment())).toBe('20 May 2026');
    expect(
      closedOn(assessmentView({ stage: 'CANCELLED', cancelledAt: '2026-11-09T12:00:00Z' })),
    ).toBe('Cancelled 9 Nov 2026');
    expect(closedOn(assessmentView())).toBe('–');
  });
});
