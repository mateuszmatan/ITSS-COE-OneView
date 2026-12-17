import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { fieldOf, inputOf, text, unexplained } from '@common/testing/dom';
import {
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  reportView,
} from '../testing/fixtures';
import {
  AgileUploadDialog,
  AgileUploadDialogData,
  REPORT_FILE_ACCEPT,
  uploadIntro,
} from './agile-upload-dialog';

const UPLOAD = '/api/agile/assessments/40/reports';
const reviewed = assessmentView({ stage: 'UNDER_REVIEW', reports: 0 });
const settings = agileProductDashboard().settings;

describe('AgileUploadDialog', () => {
  let fixture: ComponentFixture<AgileUploadDialog>;
  let http: HttpTestingController;
  const close = vi.fn();

  async function open() {
    TestBed.configureTestingModule({
      imports: [AgileUploadDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: {
            assessment: reviewed,
            productName: 'CertScanner',
            settings,
          } satisfies AgileUploadDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileUploadDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const picker = () => page().querySelector<HTMLInputElement>('input[type=file]')!;
  const problem = () => text(page().querySelector('.file-problem'));

  function fileOf(name: string, size: number, type = '') {
    const file = new File(['%PDF'], name, { type });
    Object.defineProperty(file, 'size', { value: size });
    return file;
  }

  async function choose(file: File | null) {
    Object.defineProperty(picker(), 'files', {
      configurable: true,
      value: { item: () => file, length: file ? 1 : 0 },
    });
    picker().dispatchEvent(new Event('change'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('says what the first upload does and which files are taken', async () => {
    await open();

    expect(text(page().querySelector('h2'))).toBe('Upload final report');
    expect(text(page().querySelector('.intro'))).toBe(
      'The first final report completes the assessment of CertScanner. The assessment is then valid for 6 months (provisional, pending confirmation).',
    );
    expect(picker().accept).toBe(REPORT_FILE_ACCEPT);
    expect(REPORT_FILE_ACCEPT).toBe('.pdf,.pptx,.docx,.xlsx');
    expect(text(fieldOf(page(), 'Final report')?.querySelector('ov-hint'))).toBe(
      'PDF, PowerPoint (.pptx), Word (.docx) or Excel (.xlsx), at most 20 MB',
    );
    expect(unexplained(page())).toEqual([]);
    expect(page().querySelector('.file-problem')).toBeNull();
  });

  it('asks for a file before anything is sent', async () => {
    await open();

    await submit();

    http.expectNone(UPLOAD);
    expect(problem()).toBe('Choose the file of the final report.');
  });

  it('refuses another type of file and a file over 20 MB as soon as it is chosen', async () => {
    await open();

    await choose(fileOf('report.doc', 1000));
    expect(problem()).toBe('Choose a PDF, PowerPoint (.pptx), Word (.docx) or Excel (.xlsx) file.');
    expect(picker().classList).toContain('is-invalid');

    await choose(fileOf('report.pdf', 21 * 1024 * 1024));
    expect(problem()).toBe('The file has 21.0 MB; a final report may have at most 20 MB.');
    await submit();
    http.expectNone(UPLOAD);

    await choose(fileOf('report.pdf', 0));
    expect(problem()).toBe('The file is empty.');
  });

  it('uploads the chosen file with the note and closes with the stored report', async () => {
    await open();
    const file = fileOf('Cert Squad - final report.pdf', 482133, 'application/pdf');

    await choose(file);
    expect(text(page().querySelector('.chosen'))).toBe('Cert Squad - final report.pdf, 471 kB');
    expect(page().querySelector('.file-problem')).toBeNull();
    const note = inputOf(page(), 'Note');
    note.value = ' Reviewed with the team. ';
    note.dispatchEvent(new Event('input'));
    await submit();

    const request = http.expectOne({ method: 'POST', url: UPLOAD });
    const body = request.request.body as FormData;
    expect((body.get('file') as File).name).toBe('Cert Squad - final report.pdf');
    expect(body.get('note')).toBe('Reviewed with the team.');
    request.flush(reportView(), { status: 201, statusText: 'Created' });
    expect(close).toHaveBeenCalledWith(reportView());
  });

  it('shows the reason of the portal at the file and other reasons below', async () => {
    await open();
    await choose(fileOf('report.pdf', 1000));

    await submit();
    http.expectOne(UPLOAD).flush(
      {
        detail: 'Validation failed',
        errors: [{ field: 'file', message: 'The file is not a PDF document.' }],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(problem()).toBe('The file is not a PDF document.');
    expect(text(page().querySelector('.banner.danger'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );

    await choose(fileOf('other.pdf', 1000));
    expect(page().querySelector('.file-problem')).toBeNull();

    await submit();
    http
      .expectOne(UPLOAD)
      .flush(
        { detail: 'A final report is uploaded once the report is requested.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();
    expect(text(page().querySelector('.banner.danger'))).toBe(
      'A final report is uploaded once the report is requested.',
    );
    expect(close).not.toHaveBeenCalled();
  });
});

describe('uploadIntro', () => {
  it('names a later upload a new version and drops the mark once the validity is confirmed', () => {
    expect(
      uploadIntro({ assessment: completedAssessment(), productName: 'CertScanner', settings }),
    ).toBe(
      'The file is added to the final reports of CertScanner as a new version. The earlier versions stay in the history.',
    );
    expect(
      uploadIntro({
        assessment: reviewed,
        productName: 'CertScanner',
        settings: { ...settings, validityConfirmed: true, validityMonths: 12 },
      }),
    ).toBe(
      'The first final report completes the assessment of CertScanner. The assessment is then valid for 12 months.',
    );
  });
});
