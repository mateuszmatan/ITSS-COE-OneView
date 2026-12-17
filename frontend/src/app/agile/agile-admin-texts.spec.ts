import {
  agileApplication,
  agileCategory,
  agileDepartment,
  agileModel,
  agileQuestion,
  notInAgile,
  permissionMatrix,
  roleAssignment,
} from '../testing/fixtures';
import {
  AGILE_PERMISSIONS,
  AGILE_ROLES,
  CATEGORY_DESCRIPTION_MAX,
  CATEGORY_NAME_MAX,
  CODE_MAX,
  CODE_PATTERN,
  COACH_EMAIL_MAX,
  COACH_MAX,
  EMAIL_MAX,
  HELP_MAX,
  INVITATION_TEXT_MAX,
  LEVEL_TEXT_MAX,
  PILLAR_MAX,
  PORTAL_URL_MAX,
  QUESTION_TITLE_MAX,
  RECOMMENDATION_MAX,
  SHORT_TITLE_MAX,
  TEAM_NAME_MAX,
  assignmentText,
  assignmentsSummary,
  byPersonAndRole,
  byPosition,
  categorySavedText,
  cellKey,
  configureNeeded,
  deliveryModeText,
  differsText,
  levelName,
  matrixSavedText,
  nextPosition,
  participation,
  pillarReach,
  pillarSavedText,
  pillarsSummary,
  questionSavedText,
  questionsSummary,
  scopeKindOf,
  scopeText,
  teamSavedText,
  teamsSummary,
  testResultText,
  wordingSavedText,
  wordingsText,
} from './agile-admin-texts';

describe('the texts of the Agile COE administration', () => {
  it('has the lengths of the portal', () => {
    expect([TEAM_NAME_MAX, COACH_MAX, COACH_EMAIL_MAX, PILLAR_MAX]).toEqual([200, 200, 320, 200]);
  });

  it('names the permission that is needed to configure, in the words of the portal', () => {
    expect(configureNeeded()).toBe('You need the permission Configure Agile COE.');
    expect(configureNeeded(null)).toBe('You need the permission Configure Agile COE.');
    expect(
      configureNeeded(
        agileModel({
          permissions: [{ key: 'CONFIGURE', label: 'Set up Agile COE', description: '' }],
        }),
      ),
    ).toBe('You need the permission Set up Agile COE.');
  });

  it('says how a product takes part', () => {
    expect(participation(agileApplication())).toBe('Takes part');
    expect(participation(agileApplication({ enabled: false }))).toBe('Does not take part');
    expect(participation(notInAgile())).toBe('Not set up');
  });

  it('counts the products that take part', () => {
    expect(teamsSummary([])).toBe('0 of 0 products take part');
    expect(teamsSummary([agileApplication()])).toBe('1 of 1 product takes part');
    expect(teamsSummary([agileApplication(), notInAgile()])).toBe('1 of 2 products take part');
  });

  it('says what was saved for a team', () => {
    expect(teamSavedText(agileApplication())).toBe(
      'The team of CertScanner saved. It takes part in Agile COE.',
    );
    expect(teamSavedText(notInAgile({ setUp: true }))).toBe(
      'The team of PayHub saved. It does not take part in Agile COE.',
    );
  });

  it('counts the departments with a pillar', () => {
    expect(pillarsSummary([])).toBe('0 of 0 departments have a pillar');
    expect(pillarsSummary([agileDepartment()])).toBe('1 of 1 department has a pillar');
    expect(pillarsSummary([agileDepartment(), agileDepartment({ pillar: null })])).toBe(
      '1 of 2 departments have a pillar',
    );
  });

  it('says which products a pillar reaches', () => {
    expect(pillarReach(agileDepartment({ productCount: 0 }))).toBe(
      'Corporate Technology has no products in the catalog yet. Every product added to it shows this pillar in Agile COE.',
    );
    expect(pillarReach(agileDepartment({ productCount: 1 }))).toBe(
      'Corporate Technology has 1 product in the catalog. It shows this pillar in Agile COE.',
    );
    expect(pillarReach(agileDepartment({ productCount: 12 }))).toBe(
      'Corporate Technology has 12 products in the catalog. Each of them shows this pillar in Agile COE.',
    );
  });

  it('says what was saved for a department', () => {
    expect(pillarSavedText(agileDepartment({ pillar: 'Other' }))).toBe(
      'Corporate Technology saved. It belongs to the pillar Other now.',
    );
    expect(pillarSavedText(agileDepartment({ pillar: null }))).toBe(
      'Corporate Technology saved. It belongs to no pillar now.',
    );
  });

  it('has the lengths and the code rule of the questionnaire and the settings of the portal', () => {
    expect([
      CODE_MAX,
      CATEGORY_NAME_MAX,
      CATEGORY_DESCRIPTION_MAX,
      QUESTION_TITLE_MAX,
      SHORT_TITLE_MAX,
      HELP_MAX,
      LEVEL_TEXT_MAX,
      RECOMMENDATION_MAX,
      EMAIL_MAX,
      PORTAL_URL_MAX,
      INVITATION_TEXT_MAX,
    ]).toEqual([20, 200, 2000, 500, 200, 1000, 1000, 1000, 320, 1000, 4000]);
    expect(['VD', 'Q10', 'q-1.b_2'].every((code) => CODE_PATTERN.test(code))).toBe(true);
    expect(['-VD', 'V D', 'Q#1', ''].some((code) => CODE_PATTERN.test(code))).toBe(false);
  });

  it('lists the roles and the permissions in the order of the portal', () => {
    expect(AGILE_ROLES).toEqual([
      'ADMIN',
      'EXECUTIVE',
      'DEPARTMENT_HEAD',
      'SYSTEM_OWNER',
      'TEAM_OWNER',
      'TEAM_MEMBER',
      'AGILE_COACH',
    ]);
    expect(AGILE_PERMISSIONS).toHaveLength(13);
    expect(AGILE_PERMISSIONS[0]).toBe('VIEW_EXECUTIVE_DASHBOARD');
    expect(AGILE_PERMISSIONS.at(-1)).toBe('CONFIGURE');
  });

  it('names the scope of a role', () => {
    const everywhere = roleAssignment({ departmentId: null, departmentName: null });
    const pillar = roleAssignment({ departmentId: null, departmentName: null, pillar: 'Other' });
    const product = roleAssignment({
      departmentId: null,
      departmentName: null,
      productId: 6,
      productName: 'Ledger',
    });

    expect([everywhere, pillar, roleAssignment(), product].map(scopeKindOf)).toEqual([
      'EVERYWHERE',
      'PILLAR',
      'DEPARTMENT',
      'PRODUCT',
    ]);
    expect([everywhere, pillar, roleAssignment(), product].map(scopeText)).toEqual([
      'Everywhere',
      'Pillar Other',
      'Department Corporate Technology',
      'Product Ledger',
    ]);
    expect(scopeText(roleAssignment({ departmentName: null }))).toBe('Department 3');
    expect(assignmentText(roleAssignment(), agileModel())).toBe(
      'ann.lee@bbh.com as Department head, department Corporate Technology',
    );
    expect(assignmentText(everywhere)).toBe('ann.lee@bbh.com as Department head, everywhere');
  });

  it('counts the roles and the people, and orders them by person and role', () => {
    const coach = roleAssignment({ id: 70, role: 'AGILE_COACH' });
    const admin = roleAssignment({ id: 71, email: 'Zoe.King@bbh.com', role: 'ADMIN' });
    const head = roleAssignment({ id: 72 });

    expect(assignmentsSummary([])).toBe('0 roles of 0 people');
    expect(assignmentsSummary([head])).toBe('1 role of 1 person');
    expect(assignmentsSummary([coach, admin, head])).toBe('3 roles of 2 people');
    expect([admin, coach, head].sort(byPersonAndRole).map((entry) => entry.id)).toEqual([
      72, 70, 71,
    ]);
  });

  it('sums up the questionnaire and orders it by position', () => {
    const inactive = agileCategory({
      id: 2,
      code: 'AR',
      active: false,
      position: 1,
      questions: [agileQuestion({ id: 7 }), agileQuestion({ id: 8 })],
    });
    const active = agileCategory({
      position: 2,
      questions: [agileQuestion(), agileQuestion({ id: 102, active: false })],
    });

    expect(questionsSummary([])).toBe(
      '0 categories, 0 questions · 0 active categories with 0 questions asked',
    );
    expect(questionsSummary([inactive, active])).toBe(
      '2 categories, 4 questions · 1 active category with 1 question asked',
    );
    expect(byPosition([active, inactive]).map((category) => category.code)).toEqual(['AR', 'VD']);
    expect(nextPosition([])).toBe(1);
    expect(nextPosition([active, inactive])).toBe(3);
  });

  it('counts the department wordings and names the maturity levels', () => {
    expect([0, 1, 3].map(wordingsText)).toEqual(['None', '1 department', '3 departments']);
    expect(levelName(0)).toBe('Level 0 · Non-existent');
    expect(levelName(4, agileModel().levels)).toBe('Level 4 · Seasoned');
    expect(levelName(2, [{ level: 2, label: 'Established' }])).toBe('Level 2 · Established');
    expect(levelName(7)).toBe('Level 7');
  });

  it('says what was saved in the questionnaire', () => {
    expect(categorySavedText(agileCategory(), true)).toBe('Category added: VD Value Delivery.');
    expect(categorySavedText(agileCategory({ active: false }), false)).toBe(
      'Category saved: VD Value Delivery. It is not asked for now.',
    );
    expect(questionSavedText(agileQuestion(), true)).toBe(
      'Question added: Q10 How often does the team deliver working software?',
    );
    expect(questionSavedText(agileQuestion({ active: false }), false)).toBe(
      'Question saved: Q10 How often does the team deliver working software? It is not asked for now.',
    );
    expect(wordingSavedText(agileQuestion(), 'Custody', false)).toBe(
      'Custody reads its own wording of Q10 now.',
    );
    expect(wordingSavedText(agileQuestion(), 'Custody', true)).toBe(
      'Custody reads the common wording of Q10 again.',
    );
  });

  it('says honestly how notifications are delivered and what a test gave', () => {
    expect(deliveryModeText('RECORD_ONLY')).toBe(
      'Notifications are recorded only. Nobody receives them until the address of the flow is configured (ONEVIEW_AGILE_DELIVERY_URL).',
    );
    expect(deliveryModeText('WEBHOOK')).toBe('Notifications are sent through the configured flow.');
    expect(
      testResultText(
        { delivery: 'RECORDED', detail: 'Recorded, not sent: no address.' },
        'a@b.com',
      ),
    ).toBe('Recorded, not sent: no address.');
    expect(testResultText({ delivery: 'RECORDED', detail: null }, 'a@b.com')).toBe(
      'The test notification for a@b.com was recorded, not sent.',
    );
    expect(testResultText({ delivery: 'SENT', detail: null }, 'a@b.com')).toBe(
      'The test notification was sent to a@b.com.',
    );
    expect(testResultText({ delivery: 'FAILED', detail: null }, 'a@b.com')).toBe(
      'The test notification to a@b.com was not delivered.',
    );
  });

  it('describes an entry of the permissions that differs from the default', () => {
    const cell = {
      role: 'TEAM_OWNER' as const,
      permission: 'VIEW_REPORTS' as const,
      allowed: true,
      byDefault: false,
    };

    expect(cellKey('TEAM_OWNER', 'VIEW_REPORTS')).toBe('TEAM_OWNER:VIEW_REPORTS');
    expect(differsText(cell)).toBe('Team owner · View reports: allowed, by default not allowed');
    expect(differsText({ ...cell, allowed: false, byDefault: true }, agileModel())).toBe(
      'Team owner · View reports: not allowed, by default allowed',
    );
    expect(matrixSavedText(permissionMatrix())).toBe(
      'The permissions of the roles saved. They are the default again.',
    );
    expect(matrixSavedText(permissionMatrix([cell]))).toBe(
      'The permissions of the roles saved. 1 entry differs from the default.',
    );
    expect(
      matrixSavedText(
        permissionMatrix([cell, { role: 'EXECUTIVE', permission: 'VIEW_PRODUCT', allowed: false }]),
      ),
    ).toBe('The permissions of the roles saved. 2 entries differ from the default.');
  });
});
