import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, inputOf, text, toast, unexplained } from '@common/testing/dom';
import { bitbucketAutomation, noBitbucketAutomation } from '../testing/fixtures';
import { BitbucketAutomationPage } from './bitbucket-automation-page';

describe('BitbucketAutomationPage', () => {
  const REPOSITORY = 'https://bitbucket.bbh.com/projects/PAY/repos/payments-api';
  let fixture: ComponentFixture<BitbucketAutomationPage>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [BitbucketAutomationPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(BitbucketAutomationPage);
  });

  afterEach(() => http.verify());

  const page = () => fixture.nativeElement as HTMLElement;
  const state = () => text(page().querySelector('[data-testid=automation-state]'));
  const result = () => page().querySelector('[data-testid=check-result]')!;

  async function load(stored = bitbucketAutomation()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/bitbucket-automation' }).flush(stored);
    await fixture.whenStable();
  }

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('says what is still needed before OneView reads Bitbucket, and explains every field', async () => {
    await load(noBitbucketAutomation());

    expect(text(page().querySelector('h2'))).toBe('Bitbucket automation');
    expect(state()).toBe('Not set up');
    expect(text(page())).toContain(
      'Still needed before OneView can read Bitbucket repositories by itself: the generic user, the OIS host, the OIS API key.',
    );
    expect(text(page())).toContain('Without a generic user the autofill is switched off');
    expect(text(page())).toContain('No key is stored yet');
    expect(unexplained(page())).toEqual([]);
    expect(buttonOf(page(), 'Check the connection').disabled).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('shows the stored generic user without the OIS API key', async () => {
    await load();

    expect(state()).toBe('Ready');
    expect(inputOf(page(), 'Generic user').value).toBe('svc-oneview-bitbucket');
    expect(inputOf(page(), 'OIS host').value).toBe('ois-qc.bbh.com');
    expect(inputOf(page(), 'OIS API key').value).toBe('');
    expect(inputOf(page(), 'OIS API key').type).toBe('password');
    expect(text(page())).toContain('A key is stored. Leave this empty to keep it.');
    expect(text(page())).not.toContain('Still needed');
  });

  it('saves what was typed, an empty API key as none so that the stored one stays', async () => {
    await load();
    await type('Generic user', ' svc-reader ');
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(true);
    expect(buttonOf(page(), 'Check the connection').disabled).toBe(true);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/bitbucket-automation' });
    expect(request.request.body).toEqual({
      version: 1,
      genericUser: 'svc-reader',
      oisHost: 'ois-qc.bbh.com',
      oisApiKey: null,
    });
    request.flush(bitbucketAutomation({ version: 2, genericUser: 'svc-reader' }));
    await fixture.whenStable();

    expect(text(toast())).toContain(
      'Bitbucket automation saved. OneView can now read Bitbucket repositories by itself.',
    );
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('says that OneView does not read by itself after the generic user is removed', async () => {
    await load();
    await type('Generic user', '');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/bitbucket-automation' })
      .flush({ ...noBitbucketAutomation(), version: 2 });
    await fixture.whenStable();

    expect(text(toast())).toContain(
      'It is not complete yet, so OneView cannot read Bitbucket repositories by itself.',
    );
    expect(state()).toBe('Not set up');
  });

  it('does not send a host that is an address, and shows what the server refuses on its field', async () => {
    await load();
    await type('OIS host', 'https://ois-qc.bbh.com');
    await submit();
    expect(text(page())).toContain('Give a host name, without https://');

    await type('OIS host', 'ois-qc.bbh.com');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/bitbucket-automation' })
      .flush(
        { errors: [{ field: 'oisHost', message: 'is not a host OneView may ask' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text(page())).toContain('is not a host OneView may ask');
  });

  it('tells when someone else saved in the meantime, and discards on request', async () => {
    await load();
    await type('Generic user', 'svc-other');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/bitbucket-automation' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(text(page())).toContain('Someone else saved the Bitbucket automation');

    buttonOf(page(), 'Discard changes').click();
    await fixture.whenStable();

    expect(inputOf(page(), 'Generic user').value).toBe('svc-oneview-bitbucket');
    expect(text(page())).not.toContain('Someone else saved');
  });

  it('reads a repository with what is stored and shows the answer', async () => {
    await load();
    await type('Repository address', REPOSITORY);
    buttonOf(page(), 'Check the connection').click();
    const check = http.expectOne('/api/bitbucket-automation/check');
    expect(check.request.body).toEqual({ repositoryUrl: REPOSITORY });
    check.flush({
      ok: true,
      message: 'OIS gave the secret and Bitbucket let the generic user read.',
    });
    await fixture.whenStable();

    expect(text(result())).toBe('OIS gave the secret and Bitbucket let the generic user read.');
    expect(result().classList.contains('success')).toBe(true);
  });

  it('asks for a repository first, refuses what is no address and says so when the check itself fails', async () => {
    await load();
    buttonOf(page(), 'Check the connection').click();
    await fixture.whenStable();
    expect(text(result())).toBe('Enter an address first.');

    await type('Repository address', 'PAY/payments-api');
    buttonOf(page(), 'Check the connection').click();
    await fixture.whenStable();
    expect(text(page())).toContain('Give an address that starts with http:// or https://');

    await type('Repository address', REPOSITORY);
    buttonOf(page(), 'Check the connection').click();
    http
      .expectOne('/api/bitbucket-automation/check')
      .flush('', { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(text(result())).toBe('OneView could not run the check. Try again in a moment.');
    expect(result().classList.contains('danger')).toBe(true);
  });

  it('offers to load the settings again when they cannot be read', async () => {
    fixture.detectChanges();
    http
      .expectOne('/api/bitbucket-automation')
      .flush('', { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(text(page())).toContain('The Bitbucket automation');
    expect(page().querySelector('form')).toBeNull();
  });
});
