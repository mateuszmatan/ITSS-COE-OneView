import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import { GRAFANA_LOAD_SECONDS, GrafanaPanel } from './grafana-panel';

const EMBED =
  'https://grafana.bbh.com/d-solo/qm/quality?panelId=4&var-apollo_id=APL-1001&from=now-30d&to=now&theme=light';
const DASHBOARD = 'https://grafana.bbh.com/d/qm/quality';

@Component({
  imports: [GrafanaPanel],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-grafana-panel [title]="title" [embedUrl]="embedUrl()" [dashboardUrl]="dashboardUrl()">
      <p class="placeholder">Placeholder chart</p>
    </ov-grafana-panel>
  `,
})
class Host {
  readonly title = 'Open defects';
  readonly embedUrl = signal<string | null>(EMBED);
  readonly dashboardUrl = signal<string | null>(DASHBOARD);
}

describe('GrafanaPanel', () => {
  let fixture: ComponentFixture<Host>;

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
    fixture = TestBed.createComponent(Host);
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const frame = () => page().querySelector('iframe');
  const waiting = () => page().querySelector('.waiting');
  const problem = () => page().querySelector('.problem');

  function load() {
    frame()!.dispatchEvent(new Event('load'));
    fixture.detectChanges();
  }

  function wait(milliseconds: number) {
    vi.advanceTimersByTime(milliseconds);
    fixture.detectChanges();
  }

  it('frames the panel of Grafana and shows that it loads until the frame has loaded', () => {
    fixture.detectChanges();

    expect(text(page().querySelector('h3'))).toBe('Open defects');
    expect(frame()?.getAttribute('src')).toBe(EMBED);
    expect(frame()?.getAttribute('title')).toBe('Open defects in Grafana');
    expect(text(waiting())).toBe('Loading the panel from Grafana…');
    expect(waiting()?.getAttribute('role')).toBe('status');
    expect(waiting()?.querySelector('ov-loading')).not.toBeNull();
    expect(page().querySelector('.placeholder')).toBeNull();
    const open = page().querySelector<HTMLAnchorElement>('.panel-header a')!;
    expect(text(open)).toBe('Open in Grafana');
    expect(open.getAttribute('href')).toBe(DASHBOARD);
    expect(open.getAttribute('target')).toBe('_blank');

    load();

    expect(waiting()).toBeNull();
    expect(frame()).not.toBeNull();

    wait(GRAFANA_LOAD_SECONDS * 1000);

    expect(problem()).toBeNull();
    expect(frame()).not.toBeNull();
  });

  it('does not take the load of a frame that has no address yet for the panel', () => {
    fixture.detectChanges();

    frame()!.removeAttribute('src');
    load();

    expect(waiting()).not.toBeNull();
  });

  it('says after 15 seconds without an answer that the panel did not load, and loads it again on Retry', () => {
    fixture.detectChanges();

    wait(GRAFANA_LOAD_SECONDS * 1000 - 1);

    expect(problem()).toBeNull();
    expect(waiting()).not.toBeNull();

    wait(1);

    expect(problem()?.getAttribute('role')).toBe('alert');
    expect(text(problem()?.querySelector('p'))).toBe(
      'The Grafana panel did not load. Grafana did not answer within 15 seconds.',
    );
    expect(problem()?.querySelector('a')?.getAttribute('href')).toBe(DASHBOARD);
    expect(text(problem()?.querySelector('a'))).toBe('Open in Grafana');
    expect(frame()).toBeNull();

    buttonOf(page(), 'Retry').click();
    fixture.detectChanges();

    expect(problem()).toBeNull();
    expect(waiting()).not.toBeNull();
    expect(frame()?.getAttribute('src')).toBe(EMBED);

    load();
    wait(GRAFANA_LOAD_SECONDS * 1000);

    expect(waiting()).toBeNull();
    expect(problem()).toBeNull();
  });

  it('shows what the page puts in its place when no panel is configured', () => {
    fixture.componentInstance.embedUrl.set(null);
    fixture.detectChanges();

    expect(frame()).toBeNull();
    expect(waiting()).toBeNull();
    expect(text(page().querySelector('.body.empty'))).toBe('Placeholder chart');
    expect(page().querySelector('.panel-header a')?.getAttribute('href')).toBe(DASHBOARD);

    wait(GRAFANA_LOAD_SECONDS * 1000);

    expect(problem()).toBeNull();
  });

  it('says that no panel is configured when the page puts nothing in its place', () => {
    const bare = TestBed.createComponent(GrafanaPanel);
    bare.componentRef.setInput('title', 'Code quality');
    bare.detectChanges();
    const element = bare.nativeElement as HTMLElement;

    expect(text(element.querySelector('.body.empty'))).toBe(
      'No Grafana panel is configured for this chart.',
    );
    expect(element.querySelector('a')).toBeNull();
  });

  it('never frames or links an address that is not a web address', () => {
    fixture.componentInstance.embedUrl.set('javascript:alert(1)');
    fixture.componentInstance.dashboardUrl.set('javascript:alert(2)');
    fixture.detectChanges();

    expect(frame()).toBeNull();
    expect(page().querySelector('a')).toBeNull();
    expect(text(page().querySelector('.body.empty'))).toBe('Placeholder chart');
  });

  it('loads the panel again when its address changes, for example with the period', () => {
    fixture.detectChanges();
    load();
    const longer = EMBED.replace('now-30d', 'now-90d');

    fixture.componentInstance.embedUrl.set(longer);
    fixture.detectChanges();

    expect(frame()?.getAttribute('src')).toBe(longer);
    expect(waiting()).not.toBeNull();

    wait(GRAFANA_LOAD_SECONDS * 1000);

    expect(problem()).not.toBeNull();
  });

  it('waits until the panel is in view before it loads the frame and starts the 15 seconds', () => {
    const observed: Element[] = [];
    let report: (entries: Partial<IntersectionObserverEntry>[]) => void = () => undefined;
    const disconnect = vi.fn();
    vi.stubGlobal(
      'IntersectionObserver',
      class {
        constructor(callback: (entries: Partial<IntersectionObserverEntry>[]) => void) {
          report = callback;
        }
        observe(element: Element) {
          observed.push(element);
        }
        disconnect = disconnect;
      },
    );
    fixture = TestBed.createComponent(Host);
    fixture.detectChanges();

    expect(observed).toEqual([page().querySelector('ov-grafana-panel')]);
    expect(frame()).toBeNull();
    expect(waiting()).not.toBeNull();

    wait(GRAFANA_LOAD_SECONDS * 2000);

    expect(problem()).toBeNull();

    report([{ isIntersecting: false }]);
    fixture.detectChanges();

    expect(frame()).toBeNull();

    report([{ isIntersecting: true }]);
    fixture.detectChanges();

    expect(frame()?.getAttribute('src')).toBe(EMBED);
    expect(disconnect).toHaveBeenCalled();

    wait(GRAFANA_LOAD_SECONDS * 1000);

    expect(problem()).not.toBeNull();
  });
});
