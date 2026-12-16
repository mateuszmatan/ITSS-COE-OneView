import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  Injector,
  OnInit,
  afterNextRender,
  computed,
  inject,
  input,
  signal,
  viewChildren,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { Dialog } from '@angular/cdk/dialog';
import { ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import {
  Observable,
  catchError,
  debounceTime,
  distinctUntilChanged,
  filter,
  finalize,
  forkJoin,
  map,
  of,
  switchMap,
} from 'rxjs';
import { BitbucketAutomationApi, PipelinesApi, ProductsApi, SettingsApi } from '../core/api';
import { errorMessage, fieldProblems } from '@common/core/errors';
import { Department, GlobalSettings, PipelineType, Product } from '../core/models';
import { ADMIN, ADMIN_PRODUCTS, SELF_SERVICE, adminProduct } from '../core/sections';
import { Notifier } from '@common/core/notifier';
import { HasUnsavedChanges } from '@common/core/unsaved-changes';
import { ConfirmDialogData, askToConfirm } from '@common/shared/confirm-dialog';
import { Field, Fields, area, choice, line, mono } from '@common/shared/fields';
import {
  VALUES_NOT_ACCEPTED,
  moveItem,
  removeItem,
  revalidateAll,
} from '@common/shared/form-controls';
import { CountedPipe } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading, OvSpinner } from '@common/ui/loading';
import { PANEL } from '@common/ui/panel';
import { TARGET_LABELS, TOOL_LABELS } from '../shared/build-options';
import {
  APOLLO_ID_HELP,
  ServiceForm,
  applyProductProblems,
  createProductForm,
  dvApplication,
  firstServiceWithProblem,
  formChangesDatabase,
  patchProduct,
  toProductRequest,
  withDatabaseRules,
} from './product-form-model';
import { RUN_IN_ORDER, buildBefore } from './jenkinsfile';
import { NamedProduct, ProductNameDialog, ProductNameDialogData } from './product-name-dialog';
import { ServiceFields } from './service-fields';
import { DepartmentsApi } from '@common/core/api';
import { FieldProblem } from '@common/core/models';

const productFields = (departments: readonly Department[]): Field[] => [
  mono('code', 'Code', '', 3, {
    placeholder: 'CERT',
    maxLength: 50,
    hint: 'The short unique name used in job names and reports, for example PAYHUB',
    help: "Two to 50 upper case letters, digits, '-' or '_', starting with a letter.",
    error: "Start with a letter; use A-Z, 0-9, '-' or '_'",
  }),
  line('name', 'Name', '', 5, {
    placeholder: 'CertScanner',
    help: 'The full name of the product as the portal shows it. No other product may use it.',
  }),
  choice(
    'departmentId',
    'Business Service',
    departments.map(({ id, name }) => ({ value: id, label: name })),
    '',
    4,
    { help: 'The business service the product belongs to. The portal groups products by it.' },
  ),
  line('ownerTeam', 'Owner team', '', 4, {
    placeholder: 'Security Engineering',
    help: 'The team that looks after the product. Shown in the product list, on the product page and in Pipeline Monitoring, where products can also be searched by it.',
  }),
  area('description', 'Description', '', 8, {
    placeholder: 'What the product does and who uses it',
    help: 'Shown in the product list and on the product page of the portal.',
  }),
  line('contactEmail', 'Contact e-mail', '', 4, {
    placeholder: 'team@bbh.com',
    type: 'email',
    help: 'Where the DevSecOps team can reach the owners of the product; shown as a mail link on the product page. A team mailbox is preferable to a personal address.',
  }),
  mono('apolloId', 'Apollo ID', '', 4, {
    placeholder: 'APM0012345',
    help: APOLLO_ID_HELP,
  }),
];

@Component({
  selector: 'ov-product-editor',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    PANEL,
    OvLoading,
    OvSpinner,
    LoadError,
    CountedPipe,
    Fields,
    ServiceFields,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './product-editor.html',
  styleUrl: './product-editor.scss',
})
export class ProductEditor implements OnInit, HasUnsavedChanges {
  readonly id = input<string>();
  readonly department = input<string>();

  private readonly products = inject(ProductsApi);
  private readonly departmentsApi = inject(DepartmentsApi);
  private readonly pipelines = inject(PipelinesApi);
  private readonly settingsApi = inject(SettingsApi);
  private readonly router = inject(Router);
  private readonly notifier = inject(Notifier);
  private readonly dialog = inject(Dialog);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly form = createProductForm();
  protected readonly product = signal<Product | null>(null);
  protected readonly settings = signal<GlobalSettings | null>(null);
  protected readonly autofill = toSignal(inject(BitbucketAutomationApi).ready(), {
    initialValue: null,
  });
  protected readonly departments = signal<Department[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadError = signal<{ what: string; error: unknown } | null>(null);
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);
  protected readonly unmatchedProblems = signal<FieldProblem[]>([]);
  protected readonly submitted = signal(false);
  protected readonly expanded = signal<number | null>(null);

  private readonly formEvent = toSignal(this.form.events);
  protected readonly services = computed<ServiceForm[]>(() => {
    this.formEvent();
    return [...this.form.controls.services.controls];
  });
  private readonly serviceFields = viewChildren(ServiceFields);

  private readonly pipelineCounts = signal(new Map<number, number>());
  private saved = false;
  private generatedCode = '';

  protected readonly productFields = computed(() => productFields(this.departments()));
  protected readonly selfService = SELF_SERVICE;
  protected readonly section = ADMIN;
  protected readonly tab = ADMIN_PRODUCTS;
  protected readonly adminProduct = adminProduct;
  protected readonly toolLabels = TOOL_LABELS;
  protected readonly targetLabels = TARGET_LABELS;

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    const id = this.id();
    this.loading.set(true);
    this.loadError.set(null);
    if (id === undefined) {
      this.departmentsApi
        .list<Department>()
        .pipe(
          switchMap((departments) => {
            this.departments.set(departments);
            return this.dialog.open<NamedProduct, ProductNameDialogData, ProductNameDialog>(
              ProductNameDialog,
              { data: { departments, departmentId: Number(this.department()) || null } },
            ).closed;
          }),
          switchMap((named) =>
            named
              ? this.suggestCode(named.name).pipe(map((code) => ({ ...named, code })))
              : of(null),
          ),
          finalize(() => this.loading.set(false)),
          takeUntilDestroyed(this.destroyRef),
        )
        .subscribe({
          next: (started) => {
            if (!started) {
              this.router.navigate([ADMIN_PRODUCTS.path]);
              return;
            }
            this.generatedCode = started.code;
            this.form.patchValue({
              name: started.name,
              code: started.code,
              departmentId: started.departmentId,
            });
            this.form.markAsPristine();
            this.followNameWithCode();
          },
          error: (error) => this.loadError.set({ what: 'The business services', error }),
        });
      return;
    }
    forkJoin({
      product: this.products.get(Number(id)),
      pipelines: this.pipelines.listForProduct(Number(id)),
      settings: this.loadSettings(),
      departments: this.departmentsApi.list<Department>(),
    })
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ product, pipelines, settings, departments }) => {
          this.settings.set(settings);
          patchProduct(this.form, product);
          const types = new Map(
            pipelines.map((service) => [
              service.serviceId,
              service.pipelines.map(({ type }) => type),
            ]),
          );
          this.form.controls.services.controls.forEach((service) =>
            this.withPipelines(service, types.get(service.controls.id.value!) ?? []),
          );
          this.form.controls.services.controls
            .filter((service) => service.invalid)
            .forEach((service) => service.markAllAsTouched());
          this.form.markAsPristine();
          this.product.set(product);
          this.departments.set(departments);
          this.pipelineCounts.set(
            new Map(pipelines.map((service) => [service.serviceId, service.pipelines.length])),
          );
          this.expanded.set(product.services.length === 1 ? 0 : null);
        },
        error: (error) => this.loadError.set({ what: 'The product', error }),
      });
  }

  hasUnsavedChanges(): boolean {
    return !this.saved && this.form.dirty;
  }

  protected readonly changesDatabase = formChangesDatabase;

  protected pipelinesOf(service: ServiceForm): number {
    const id = service.controls.id.value;
    return id === null ? 0 : (this.pipelineCounts().get(id) ?? 0);
  }

  protected orderNote(index: number): string | null {
    const services = this.services().map(({ controls }) => ({
      name: controls.name.value.trim(),
      tool: controls.build.controls.tool.value,
      repositoryUrl: controls.scm.controls.repositoryUrl.value,
    }));
    const build = buildBefore(services, index);
    return build && `Move this service up, before ${build}: ${RUN_IN_ORDER}.`;
  }

  protected showsErrors(service: ServiceForm): boolean {
    return service.invalid && (service.touched || this.submitted());
  }

  protected move(index: number, offset: -1 | 1): void {
    const target = index + offset;
    moveItem(this.form.controls.services, index, target);
    if (this.expanded() === index) {
      this.expanded.set(target);
    } else if (this.expanded() === target) {
      this.expanded.set(index);
    }
  }

  protected remove(index: number): void {
    const service = this.form.controls.services.at(index);
    const pipelines = this.pipelinesOf(service);
    const data: ConfirmDialogData = {
      title: `Remove the service ${service.controls.name.value}?`,
      message: pipelines
        ? `Saving the product deletes the service's ${pipelines === 1 ? 'pipeline' : `${pipelines} pipelines`} and keys. ` +
          'The Jenkins jobs that use those keys stop working.'
        : 'The service is removed when you save the product.',
      confirmLabel: 'Remove service',
      danger: true,
    };
    askToConfirm(this.dialog, data).subscribe((confirmed) => confirmed && this.removeAt(index));
  }

  protected panelToggled(index: number, open: boolean): void {
    if (open) {
      this.expanded.set(index);
    } else if (this.expanded() === index) {
      this.expanded.set(null);
    }
  }

  protected save(): void {
    this.submitted.set(true);
    this.saveError.set(null);
    this.unmatchedProblems.set([]);
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.saveError.set('Some fields need your attention.');
      this.revealProblem(
        this.form.controls.services.controls.findIndex((service) => service.invalid),
      );
      return;
    }
    const stored = this.product();
    const request = toProductRequest(this.form, stored?.version ?? null);
    this.saving.set(true);
    (stored ? this.products.update(stored.id, request) : this.products.create(request))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (product) => {
          this.saved = true;
          this.notifier.success(
            stored
              ? `${product.name} saved. Its pipelines get the new settings the next time they run.`
              : `${product.name} added. Add its services and pipelines in ${SELF_SERVICE.label}.`,
          );
          this.router.navigate(adminProduct(product.id));
        },
        error: (error) => this.showSaveError(error),
      });
  }

  protected cancel(): void {
    const stored = this.product();
    this.router.navigate(stored ? adminProduct(stored.id) : [ADMIN_PRODUCTS.path]);
  }

  private showSaveError(error: unknown): void {
    const problems = fieldProblems(error);
    if (problems.length === 0) {
      this.saveError.set(`The product could not be saved. ${errorMessage(error)}`);
      return;
    }
    this.unmatchedProblems.set(applyProductProblems(this.form, problems));
    this.saveError.set(VALUES_NOT_ACCEPTED);
    this.revealProblem(firstServiceWithProblem(problems));
  }

  private revealProblem(serviceIndex: number | null): void {
    const service =
      serviceIndex !== null && serviceIndex >= 0
        ? this.form.controls.services.at(serviceIndex)
        : null;
    if (service) {
      this.expanded.set(serviceIndex);
      this.serviceFields()
        .find((fields) => fields.form() === service)
        ?.revealFirstProblem();
    }
    afterNextRender(
      () => {
        const field = document.querySelector(
          '.product-fields .ov-form-field.has-error, .ov-panel.expanded .ov-form-field.has-error',
        );
        field?.scrollIntoView?.({ behavior: 'smooth', block: 'center' });
      },
      { injector: this.injector },
    );
  }

  private withPipelines(service: ServiceForm, types: readonly PipelineType[]): ServiceForm {
    if (types.includes('FULL')) {
      service.controls.urbanCodeApplications.addValidators(dvApplication);
      service.controls.urbanCodeApplications.updateValueAndValidity();
    }
    return withDatabaseRules(service, this.settings(), types);
  }

  private followNameWithCode(): void {
    const code = this.form.controls.code;
    this.form.controls.name.valueChanges
      .pipe(
        map((name) => name.trim()),
        debounceTime(300),
        distinctUntilChanged(),
        filter((name) => name !== '' && code.value === this.generatedCode),
        switchMap((name) => this.suggestCode(name)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((suggested) => {
        if (suggested && code.value === this.generatedCode) {
          this.generatedCode = suggested;
          code.setValue(suggested);
        }
      });
  }

  private suggestCode(name: string): Observable<string> {
    return this.products.suggestCode(name).pipe(catchError(() => of('')));
  }

  private loadSettings(): Observable<GlobalSettings | null> {
    return this.settingsApi.get().pipe(catchError(() => of(null)));
  }

  private removeAt(index: number): void {
    removeItem(this.form.controls.services, index);
    const expanded = this.expanded();
    if (expanded === index) {
      this.expanded.set(null);
    } else if (expanded !== null && expanded > index) {
      this.expanded.set(expanded - 1);
    }
  }
}
