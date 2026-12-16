import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ConfirmDialog, ConfirmDialogData } from '@common/shared/confirm-dialog';
import {
  anotherService,
  databaseDefaults,
  databaseService,
  databaseSettings,
  department,
  globalSettings,
  nodeBuild,
  pipeline,
  product,
  service,
  servicePipelines,
} from '../testing/fixtures';
import {
  buttonOf,
  fieldOf,
  helpOf,
  inputOf,
  selectOf,
  text,
  toast,
  unexplained,
} from '@common/testing/dom';
import { createUrbanCodeApplicationForm } from './product-form-model';
import { ProductEditor } from './product-editor';
import { answerAutomations } from '../testing/automations';
import { ProductNameDialog } from './product-name-dialog';

describe('ProductEditor', () => {
  let fixture: ComponentFixture<ProductEditor>;
  let http: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ProductEditor],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(ProductEditor);
    answerAutomations(http);
  });

  afterEach(() => http.verify());

  const editor = () => fixture.componentInstance;
  const page = () => fixture.nativeElement as HTMLElement;

  const closing = (result: unknown) =>
    vi
      .spyOn(TestBed.inject(Dialog), 'open')
      .mockReturnValue({ closed: of(result) } as unknown as DialogRef<unknown>);
  const naming = (name: string | undefined, departmentId = 3) =>
    closing(name && { name, departmentId });
  const departments = [department(), department({ id: 5, name: 'Fund Services' })];

  const suggestion = (name: string) =>
    http.expectOne(
      (request) =>
        request.url === '/api/products/code-suggestion' && request.params.get('name') === name,
    );

  async function start(name = 'CertScanner', code = 'CERTSCANNER') {
    naming(name);
    await fixture.whenStable();
    http.expectOne('/api/departments').flush(departments);
    suggestion(name).flush({ code });
    await fixture.whenStable();
  }

  async function rename(name: string) {
    editor()['form'].controls.name.setValue(name);
    await new Promise((resolve) => setTimeout(resolve, 350));
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  async function edit(services = [service(), anotherService()], stored = product({ services })) {
    fixture.componentRef.setInput('id', '1');
    await fixture.whenStable();
    http.expectOne('/api/products/1').flush(stored);
    http
      .expectOne('/api/products/1/pipelines')
      .flush([
        servicePipelines(),
        servicePipelines({ serviceId: 11, serviceName: 'api', pipelines: [] }),
      ]);
    http.expectOne('/api/settings').flush(globalSettings());
    http.expectOne('/api/departments').flush(departments);
    await fixture.whenStable();
  }

  const names = () =>
    [...page().querySelectorAll('ov-panel .service-name')].map((name) => name.textContent?.trim());
  const panels = () => [...page().querySelectorAll<HTMLElement>('ov-panel.service-panel')];
  const expandedPanels = () => panels().filter((panel) => panel.classList.contains('expanded'));

  const links = (label: string) =>
    [...page().querySelectorAll<HTMLAnchorElement>('a')]
      .filter((link) => text(link) === label)
      .map((link) => link.getAttribute('href'));

  it('starts a new product with its details only and names Self-service for its services', async () => {
    await start();

    expect(page().querySelector('h1')?.textContent).toBe('Add product');
    expect(text(page().querySelector('.page-description'))).toBe(
      'Describe the product. Its services and pipelines are added in Self-service, by hand or from a devsecops_config.yaml or config.yaml.',
    );
    expect(page().querySelector('.services')).toBeNull();
    expect(panels()).toEqual([]);
    expect(fieldOf(page(), 'Jenkins agents')).toBeNull();
    expect(editor().hasUnsavedChanges()).toBe(false);
  });

  it('keeps the repository and the Nexus IQ application of a stored service that is renamed', async () => {
    await edit();
    const gui = editor()['form'].controls.services.at(0);
    const { scm, nexusIqApplications } = gui.getRawValue();

    gui.controls.name.setValue('portal');

    expect(gui.getRawValue()).toMatchObject({ scm, nexusIqApplications });
  });

  it('keeps the build of a stored service when its build tool changes', async () => {
    await edit();
    const build = editor()['form'].controls.services.at(0).controls.build.controls;
    const stored = [build.command.controls.tasks.value, build.buildPath.value];

    build.tool.setValue(build.tool.value === 'MAVEN' ? 'GRADLE' : 'MAVEN');

    expect([build.command.controls.tasks.value, build.buildPath.value]).toEqual(stored);
  });

  it('asks for the department and the name first and makes the unique code from the name', async () => {
    const open = naming('Payments Hub', 5);
    fixture.componentRef.setInput('department', '5');
    await fixture.whenStable();
    http.expectOne('/api/departments').flush(departments);
    suggestion('Payments Hub').flush({ code: 'PAYMENTSHUB2' });
    await fixture.whenStable();

    expect(open).toHaveBeenCalledWith(ProductNameDialog, {
      data: { departments, departmentId: 5 },
    });
    expect(inputOf(page(), 'Name').value).toBe('Payments Hub');
    expect(inputOf(page(), 'Code').value).toBe('PAYMENTSHUB2');
    expect(editor()['form'].controls.departmentId.value).toBe(5);
    expect(
      text(
        selectOf(page().querySelector('.product-fields')!, 'Business Service').selectedOptions[0],
      ),
    ).toBe('Fund Services');
    expect(editor().hasUnsavedChanges()).toBe(false);
  });

  it('goes back to the products when the name is not given', async () => {
    const open = naming(undefined);
    await fixture.whenStable();
    http.expectOne('/api/departments').flush(departments);

    expect(open.mock.calls[0][1]?.data).toEqual({ departments, departmentId: null });
    expect(router.navigate).toHaveBeenCalledWith(['/admin/products']);
  });

  it('says why a new product cannot start without the departments and loads them again', async () => {
    const open = naming(undefined);
    await fixture.whenStable();
    http
      .expectOne('/api/departments')
      .flush({ detail: 'The database is not available' }, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(open).not.toHaveBeenCalled();
    expect(text(page().querySelector('.banner .banner-text'))).toBe(
      'The business services could not be loaded. The database is not available',
    );
    expect(page().querySelector('ov-load-error a')?.getAttribute('href')).toBe('/admin/products');

    buttonOf(page().querySelector('ov-load-error')!, 'Try again').click();
    await fixture.whenStable();
    http.expectOne('/api/departments').flush(departments);
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(open).toHaveBeenCalledOnce();
  });

  it('says why a stored product could not be loaded', async () => {
    fixture.componentRef.setInput('id', '1');
    await fixture.whenStable();
    http.expectOne('/api/products/1/pipelines').flush([]);
    http.expectOne('/api/settings').flush(globalSettings());
    http.expectOne('/api/departments').flush(departments);
    http.expectOne('/api/products/1').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(text(page().querySelector('.banner .banner-text'))).toBe(
      'The product could not be loaded. The portal could not complete the request (error 404 Not Found). ' +
        'Try again in a moment; if it keeps failing, tell the portal administrator.',
    );
    expect(page().querySelector('form')).toBeNull();
  });

  it('keeps the code in step with the name until the code is changed by hand', async () => {
    await start();
    await rename('Cert Scanner Next');
    suggestion('Cert Scanner Next').flush({ code: 'CERTSCANNERNEXT' });
    await fixture.whenStable();

    expect(editor()['form'].controls.code.value).toBe('CERTSCANNERNEXT');

    editor()['form'].controls.code.setValue('CERTNEXT');
    await rename('Cert Scanner Two');

    http.expectNone((request) => request.url === '/api/products/code-suggestion');
    expect(editor()['form'].controls.code.value).toBe('CERTNEXT');
  });

  it('adds the product without services and opens it', async () => {
    await start();
    editor()['form'].controls.code.setValue('CERT');
    await submit();

    const request = http.expectOne({ method: 'POST', url: '/api/products' });
    expect(request.request.body).toMatchObject({
      code: 'CERT',
      name: 'CertScanner',
      departmentId: 3,
      version: null,
      services: [],
    });
    expect(request.request.body).not.toHaveProperty('agentLabels');
    request.flush(product({ id: 5, services: [] }));
    await fixture.whenStable();

    expect(router.navigate).toHaveBeenCalledWith(['/admin/products', 5]);
    expect(editor().hasUnsavedChanges()).toBe(false);
    expect(text(toast())).toContain(
      'CertScanner added. Add its services and pipelines in Self-service.',
    );
  });

  it('marks the fields the API refused and lists the problems without a field', async () => {
    await edit();
    await submit();

    http.expectOne({ method: 'PUT', url: '/api/products/1' }).flush(
      {
        detail: 'The request has invalid values',
        errors: [
          { field: 'services[1].sonar.projectKey', message: 'is already used by PAYHUB/gateway' },
          { field: 'serviceTemplate', message: 'is not configured' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(
      editor()['form'].controls.services.at(1).controls.sonar.controls.projectKey.errors,
    ).toEqual({
      server: 'is already used by PAYHUB/gateway',
    });
    expect(editor()['expanded']()).toBe(1);
    expect(page().querySelector('.problems')?.textContent).toContain(
      'serviceTemplate: is not configured',
    );
    expect(page().querySelector('.ov-panel.expanded .rail-item.active')?.textContent).toContain(
      'SonarQube',
    );
  });

  it('asks for an UrbanCode Deploy application for DV only for stored services with a Full pipeline', async () => {
    await edit([
      service({ urbanCodeApplications: [] }),
      anotherService({ urbanCodeApplications: [] }),
    ]);
    await submit();

    http.expectNone({ method: 'PUT', url: '/api/products/1' });
    expect(panels().map((panel) => text(panel.querySelector('.tag.error')))).toEqual([
      'Needs attention',
      '',
    ]);

    editor()
      ['form'].controls.services.at(0)
      .controls.urbanCodeApplications.push(
        createUrbanCodeApplicationForm({ ...service().urbanCodeApplications[0], environments: [] }),
      );
    await submit();

    http.expectOne({ method: 'PUT', url: '/api/products/1' }).flush(product());
    await fixture.whenStable();
  });

  it('asks a stored Liquibase service with database changes for what its own pipelines deliver and to come before the Java service of its repository', async () => {
    const orders = databaseService({
      id: 11,
      database: databaseSettings({ groupId: null }),
      scm: { ...service().scm },
    });
    fixture.componentRef.setInput('id', '1');
    await fixture.whenStable();
    http.expectOne('/api/products/1').flush(product({ services: [service(), orders] }));
    http.expectOne('/api/products/1/pipelines').flush([
      servicePipelines(),
      servicePipelines({
        serviceId: 11,
        serviceName: 'orders-db',
        buildTool: 'LIQUIBASE',
        pipelines: [
          pipeline({ id: 101, serviceId: 11, serviceName: 'orders-db', type: 'SECURITY' }),
        ],
      }),
    ]);
    http.expectOne('/api/settings').flush(globalSettings({ database: databaseDefaults() }));
    http.expectOne('/api/departments').flush(departments);
    await fixture.whenStable();
    const database = editor()['form'].controls.services.at(1).controls.database.controls;
    const note =
      'Move this service up, before gui: the services of one repository run in their order, so the database changes reach RD before the application that needs them.';

    expect(database.groupId.errors).toEqual({
      rule: 'Add the group ID of the package, or untick Deliver the package to Nexus: the Security pipeline delivers it',
    });
    expect(database.releaseRepositoryId.valid).toBe(true);
    expect(text(panels()[1].querySelector('.panel-description'))).toBe(
      'Liquibase (SQL / PL/SQL)1 pipeline',
    );
    expect(text(panels()[1].querySelector('.banner'))).toBe(note);
    expect(panels()[0].querySelector('.banner')).toBeNull();

    buttonOf(page(), 'Move orders-db up').click();
    await fixture.whenStable();

    expect(names()).toEqual(['orders-db', 'gui']);
    expect(page().querySelector('.service-panel .banner')).toBeNull();
  });

  it('names the deploy target of a Liquibase service without database changes in its panel header', async () => {
    await edit([service(), databaseService({ id: 11, database: null, databaseTargets: {} })]);

    expect(text(panels()[1].querySelector('.panel-description'))).toBe(
      'Liquibase (SQL / PL/SQL)·Virtual machine',
    );
  });

  it('shows why the portal refused the product', async () => {
    await edit();
    await submit();

    const refusal =
      'Service gui deploys to virtual machines but has no UrbanCode Deploy application for DV, ' +
      'so its Full pipeline would fail at the lower test region deployment';
    http
      .expectOne({ method: 'PUT', url: '/api/products/1' })
      .flush({ detail: refusal }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(text(page().querySelector('.save-error'))).toBe(
      `The product could not be saved. ${refusal}`,
    );
  });

  it('refuses two services with the same name before asking the API', async () => {
    await edit();
    editor()['form'].controls.services.at(1).controls.name.setValue('gui');
    await submit();

    http.expectNone({ method: 'PUT', url: '/api/products/1' });
    expect(editor()['form'].controls.services.at(1).controls.name.errors).toEqual({
      rule: 'another service of this product already uses this name',
    });
    expect(editor()['expanded']()).toBe(1);
  });

  it('loads a stored product and saves it with its version', async () => {
    fixture.componentRef.setInput('id', '1');
    await fixture.whenStable();
    http
      .expectOne('/api/products/1')
      .flush(product({ services: [service(), anotherService({ name: 'api' })] }));
    http.expectOne('/api/products/1/pipelines').flush([servicePipelines()]);
    http.expectOne('/api/settings').flush(globalSettings());
    http.expectOne('/api/departments').flush(departments);
    await fixture.whenStable();

    expect(page().querySelector('h1')?.textContent).toBe('Edit CertScanner');
    expect(page().querySelector('.tag')?.textContent?.trim()).toBe('1 pipeline');

    editor()['move'](1, -1);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/products/1' });
    expect(request.request.body.version).toBe(3);
    expect(request.request.body.services.map((s: { name: string }) => s.name)).toEqual([
      'api',
      'gui',
    ]);
    request.flush(product());
    await fixture.whenStable();
    expect(router.navigate).toHaveBeenCalledWith(['/admin/products', 1]);
  });

  it('requires a department for a product that is not in one yet', async () => {
    await edit([service()], product({ departmentId: null }));

    await submit();

    http.expectNone({ method: 'PUT', url: '/api/products/1' });
    expect(page().querySelector('.save-error')?.textContent).toBe(
      'Some fields need your attention.',
    );
    expect(editor()['form'].controls.departmentId.hasError('required')).toBe(true);

    editor()['form'].controls.departmentId.setValue(5);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/products/1' });
    expect(request.request.body.departmentId).toBe(5);
    request.flush(product({ departmentId: 5 }));
    await fixture.whenStable();
  });

  it('moves services up and down and keeps the open one open', async () => {
    await edit();
    expect(expandedPanels()).toEqual([]);
    panels()[0].querySelector<HTMLButtonElement>('.accordion-button')!.click();
    await fixture.whenStable();
    expect(expandedPanels()).toEqual([panels()[0]]);
    panels()[1].querySelector<HTMLButtonElement>('.accordion-button')!.click();
    await fixture.whenStable();
    expect(expandedPanels()).toEqual([panels()[1]]);
    expect(editor()['expanded']()).toBe(1);
    panels()[0].querySelector<HTMLButtonElement>('.accordion-button')!.click();
    await fixture.whenStable();

    buttonOf(page(), 'Move gui down').click();
    await fixture.whenStable();
    expect(names()).toEqual(['api', 'gui']);
    expect(editor()['expanded']()).toBe(1);

    buttonOf(page(), 'Move gui up').click();
    await fixture.whenStable();
    expect(names()).toEqual(['gui', 'api']);
    expect(editor()['expanded']()).toBe(0);
    expect(buttonOf(page(), 'Move gui up').disabled).toBe(true);
    expect(editor().hasUnsavedChanges()).toBe(true);
  });

  it('removes a stored service once confirmed and sends the product without it', async () => {
    await edit();
    const open = closing(true);
    editor()['panelToggled'](1, true);

    editor()['remove'](0);
    await fixture.whenStable();

    expect((open.mock.calls[0][1]?.data as ConfirmDialogData).message).toContain(
      'Saving the product deletes',
    );
    expect(names()).toEqual(['api']);
    expect(editor()['expanded']()).toBe(0);
    await submit();
    const request = http.expectOne({ method: 'PUT', url: '/api/products/1' });
    expect(request.request.body.services.map((s: { id: number }) => s.id)).toEqual([11]);
    request.flush(product({ services: [anotherService()] }));
    await fixture.whenStable();
  });

  it('turns the product code into upper case as it is typed', async () => {
    await start();
    const input = inputOf(page(), 'Code');

    input.value = 'cert';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();

    expect(input.value).toBe('CERT');
    expect(input.classList).not.toContain('uppercase');
    expect(editor()['form'].controls.code.valid).toBe(true);
  });

  it('sends a stored product to Self-service for new services and has no way of its own to add one', async () => {
    await edit();

    expect(text(page().querySelector('.page-description'))).toBe(
      "Change the product's details and the settings of its services. Its pipelines get the new settings the next time they run. New services and pipelines are added in Self-service.",
    );
    expect(links('Add services and pipelines')).toEqual(['/self-service?product=1']);
    expect(page().querySelector('.service-actions button')).toBeNull();
    expect(page().querySelector('ov-config-import')).toBeNull();
    panels()[0].querySelector<HTMLButtonElement>('.accordion-button')!.click();
    await fixture.whenStable();
    expect(
      [...expandedPanels()[0].querySelectorAll('.action-row button')].map((button) => text(button)),
    ).toEqual(['Move up', 'Move down', 'Remove service']);
  });

  it('leads a stored product without services to Self-service', async () => {
    await edit([], product({ services: [] }));

    expect(text(page().querySelector('.empty-state p'))).toBe(
      'Add the services of the product, for example its web front end and its API, in Self-service: by hand, or from a devsecops_config.yaml or config.yaml. Each one gets the pipeline you choose there.',
    );
    expect(page().querySelector('.empty-state button')).toBeNull();
    expect(links('Add services and pipelines')).toEqual(['/self-service?product=1']);
  });

  it('marks the stored services that load invalid', async () => {
    const twoApplications = service({
      nexusIqApplications: [
        ...service().nexusIqApplications,
        { ...service().nexusIqApplications[0], application: 'cert-gui-legacy' },
      ],
    });
    await edit([twoApplications, anotherService()]);

    expect(text(panels()[0].querySelector('.tag.error'))).toBe('Needs attention');
    expect(panels()[1].querySelector('.tag.error')).toBeNull();
  });

  it('marks a stored service that gives the Node.js installation and its home', async () => {
    const both = service({
      nodeBuild: nodeBuild({
        enabled: true,
        installationName: 'NodeJS-20',
        nodePath: '/opt/node-20',
      }),
    });
    await edit([both, anotherService()]);

    expect(text(panels()[0].querySelector('.tag.error'))).toBe('Needs attention');
    expect(panels()[1].querySelector('.tag.error')).toBeNull();
  });

  it('explains the product fields with a help text', async () => {
    await start();

    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'Owner team')!)).toBe(
      'The team that looks after the product. Shown in the product list, on the product page and in Pipeline Monitoring, where products can also be searched by it.',
    );
    expect(helpOf(fieldOf(page(), 'Apollo ID')!)).toBe(
      'The unique ID of the application in Apollo, the application inventory of BBH. Optional; no two products may carry the same one.',
    );
  });

  it('explains the fields of the open service with a help text', async () => {
    await edit([service()]);

    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'Service name')!)).toContain('Must be unique within the product');
  });

  it('shows the Apollo ID of a stored product and saves the one typed', async () => {
    await edit(
      undefined,
      product({ services: [service(), anotherService()], apolloId: 'APM0012345' }),
    );

    expect(inputOf(page(), 'Apollo ID').value).toBe('APM0012345');

    editor()['form'].controls.apolloId.setValue('APM0099999');
    editor()['form'].markAsDirty();
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/products/1' });
    expect(request.request.body.apolloId).toBe('APM0099999');
    request.flush(product({ apolloId: 'APM0099999' }));
    await fixture.whenStable();
  });

  it('lets its services read their sources once the generic user of Bitbucket is set up', async () => {
    await edit([service()]);

    expect(editor()['autofill']()).toBe(true);
  });

  it('leaves the Jenkins agents of a stored product to its pipelines', async () => {
    await edit();

    expect(fieldOf(page(), 'Jenkins agents')).toBeNull();

    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/products/1' });
    expect(request.request.body).not.toHaveProperty('agentLabels');
    request.flush(product());
    await fixture.whenStable();
  });
});
