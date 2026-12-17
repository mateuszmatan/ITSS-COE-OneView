import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { firstValueFrom, of, throwError } from 'rxjs';
import { text } from '@common/testing/dom';
import { AgileDocuments, downloadFailure, fetched, openFile, saveFile } from './agile-downloads';

describe('saving and opening files', () => {
  const original = { createObjectURL: URL.createObjectURL, revokeObjectURL: URL.revokeObjectURL };
  let create: ReturnType<typeof vi.fn<(blob: Blob) => string>>;
  let revoke: ReturnType<typeof vi.fn<(url: string) => void>>;
  const file = { fileName: 'Cert Squad - final report.pdf', content: new Blob(['%PDF']) };

  beforeEach(() => {
    vi.useFakeTimers();
    create = vi.fn<(blob: Blob) => string>(() => 'blob:report');
    revoke = vi.fn<(url: string) => void>();
    Object.assign(URL, { createObjectURL: create, revokeObjectURL: revoke });
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    Object.assign(URL, original);
  });

  it('saves a file under the name of the answer and frees its address afterwards', () => {
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});

    saveFile(file);

    const link = click.mock.contexts[0] as HTMLAnchorElement;
    expect(create).toHaveBeenCalledWith(file.content);
    expect(link.download).toBe('Cert Squad - final report.pdf');
    expect(link.href).toBe('blob:report');
    expect(link.isConnected).toBe(false);
    expect(revoke).not.toHaveBeenCalled();
    vi.runAllTimers();
    expect(revoke).toHaveBeenCalledWith('blob:report');
  });

  it('opens a file in a new tab without access back to the page', () => {
    const tab = { opener: window } as unknown as Window;
    const open = vi.spyOn(window, 'open').mockReturnValue(tab);

    expect(openFile(file)).toBe(true);

    expect(open).toHaveBeenCalledWith('blob:report', '_blank');
    expect(tab.opener).toBeNull();
  });

  it('saves the file when the browser blocks the new tab', () => {
    vi.spyOn(window, 'open').mockReturnValue(null);
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});

    expect(openFile(file)).toBe(false);

    expect(click).toHaveBeenCalledTimes(1);
    expect(revoke).toHaveBeenCalledWith('blob:report');
  });
});

describe('downloadFailure', () => {
  it('reads the reason of the portal from the body of a refused download', async () => {
    const error = new HttpErrorResponse({
      status: 409,
      statusText: 'Conflict',
      error: new Blob(
        [
          JSON.stringify({
            detail:
              'The drafts are prepared once at least 70% of the invited people have responded.',
          }),
        ],
        { type: 'application/problem+json' },
      ),
    });

    expect(await firstValueFrom(downloadFailure(error))).toBe(
      'The drafts are prepared once at least 70% of the invited people have responded.',
    );
  });

  it('falls back to the general message', async () => {
    expect(await firstValueFrom(downloadFailure(new Error('Offline')))).toBe('Offline');
  });

  it('hands the file over and answers no failure when the download works', async () => {
    const use = vi.fn();
    const file = { fileName: 'a.xlsx', content: new Blob() };

    expect(await firstValueFrom(fetched(of(file), use))).toBeNull();
    expect(use).toHaveBeenCalledWith(file);
    expect(
      await firstValueFrom(
        fetched(
          throwError(() => new Error('Broken')),
          use,
        ),
      ),
    ).toBe('Broken');
  });
});

describe('AgileDocuments', () => {
  let fixture: ComponentFixture<AgileDocuments>;
  let http: HttpTestingController;
  const original = { createObjectURL: URL.createObjectURL, revokeObjectURL: URL.revokeObjectURL };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileDocuments);
    fixture.componentRef.setInput('assessmentId', 40);
    Object.assign(URL, { createObjectURL: vi.fn(() => 'blob:draft'), revokeObjectURL: vi.fn() });
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
    Object.assign(URL, original);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const buttons = () => [...page().querySelectorAll<HTMLButtonElement>('button.document')];

  it('offers the three drafts by what they are', async () => {
    await fixture.whenStable();

    expect(page().querySelector('[role=group]')?.getAttribute('aria-label')).toBe(
      'Generated drafts',
    );
    expect(buttons().map(text)).toEqual([
      'Processed data (Excel)',
      'Summary brief draft (Word)',
      'Report draft (PowerPoint)',
    ]);
    expect(buttons().map((button) => button.className)).toEqual([
      'btn btn-outline-primary document xlsx',
      'btn btn-outline-primary document docx',
      'btn btn-outline-primary document pptx',
    ]);
    expect(page().querySelector('.reason')).toBeNull();
  });

  it('keeps the drafts back with the visible reason', async () => {
    fixture.componentRef.setInput(
      'blocked',
      'You need the permission View reports for CertScanner.',
    );
    await fixture.whenStable();

    expect(buttons().every((button) => button.disabled)).toBe(true);
    const reason = page().querySelector<HTMLElement>('.reason')!;
    expect(text(reason)).toBe('You need the permission View reports for CertScanner.');
    expect(buttons()[0].getAttribute('aria-describedby')).toBe(reason.id);
  });

  it('downloads a draft with the file name of the answer, one at a time', async () => {
    fixture.componentRef.setInput('kinds', ['DOCX']);
    await fixture.whenStable();
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});

    buttons()[0].click();
    fixture.detectChanges();
    expect(buttons()[0].disabled).toBe(true);
    http.expectOne('/api/agile/assessments/40/documents/docx').flush(new Blob(['docx']), {
      headers: { 'Content-Disposition': 'attachment; filename="Cert Squad - brief.docx"' },
    });
    await fixture.whenStable();

    expect((click.mock.contexts[0] as HTMLAnchorElement).download).toBe('Cert Squad - brief.docx');
    expect(buttons()[0].disabled).toBe(false);
  });

  it('shows why a draft could not be downloaded', async () => {
    await fixture.whenStable();

    buttons()[2].click();
    http
      .expectOne('/api/agile/assessments/40/documents/pptx')
      .flush(
        new Blob([
          JSON.stringify({ detail: 'You need the permission View reports for CertScanner.' }),
        ]),
        {
          status: 403,
          statusText: 'Forbidden',
        },
      );
    await new Promise<void>((resolve) => setTimeout(resolve, 20));
    await fixture.whenStable();

    expect(text(page().querySelector('.banner.danger'))).toBe(
      'You need the permission View reports for CertScanner.',
    );
  });

  it('names the files by the names of the request preview when given', async () => {
    fixture.componentRef.setInput('names', [{ kind: 'XLSX', fileName: 'Cert Squad - data.xlsx' }]);
    fixture.componentRef.setInput('label', 'Attachments');
    await fixture.whenStable();

    expect(buttons().map(text)).toEqual([
      'Cert Squad - data.xlsx',
      'Summary brief draft (Word)',
      'Report draft (PowerPoint)',
    ]);
    expect(page().querySelector('[role=group]')?.getAttribute('aria-label')).toBe('Attachments');
  });
});
