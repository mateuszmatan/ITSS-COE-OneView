import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { assessmentView, completedAssessment } from '../testing/fixtures';
import { AgileLifecycle, lifecycle, lifecycleStage } from './agile-lifecycle';
import { AssessmentView } from './agile-models';

const states = (current: AssessmentView | null) => lifecycle(current, 70).map((step) => step.state);

describe('lifecycle', () => {
  it('has the six steps of an assessment, in their order', () => {
    expect(lifecycle(null, 70).map((step) => [step.key, step.label])).toEqual([
      ['requested', 'Requested'],
      ['in-progress', 'In progress'],
      ['threshold', 'Threshold reached'],
      ['report-requested', 'Report requested'],
      ['under-review', 'Under review'],
      ['completed', 'Completed'],
    ]);
  });

  it('marks nothing before an assessment is requested, and names the threshold of the settings', () => {
    expect(lifecycleStage(null)).toBe(-1);
    expect(states(null)).toEqual([
      'pending',
      'pending',
      'pending',
      'pending',
      'pending',
      'pending',
    ]);
    expect(lifecycle(null, 80).map((step) => step.detail)).toEqual([
      null,
      null,
      '80% participation',
      null,
      null,
      null,
    ]);
  });

  it.each([
    [
      'requested',
      assessmentView({ stage: 'REQUESTED', status: 'REQUESTED', startedAt: null }),
      ['current', 'pending', 'pending', 'pending', 'pending', 'pending'],
    ],
    [
      'in progress below the threshold',
      assessmentView(),
      ['done', 'current', 'pending', 'pending', 'pending', 'pending'],
    ],
    [
      'in progress with the threshold reached',
      assessmentView({ thresholdReached: true, status: 'READY_FOR_REVIEW' }),
      ['done', 'done', 'current', 'pending', 'pending', 'pending'],
    ],
    [
      'report requested',
      assessmentView({ stage: 'REPORT_REQUESTED', status: 'REPORT_REQUESTED' }),
      ['done', 'done', 'done', 'current', 'pending', 'pending'],
    ],
    [
      'under review',
      assessmentView({ stage: 'UNDER_REVIEW', status: 'UNDER_REVIEW' }),
      ['done', 'done', 'done', 'done', 'current', 'pending'],
    ],
    ['completed', completedAssessment(), ['done', 'done', 'done', 'done', 'done', 'done']],
    [
      'cancelled',
      assessmentView({ stage: 'CANCELLED' }),
      ['pending', 'pending', 'pending', 'pending', 'pending', 'pending'],
    ],
  ])('marks the step of an assessment that is %s', (_name, current, expected) => {
    expect(states(current)).toEqual(expected);
  });

  it('dates the steps that were reached and names the threshold of the assessment until it is', () => {
    expect(
      lifecycle(assessmentView({ thresholdPercent: 60 }), 70).map((step) => step.detail),
    ).toEqual(['2 Nov 2026', '4 Nov 2026', '60% participation', null, null, null]);
    expect(lifecycle(completedAssessment(), 70).map((step) => step.detail)).toEqual([
      '4 May 2026',
      '6 May 2026',
      '12 May 2026',
      '14 May 2026',
      '15 May 2026',
      '20 May 2026',
    ]);
  });
});

describe('AgileLifecycle', () => {
  let fixture: ComponentFixture<AgileLifecycle>;

  beforeEach(() => {
    fixture = TestBed.createComponent(AgileLifecycle);
  });

  const steps = () => [...(fixture.nativeElement as HTMLElement).querySelectorAll('.step')];

  async function show(current: AssessmentView | null, threshold = 70) {
    fixture.componentRef.setInput('current', current);
    fixture.componentRef.setInput('threshold', threshold);
    await fixture.whenStable();
  }

  it('lists the steps in order and marks the current one for everybody', async () => {
    await show(
      assessmentView({ thresholdReached: true, thresholdReachedAt: '2026-11-10T08:00:00Z' }),
    );

    const list = (fixture.nativeElement as HTMLElement).querySelector('ol.steps')!;
    expect(list.getAttribute('aria-label')).toBe('Steps of the assessment');
    expect(steps().map((step) => text(step.querySelector('.label')))).toEqual([
      'Requested (done)',
      'In progress (done)',
      'Threshold reached',
      'Report requested',
      'Under review',
      'Completed',
    ]);
    expect(steps().map((step) => step.className)).toEqual([
      'step done',
      'step done',
      'step current',
      'step',
      'step',
      'step',
    ]);
    expect(steps().map((step) => step.getAttribute('aria-current'))).toEqual([
      null,
      null,
      'step',
      null,
      null,
      null,
    ]);
    expect(steps().map((step) => text(step.querySelector('.when')))).toEqual([
      '2 Nov 2026',
      '4 Nov 2026',
      '10 Nov 2026',
      '',
      '',
      '',
    ]);
  });

  it('shows all steps as still to come when there is no assessment', async () => {
    await show(null, 75);

    expect(steps()).toHaveLength(6);
    expect(steps().some((step) => step.classList.contains('current'))).toBe(false);
    expect(steps().some((step) => step.classList.contains('done'))).toBe(false);
    expect(text(steps()[2].querySelector('.when'))).toBe('75% participation');
  });

  it('follows the assessment from one step to the next', async () => {
    await show(assessmentView());
    expect(steps()[1].getAttribute('aria-current')).toBe('step');

    await show(assessmentView({ stage: 'UNDER_REVIEW', status: 'UNDER_REVIEW' }));

    expect(steps()[1].getAttribute('aria-current')).toBeNull();
    expect(steps()[4].getAttribute('aria-current')).toBe('step');
  });
});
