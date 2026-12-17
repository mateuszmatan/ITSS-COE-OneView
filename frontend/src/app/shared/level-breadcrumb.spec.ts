import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { buttonOf, text } from '@common/testing/dom';
import { LevelBreadcrumb } from './level-breadcrumb';

describe('LevelBreadcrumb', () => {
  let fixture: ComponentFixture<LevelBreadcrumb>;
  let context: OneViewContext;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    context = TestBed.inject(OneViewContext);
    fixture = TestBed.createComponent(LevelBreadcrumb);
    fixture.componentRef.setInput('area', 'QM Metrics');
  });

  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const crumbs = () => [...page().querySelectorAll('.crumb, .here')].map(text);
  const here = () => page().querySelector('[aria-current=page]');

  function loadLists() {
    const http = TestBed.inject(HttpTestingController);
    context.refresh();
    http.expectOne('/api/departments').flush([{ id: 3, name: 'Corporate Technology' }]);
    http
      .expectOne('/api/products')
      .flush([
        { id: 1, code: 'CERT', name: 'CertScanner', departmentId: 3, departmentName: 'Corp' },
      ]);
  }

  it('shows the area alone on the first level', async () => {
    await fixture.whenStable();

    expect(page().querySelector('nav')?.getAttribute('aria-label')).toBe('Breadcrumb');
    expect(crumbs()).toEqual(['QM Metrics']);
    expect(text(here())).toBe('QM Metrics');
    expect(page().querySelector('button')).toBeNull();
  });

  it('names the business service and the application of the bar and moves up from them', async () => {
    loadLists();
    context.choose(3, 1);
    await fixture.whenStable();

    expect(crumbs()).toEqual(['QM Metrics', 'Corporate Technology', 'CertScanner']);
    expect(text(here())).toBe('CertScanner');
    expect([...page().querySelectorAll('.sep')]).toHaveLength(2);

    buttonOf(page(), 'Corporate Technology').click();
    await fixture.whenStable();

    expect(context.scope()).toEqual({ departmentId: 3, productId: null });
    expect(crumbs()).toEqual(['QM Metrics', 'Corporate Technology']);

    buttonOf(page(), 'QM Metrics').click();
    await fixture.whenStable();

    expect(context.scope()).toEqual({ departmentId: null, productId: null });
    expect(crumbs()).toEqual(['QM Metrics']);
  });

  it('uses the names the page gives it, and its words for a level without a name', async () => {
    context.choose(5, 2);
    fixture.componentRef.setInput('area', 'Agile COE');
    fixture.componentRef.setInput('departmentLabel', 'Department');
    fixture.componentRef.setInput('applicationLabel', 'Product');
    await fixture.whenStable();

    expect(crumbs()).toEqual(['Agile COE', 'Department', 'Product']);

    fixture.componentRef.setInput('department', 'Fund Services');
    fixture.componentRef.setInput('application', 'PayHub');
    await fixture.whenStable();

    expect(crumbs()).toEqual(['Agile COE', 'Fund Services', 'PayHub']);
  });

  it('leaves out the business service of an application that has none', async () => {
    context.choose(null, 2);
    fixture.componentRef.setInput('application', 'PayHub');
    await fixture.whenStable();

    expect(crumbs()).toEqual(['QM Metrics', 'PayHub']);
  });
});
