import { ChangeDetectionStrategy, Component, inject, viewChild } from '@angular/core';
import { FormGroup } from '@angular/forms';
import { HasUnsavedChanges } from '@common/core/unsaved-changes';
import { BitbucketAutomationApi } from '../core/api';
import { SELF_SERVICE } from '../core/sections';
import { AutomationCard, AutomationEditor } from './automation-card';
import { ConnectionCheckField } from './connection-check';
import {
  GenericUserFields,
  genericUserControls,
  genericUserRequest,
  genericUserValue,
} from './generic-user-fields';

/**
 * Admin, Bitbucket automation: the generic user with which OneView reads the sources of a
 * repository, so that Self-service can fill the settings of a service from them.
 */
@Component({
  selector: 'ov-bitbucket-automation-page',
  imports: [AutomationCard, GenericUserFields, ConnectionCheckField],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-automation-card [editor]="editor">
      <ng-container automationIntro>
        With a generic user, {{ selfService }} reads the sources of a service in Bitbucket and fills
        its settings from them (Read sources / Autofill). OneView only reads: it never changes a
        repository. Without a generic user the autofill is switched off and people enter the
        settings themselves.
      </ng-container>

      <h3>Generic user and its secret</h3>
      <ov-generic-user-fields
        [controls]="form.controls"
        [oisApiKeySet]="editor.value()?.oisApiKeySet ?? false"
        userHelp="The technical account OneView signs in with to Bitbucket. It needs read access to the repositories whose sources Self-service reads."
      />

      <ng-container automationCheck>
        <p class="section-help">
          Fetches the secret from OIS and reads a repository with it. It changes nothing. Save your
          changes first: the check uses what is stored.
        </p>
        <ov-connection-check
          label="Repository address"
          help="A Bitbucket repository the generic user should be able to read, as the browser shows it."
          placeholder="https://bitbucket.bbh.com/projects/KEY/repos/name"
          [ready]="(editor.value()?.ready ?? false) && !form.dirty"
          [run]="check"
        />
      </ng-container>
    </ov-automation-card>
  `,
})
export class BitbucketAutomationPage implements HasUnsavedChanges {
  private readonly api = inject(BitbucketAutomationApi);
  private readonly connection = viewChild(ConnectionCheckField);

  protected readonly selfService = SELF_SERVICE.label;
  protected readonly form = new FormGroup(genericUserControls());
  protected readonly editor = new AutomationEditor({
    name: 'Bitbucket automation',
    purpose: 'read Bitbucket repositories',
    form: this.form,
    load: () => this.api.get(),
    update: (request) => this.api.update(request),
    shown: genericUserValue,
    request: (version: number) => genericUserRequest(version, this.form.getRawValue()),
    saved: () => this.connection()?.clear(),
  });
  protected readonly check = (repositoryUrl: string) => this.api.check(repositoryUrl);

  hasUnsavedChanges(): boolean {
    return this.editor.hasUnsavedChanges();
  }
}
