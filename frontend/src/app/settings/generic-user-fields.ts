import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { max, optional, text } from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { GenericUserAccount, GenericUserAccountRequest } from '../core/models';
import { matching } from '../shared/database-rules';

export interface GenericUserControls {
  genericUser: FormControl<string>;
  oisHost: FormControl<string>;
  oisApiKey: FormControl<string>;
}

/** The controls of a generic user, for the form of the page that sets it up. */
export function genericUserControls(): GenericUserControls {
  return {
    genericUser: text('', max(200)),
    oisHost: text(
      '',
      max(255),
      matching(/^[A-Za-z0-9.-]+(:\d{1,5})?$/, 'Give a host name, without https://'),
    ),
    oisApiKey: text('', max(500)),
  };
}

/** What the controls show for a stored generic user: the OIS API key is never sent back, so it is empty. */
export function genericUserValue(stored: GenericUserAccount) {
  return { genericUser: stored.genericUser ?? '', oisHost: stored.oisHost ?? '', oisApiKey: '' };
}

/** The generic user as it is saved: an empty OIS API key is sent as none, so that the stored one stays. */
export function genericUserRequest(
  version: number,
  value: { genericUser: string; oisHost: string; oisApiKey: string },
): GenericUserAccountRequest {
  return {
    version,
    genericUser: optional(value.genericUser),
    oisHost: optional(value.oisHost),
    oisApiKey: optional(value.oisApiKey),
  };
}

/**
 * The fields of a generic user and of the OIS secret it signs in with. The secret itself is never
 * entered or stored: OneView fetches it from OIS for every request.
 */
@Component({
  selector: 'ov-generic-user-fields',
  imports: [ReactiveFormsModule, FORM_FIELD],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="fields">
      <ov-form-field [help]="userHelp()">
        <ov-label>Generic user</ov-label>
        <input ovInput [formControl]="controls().genericUser" autocomplete="off" />
        <ov-hint>Empty turns the automation off and removes the OIS API key</ov-hint>
        <ov-error>{{ errorText(controls().genericUser) }}</ov-error>
      </ov-form-field>
      <ov-form-field
        help="The host of the OIS appliance OneView asks for the secret, for example the OIS of the QC environment."
      >
        <ov-label>OIS host</ov-label>
        <input ovInput [formControl]="controls().oisHost" placeholder="oisapi.bbh.com" />
        <ov-hint>Host name only; add :port when OIS does not listen on 443</ov-hint>
        <ov-error>{{ errorText(controls().oisHost) }}</ov-error>
      </ov-form-field>
      <ov-form-field
        help="The application-to-application (A2A) API key that OIS issued for the secret of the generic user. It is never shown again."
      >
        <ov-label>OIS API key</ov-label>
        <input
          ovInput
          type="password"
          [formControl]="controls().oisApiKey"
          autocomplete="new-password"
          [placeholder]="oisApiKeySet() ? 'Stored; type to replace it' : ''"
        />
        <ov-hint>{{
          oisApiKeySet() ? 'A key is stored. Leave this empty to keep it.' : 'No key is stored yet'
        }}</ov-hint>
        <ov-error>{{ errorText(controls().oisApiKey) }}</ov-error>
      </ov-form-field>
    </div>
    <p class="section-help">
      OneView never stores the secret of the generic user: it fetches it from OIS with its
      certificate for every request, the way the DevSecOps library fetches its proxy password. The
      certificate is not set here: it belongs to the deployment of OneView, as the SSL bundle
      <code>ois</code> (<code>spring.ssl.bundle</code>).
    </p>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 10px;
    }
  `,
})
export class GenericUserFields {
  readonly controls = input.required<GenericUserControls>();
  /** Whether an OIS API key is stored, which the page never receives. */
  readonly oisApiKeySet = input.required<boolean>();
  /** What the generic user is and which rights it needs in the system it signs in to. */
  readonly userHelp = input.required<string>();

  protected readonly errorText = errorText;
}
