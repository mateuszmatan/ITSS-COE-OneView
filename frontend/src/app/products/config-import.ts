import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { DIALOG_DATA, Dialog } from '@angular/cdk/dialog';
import { FormControl } from '@angular/forms';
import { Observable, finalize, from, map, of, switchMap, throwError } from 'rxjs';
import { ProductsApi } from '../core/api';
import { ImportedService, ServiceDefaults, ServiceRequest } from '../core/models';
import { errorMessage, fieldProblems } from '@common/core/errors';
import { FieldProblem } from '@common/core/models';
import { Notifier } from '@common/core/notifier';
import { joinWords } from '@common/shared/form-controls';
import { capitalized } from '@common/shared/formatting';
import { DIALOG } from '@common/ui/dialog';
import { OvHelp } from '@common/ui/help';
import { CONFIG_FILE, CONFIG_FILE_NAMES, configFileOf } from '../shared/config-file';
import { ServiceForm, createServiceForm } from './product-form-model';

export const MAX_CONFIG_BYTES = 262_144;

export interface ImportedConfig {
  file: string;
  name: string;
  service: Partial<ServiceRequest>;
  notes: FieldProblem[];
  agentLabels: string[] | null;
}

const NOT_IMPORTED = /^not imported\b/i;
const PREFIX = /^(not imported|check)\b[:,]?\s*/i;

export function noteGroups(notes: readonly FieldProblem[]) {
  const group = (title: string, imported: boolean) => ({
    title,
    notes: notes
      .filter((note) => NOT_IMPORTED.test(note.message) !== imported)
      .map((note) => ({ ...note, message: capitalized(note.message.replace(PREFIX, '')) })),
  });
  return [group('Not imported', false), group('Check', true)].filter(
    (candidate) => candidate.notes.length,
  );
}

export function importedServiceForm(
  imported: ImportedConfig,
  defaults: ServiceDefaults | null | undefined,
  typedName = '',
): ServiceForm {
  const form = createServiceForm({ ...imported.service, id: null }, defaults);
  form.controls.name.setValue(typedName.trim() || imported.name);
  return form;
}

export function prefillAgents(
  agents: FormControl<string> | undefined,
  labels: readonly string[] | null,
): void {
  if (agents?.enabled && !agents.dirty && labels?.length) {
    agents.setValue(joinWords(labels, ', '));
  }
}

export interface ServiceChoices {
  services: readonly ImportedService[];
  many: boolean;
}

@Component({
  selector: 'ov-config-service-picker',
  imports: [DIALOG],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Choose the service to import</h2>
    </div>
    <div class="modal-body">
      <p>
        The file describes {{ data.services.length }} services.
        {{ data.many ? 'Import all of them, or choose one.' : 'Choose the one to import.' }}
      </p>
      <div class="choices">
        @if (data.many) {
          <button type="button" class="btn btn-primary" [ovDialogClose]="data.services">
            All {{ data.services.length }} services
          </button>
        }
        @for (service of data.services; track $index) {
          <button type="button" class="btn btn-outline-primary mono" [ovDialogClose]="[service]">
            {{ service.name || 'Unnamed service' }}
          </button>
        }
      </div>
    </div>
    <div class="modal-footer">
      <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
    </div>
  `,
  styles: `
    .modal-body {
      width: min(420px, 80vw);
    }
    p {
      margin: 0 0 10px;
    }
    .choices {
      display: flex;
      flex-direction: column;
      gap: 6px;
    }
  `,
})
export class ConfigServicePicker {
  protected readonly data = inject<ServiceChoices>(DIALOG_DATA);
}

const skippedNotes = (file: File, skipped: readonly File[]): FieldProblem[] =>
  skipped.length
    ? [
        {
          field: '',
          message:
            `check: the import did not read ${skipped.map((f) => f.name).join(', ')}` +
            (file.name === CONFIG_FILE && skipped.some((f) => f.name === CONFIG_FILE_NAMES[1])
              ? `: the DevSecOps library reads ${CONFIG_FILE} when a repository has both`
              : ''),
        },
      ]
    : [];

@Component({
  selector: 'ov-config-import',
  imports: [OvHelp],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'ov-config-import' },
  template: `
    <button
      type="button"
      class="btn btn-outline-primary"
      [disabled]="disabled() || busy()"
      (click)="file.click()"
    >
      Import devsecops_config.yaml
    </button>
    <ov-help
      label="Import devsecops_config.yaml"
      text="Reads a devsecops_config.yaml, a config.yaml (its former name), a configuration the portal rendered or its JSON form. Choose several files, for example both files of a repository, and the import reads devsecops_config.yaml, else config.yaml, as the DevSecOps library does."
    />
    <input
      #file
      type="file"
      accept=".yaml,.yml,.json"
      multiple
      hidden
      aria-label="devsecops_config.yaml or config.yaml to import"
      (change)="read(file)"
    />
  `,
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: 4px;
    }
  `,
})
export class ConfigImport {
  readonly disabled = input(false);
  readonly serviceName = input<string | null>(null);
  readonly many = input(false);
  readonly imported = output<ImportedConfig>();

  private readonly api = inject(ProductsApi);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);

  protected readonly busy = signal(false);

  protected read(input: HTMLInputElement): void {
    const files = Array.from(input.files ?? []);
    input.value = '';
    if (!files.length) {
      return;
    }
    const choice = configFileOf(files);
    if (!choice) {
      this.notifier.error(
        'None of the chosen files is named devsecops_config.yaml or config.yaml. ' +
          'Choose one of them, or a single file of any name.',
      );
      return;
    }
    const { file, skipped } = choice;
    if (file.size > MAX_CONFIG_BYTES) {
      this.notifier.error(`${file.name} is larger than 256 KiB and cannot be imported.`);
      return;
    }
    this.busy.set(true);
    from(file.text())
      .pipe(
        switchMap((content) =>
          this.api.importServiceConfig(content, this.serviceName()?.trim() || null),
        ),
        switchMap((result) =>
          this.choose(result.services).pipe(map((chosen) => ({ result, chosen: chosen ?? [] }))),
        ),
        finalize(() => this.busy.set(false)),
      )
      .subscribe({
        next: ({ result, chosen }) =>
          chosen.forEach((service) =>
            this.imported.emit({
              file: file.name,
              name: service.name ?? '',
              service: service.service,
              notes: [...skippedNotes(file, skipped), ...result.notes, ...service.notes],
              agentLabels: result.pipeline?.agentLabels ?? null,
            }),
          ),
        error: (error) => this.notifier.error(this.failure(file.name, error)),
      });
  }

  private choose(
    services: readonly ImportedService[],
  ): Observable<readonly ImportedService[] | undefined> {
    if (services.length < 2) {
      return services.length
        ? of(services)
        : throwError(() => new Error('The file describes no service.'));
    }
    return this.dialog.open<readonly ImportedService[], ServiceChoices, ConfigServicePicker>(
      ConfigServicePicker,
      { data: { services, many: this.many() } },
    ).closed;
  }

  private failure(file: string, error: unknown): string {
    const problem = fieldProblems(error).find(({ field }) => field === 'content');
    return `${file} could not be imported. ${problem ? `${capitalized(problem.message)}.` : errorMessage(error)}`;
  }
}

@Component({
  selector: 'ov-import-notes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="banner info" role="status">
      <div class="banner-text">
        <strong>
          {{ imported().name || 'The service' }} was imported from {{ imported().file }}.
        </strong>
        @for (group of groups(); track group.title) {
          <h5>{{ group.title }}</h5>
          <ul class="problems">
            @for (note of group.notes; track $index) {
              <li>
                @if (note.field) {
                  <code>{{ note.field }}</code
                  >:
                }
                {{ note.message }}
              </li>
            }
          </ul>
        } @empty {
          Every setting of the file was imported.
        }
      </div>
      <button type="button" class="btn btn-link" (click)="closed.emit()">Dismiss</button>
    </div>
  `,
  styles: `
    .banner {
      align-items: flex-start;
      color: var(--ov-navy);
    }
    h5 {
      margin: 6px 0 2px;
      font-size: 12px;
      font-weight: 600;
    }
    .problems {
      font-size: 12px;
    }
  `,
})
export class ImportNotes {
  readonly imported = input.required<ImportedConfig>();
  readonly closed = output();

  protected readonly groups = computed(() => noteGroups(this.imported().notes));
}
