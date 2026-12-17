import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, choose, optionsOf, text } from '@common/testing/dom';
import { agileAccess, agileModel, departmentHeadAccess } from '../testing/fixtures';
import { AgileAccess } from './agile-models';
import { AgileViewAs, VIEW_AS_SENTENCE, roleText } from './agile-view-as';
import { AGILE_VIEW_AS_KEY, AgileViewer } from './agile-viewer';

describe('AgileViewAs', () => {
  let fixture: ComponentFixture<AgileViewAs>;
  let viewer: AgileViewer;

  beforeEach(() => {
    viewer = TestBed.inject(AgileViewer);
    fixture = TestBed.createComponent(AgileViewAs);
  });

  afterEach(() => sessionStorage.removeItem(AGILE_VIEW_AS_KEY));

  const bar = () => (fixture.nativeElement as HTMLElement).querySelector<HTMLElement>('.view-as');
  const select = () => bar()!.querySelector<HTMLSelectElement>('select')!;
  const chips = () => [...bar()!.querySelectorAll('.roles .chip')].map(text);

  async function show(access: AgileAccess | null, model = agileModel()) {
    fixture.componentRef.setInput('access', access);
    fixture.componentRef.setInput('model', model);
    await fixture.whenStable();
  }

  it('offers the administrator the people with a role and says why', async () => {
    await show(agileAccess());

    expect(bar()?.getAttribute('aria-label')).toBe('View Agile COE as a person');
    expect(text(bar()!.querySelector('label'))).toBe('View as');
    expect(select().id).toBe(bar()!.querySelector('label')!.getAttribute('for'));
    expect(optionsOf(select())).toEqual([
      'Administrator (yourself)',
      'ann.lee@bbh.com',
      'joe.coach@bbh.com',
      'sam.owner@bbh.com',
    ]);
    expect(select().value).toBe('');
    expect(text(bar()!.querySelector('.sentence'))).toBe(
      'OneView has no sign-in yet. Choose a person to see Agile COE with their roles.',
    );
    expect(VIEW_AS_SENTENCE).toBe(text(bar()!.querySelector('.sentence')));
    expect(select().getAttribute('aria-describedby')).toBe(bar()!.querySelector('.sentence')!.id);
    expect(bar()!.classList).not.toContain('viewing');
    expect(bar()!.querySelector('.roles')).toBeNull();
    expect(buttonOf(bar()!, 'Back to administrator')).toBeUndefined();
  });

  it('is not there for somebody who is not the administrator', async () => {
    await show(agileAccess({ administrator: false, people: [] }));

    expect(bar()).toBeNull();
  });

  it('is not there before it is known who the user is', async () => {
    await show(null);

    expect(bar()).toBeNull();
  });

  it('views Agile COE as the person chosen and shows their roles once they are read', async () => {
    await show(agileAccess());

    choose(select(), 'ann.lee@bbh.com');
    await fixture.whenStable();

    expect(viewer.viewAs()).toBe('ann.lee@bbh.com');
    expect(bar()!.classList).toContain('viewing');
    expect(select().value).toBe('ann.lee@bbh.com');
    expect(chips()).toEqual([]);

    await show(departmentHeadAccess());

    expect(bar()!.querySelector('.roles')?.getAttribute('aria-label')).toBe(
      'Roles of ann.lee@bbh.com',
    );
    expect(chips()).toEqual(['Department head · Corporate Technology']);
    expect(optionsOf(select())).toEqual([
      'Administrator (yourself)',
      'ann.lee@bbh.com',
      'joe.coach@bbh.com',
      'sam.owner@bbh.com',
    ]);
  });

  it('stays while a person is viewed, although that person is no administrator', async () => {
    viewer.view('ann.lee@bbh.com');
    await show(null);

    expect(bar()).not.toBeNull();
    expect(optionsOf(select())).toEqual(['Administrator (yourself)', 'ann.lee@bbh.com']);

    await show(departmentHeadAccess());

    expect(bar()).not.toBeNull();
    expect(select().value).toBe('ann.lee@bbh.com');
  });

  it('goes back to the administrator and stays in place while the access is read again', async () => {
    viewer.view('ann.lee@bbh.com');
    await show(departmentHeadAccess());

    buttonOf(bar()!, 'Back to administrator').click();
    await fixture.whenStable();

    expect(viewer.viewAs()).toBeNull();
    expect(sessionStorage.getItem(AGILE_VIEW_AS_KEY)).toBeNull();
    expect(bar()!.querySelector('.roles')).toBeNull();
    expect(buttonOf(bar()!, 'Back to administrator')).toBeUndefined();

    await show(agileAccess());

    expect(select().value).toBe('');
  });

  it('goes back to the administrator from the list as well', async () => {
    viewer.view('ann.lee@bbh.com');
    await show(departmentHeadAccess());

    choose(select(), 'Administrator (yourself)');

    expect(viewer.viewAs()).toBeNull();
  });

  it('says when the person viewed has no role at all', async () => {
    viewer.view('new.joiner@bbh.com');
    await show(
      departmentHeadAccess({
        user: { email: 'new.joiner@bbh.com', displayName: 'new.joiner@bbh.com' },
        viewingAs: 'new.joiner@bbh.com',
        roles: [],
      }),
    );

    expect(chips()).toEqual(['No role in Agile COE']);
    expect(optionsOf(select())).toEqual([
      'Administrator (yourself)',
      'new.joiner@bbh.com',
      'ann.lee@bbh.com',
      'joe.coach@bbh.com',
      'sam.owner@bbh.com',
    ]);
    expect(select().value).toBe('new.joiner@bbh.com');
  });

  it('does not show the roles of the person viewed before as those of the next', async () => {
    viewer.view('ann.lee@bbh.com');
    await show(departmentHeadAccess());

    choose(select(), 'joe.coach@bbh.com');
    await fixture.whenStable();

    expect(chips()).toEqual([]);
  });

  it('names where a role applies, with the label of the model', () => {
    const role = departmentHeadAccess().roles[0];
    const model = agileModel({ roles: [{ key: 'DEPARTMENT_HEAD', label: 'Head of department' }] });

    expect(roleText(role, model)).toBe('Head of department · Corporate Technology');
    expect(roleText({ ...role, departmentName: null })).toBe('Department head · department 3');
    expect(
      roleText({ ...role, role: 'SYSTEM_OWNER', productId: 6, productName: 'Ledger' }, model),
    ).toBe('System owner · Ledger');
    expect(roleText({ ...role, role: 'TEAM_MEMBER', productId: 6, productName: null })).toBe(
      'Team member · product 6',
    );
    expect(
      roleText({ ...role, role: 'EXECUTIVE', departmentId: null, pillar: 'Fund Services & ETF' }),
    ).toBe('Executive / Pillar manager · pillar Fund Services & ETF');
    expect(roleText({ ...role, role: 'AGILE_COACH', departmentId: null })).toBe(
      'Agile coach · everywhere',
    );
  });
});
