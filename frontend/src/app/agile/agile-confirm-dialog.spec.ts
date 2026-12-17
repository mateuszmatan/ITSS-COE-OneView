import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { buttonOf, text } from '@common/testing/dom';
import { AgileConfirmDialog, AgileConfirmDialogData } from './agile-confirm-dialog';

describe('AgileConfirmDialog', () => {
  let fixture: ComponentFixture<AgileConfirmDialog>;
  const close = vi.fn();

  async function open(data: Partial<AgileConfirmDialogData> = {}) {
    TestBed.configureTestingModule({
      imports: [AgileConfirmDialog],
      providers: [
        {
          provide: DIALOG_DATA,
          useValue: {
            title: 'Remove participant',
            message: 'Dev One is taken off the people invited.',
            confirmLabel: 'Remove',
            keepLabel: 'Keep the invitation',
            danger: true,
            run: () => of(null),
            ...data,
          } satisfies AgileConfirmDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    fixture = TestBed.createComponent(AgileConfirmDialog);
    await fixture.whenStable();
  }

  afterEach(() => close.mockReset());

  const page = () => fixture.nativeElement as HTMLElement;
  const confirm = () => page().querySelector<HTMLButtonElement>('button.confirm')!;

  it('says what happens with the words of the action', async () => {
    await open();

    expect(text(page().querySelector('h2'))).toBe('Remove participant');
    expect(text(page().querySelector('.message'))).toBe('Dev One is taken off the people invited.');
    expect(text(confirm())).toBe('Remove');
    expect(confirm().classList).toContain('btn-danger');
    expect(buttonOf(page(), 'Keep the invitation')).toBeDefined();
  });

  it('runs the action and closes only once it is done', async () => {
    const done = new Subject<void>();
    const run = vi.fn(() => done);
    await open({ run, danger: false });
    expect(confirm().classList).toContain('btn-primary');

    confirm().click();
    fixture.detectChanges();

    expect(run).toHaveBeenCalledTimes(1);
    expect(confirm().disabled).toBe(true);
    expect(close).not.toHaveBeenCalled();
    confirm().click();
    expect(run).toHaveBeenCalledTimes(1);

    done.next();
    done.complete();
    await fixture.whenStable();
    expect(close).toHaveBeenCalledWith(true);
  });

  it('stays open and shows the answer of the portal when the action fails', async () => {
    await open({
      run: () =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 400,
              error: { detail: 'The version is required.' },
            }),
        ),
    });

    confirm().click();
    await fixture.whenStable();

    expect(close).not.toHaveBeenCalled();
    expect(text(page().querySelector('.banner.danger'))).toBe('The version is required.');
    expect(confirm().disabled).toBe(false);
  });

  it('stays open on a conflict when the page it came from is not reloaded on a conflict', async () => {
    await open({
      run: () =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 409,
              error: { detail: 'The category has questions; move or delete them first.' },
            }),
        ),
    });

    confirm().click();
    await fixture.whenStable();

    expect(close).not.toHaveBeenCalled();
    expect(text(page().querySelector('.banner.danger'))).toBe(
      'The category has questions; move or delete them first.',
    );
  });

  it('closes as stale when the action was refused because the assessment changed meanwhile', async () => {
    await open({
      reloadsOnConflict: true,
      run: () =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 409,
              error: {
                detail: 'Invitations are taken back only while the assessment is in progress.',
              },
            }),
        ),
    });

    confirm().click();
    await fixture.whenStable();

    expect(close).toHaveBeenCalledWith({
      stale:
        'Invitations are taken back only while the assessment is in progress. The page now shows the current state of the assessment.',
    });
  });

  it('closes without running anything when the user keeps it', async () => {
    const run = vi.fn(() => of(null));
    await open({ run });

    buttonOf(page(), 'Keep the invitation').click();

    expect(run).not.toHaveBeenCalled();
    expect(close).toHaveBeenCalledTimes(1);
    expect(close.mock.calls[0][0]).not.toBe(true);
  });
});
