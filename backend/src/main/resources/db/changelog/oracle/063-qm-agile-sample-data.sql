--liquibase formatted sql

--changeset oneview:063-sample-products dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM DSO_PRODUCT WHERE UPPER(CODE) IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') OR UPPER(NAME) IN ('SAMPLE ALTS DATA EXPLORER (ADX)', 'SAMPLE FUND ACCOUNTING HUB', 'SAMPLE ETF BASKET BUILDER', 'SAMPLE CUSTODY LEDGER', 'SAMPLE SETTLEMENT GATEWAY', 'SAMPLE CORPORATE ACTIONS PORTAL', 'SAMPLE PRIVATE EQUITY INSIGHTS', 'SAMPLE DEAL PIPELINE TRACKER', 'SAMPLE DOCUMENT INTELLIGENCE', 'SAMPLE FORECASTING WORKBENCH', 'SAMPLE FINANCE REPORTING', 'SAMPLE ACCESS REVIEW') OR UPPER(APOLLO_ID) IN ('SAMPLE-1001', 'SAMPLE-1002', 'SAMPLE-1003', 'SAMPLE-1004', 'SAMPLE-1005', 'SAMPLE-1006', 'SAMPLE-1007', 'SAMPLE-1008', 'SAMPLE-1009', 'SAMPLE-1010', 'SAMPLE-1011', 'SAMPLE-1012')
--precondition-sql-check expectedResult:5 SELECT COUNT(*) FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services')
--precondition-sql-check expectedResult:6 SELECT COUNT(*) FROM AGL_CATEGORY WHERE CODE IN ('VD', 'AR', 'TE', 'OL', 'TX', 'CI')
--precondition-sql-check expectedResult:38 SELECT COUNT(*) FROM AGL_QUESTION WHERE CODE IN ('Q10', 'Q11', 'Q12', 'Q13', 'Q14', 'Q15', 'Q17', 'Q18', 'Q19', 'Q20', 'Q22', 'Q23', 'Q24', 'Q25', 'Q26', 'Q27', 'Q28', 'Q29', 'Q30', 'Q32', 'Q33', 'Q34', 'Q35', 'Q36', 'Q37', 'Q38', 'Q39', 'Q40', 'Q42', 'Q43', 'Q44', 'Q45', 'Q46', 'Q47', 'Q49', 'Q50', 'Q51', 'Q52')
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM QA_DEPARTMENT WHERE DEPARTMENT_ID IN (SELECT ID FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services'))
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_DEPARTMENT WHERE DEPARTMENT_ID IN (SELECT ID FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services'))
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_ROLE_ASSIGNMENT WHERE LOWER(EMAIL) IN ('alex.sample@example.com', 'avery.sample@example.com', 'casey.sample@example.com', 'drew.sample@example.com', 'jamie.sample@example.com', 'jordan.sample@example.com', 'kim.sample@example.com', 'morgan.sample@example.com', 'quinn.sample@example.com', 'riley.sample@example.com', 'robin.sample@example.com', 'sam.sample@example.com', 'taylor.sample@example.com')
INSERT INTO DSO_PRODUCT (CODE, NAME, DESCRIPTION, OWNER_TEAM, CONTACT_EMAIL, DEPARTMENT_ID, APOLLO_ID,
                         CREATED_AT, UPDATED_AT)
SELECT A.CODE, A.NAME, 'Sample application of the local sample data; not a real BBH application.',
       A.OWNER_TEAM, A.CONTACT_EMAIL, D.ID, A.APOLLO_ID, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('SAMPLE-ADX',               'Sample Alts Data Explorer (ADX)', 'ADX',                   'adx.team@example.com',              'Fund Services',        'SAMPLE-1001'),
        ('SAMPLE-FUND-ACCOUNTING',   'Sample Fund Accounting Hub',      'Fund Accounting',       'fund.accounting@example.com',       'Fund Services',        'SAMPLE-1002'),
        ('SAMPLE-ETF-BASKETS',       'Sample ETF Basket Builder',       'ETF Baskets',           'etf.baskets@example.com',           'Fund Services',        'SAMPLE-1003'),
        ('SAMPLE-CUSTODY-LEDGER',    'Sample Custody Ledger',           'Ledger',                'custody.ledger@example.com',        'Custody',              'SAMPLE-1004'),
        ('SAMPLE-SETTLEMENT',        'Sample Settlement Gateway',       'Settlement',            'settlement@example.com',            'Custody',              'SAMPLE-1005'),
        ('SAMPLE-CORPORATE-ACTIONS', 'Sample Corporate Actions Portal', 'Corporate Actions',     'corporate.actions@example.com',     'Custody',              'SAMPLE-1006'),
        ('SAMPLE-PE-INSIGHTS',       'Sample Private Equity Insights',  'PE Insights',           'pe.insights@example.com',           'Capital Partners',     'SAMPLE-1007'),
        ('SAMPLE-DEAL-PIPELINE',     'Sample Deal Pipeline Tracker',    'Deal Pipeline',         'deal.pipeline@example.com',         'Capital Partners',     'SAMPLE-1008'),
        ('SAMPLE-DOC-INTELLIGENCE',  'Sample Document Intelligence',    'Document Intelligence', 'document.intelligence@example.com', 'AI Lab',               'SAMPLE-1009'),
        ('SAMPLE-FORECASTING',       'Sample Forecasting Workbench',    'Forecasting',           'forecasting@example.com',           'AI Lab',               'SAMPLE-1010'),
        ('SAMPLE-FINANCE-REPORTING', 'Sample Finance Reporting',        'Finance Reporting',     'finance.reporting@example.com',     'Corporate Technology', 'SAMPLE-1011'),
        ('SAMPLE-ACCESS-REVIEW',     'Sample Access Review',            'Access Review',         'access.review@example.com',         'Corporate Technology', 'SAMPLE-1012')
       ) A (CODE, NAME, OWNER_TEAM, CONTACT_EMAIL, DEPARTMENT, APOLLO_ID)
  JOIN DSO_DEPARTMENT D ON D.NAME = A.DEPARTMENT;
--rollback DELETE FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.';

--changeset oneview:063-sample-qa-business-services dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM QA_DEPARTMENT WHERE DEPARTMENT_ID IN (SELECT ID FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services'))
INSERT INTO QA_DEPARTMENT (DEPARTMENT_ID, LINE_OF_BUSINESS, CREATED_AT, UPDATED_AT)
SELECT D.ID, A.LINE_OF_BUSINESS, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('AI Lab',               'Corporate Functions'),
        ('Capital Partners',     'Investment Management'),
        ('Corporate Technology', 'Corporate Functions'),
        ('Custody',              'Investor Services'),
        ('Fund Services',        'Investor Services')
       ) A (DEPARTMENT, LINE_OF_BUSINESS)
  JOIN DSO_DEPARTMENT D ON D.NAME = A.DEPARTMENT;
--rollback DELETE FROM QA_DEPARTMENT WHERE DEPARTMENT_ID IN (SELECT ID FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services')) AND LINE_OF_BUSINESS IN ('Corporate Functions', 'Investment Management', 'Investor Services') AND EXISTS (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-qa-applications dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM QA_APPLICATION WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')
INSERT INTO QA_APPLICATION (PRODUCT_ID, ENABLED, VISIBLE, QA_LEAD, SONAR_PROJECT_KEY, DEFECT_PROJECT_KEY,
                            COVERAGE_TARGET, PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS, CREATED_AT, UPDATED_AT)
SELECT P.ID, A.ENABLED, A.VISIBLE, A.QA_LEAD, A.SONAR_PROJECT_KEY, A.DEFECT_PROJECT_KEY, A.COVERAGE_TARGET,
       A.PASS_RATE_TARGET, A.MAX_CRITICAL_DEFECTS, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('SAMPLE-ADX',               1, 1, 'Pat Sample', 'com.example.sample:adx',               'SADX', NULL, NULL, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 1, 'Pat Sample', 'com.example.sample:fund-accounting',   'SFAH', NULL, NULL, NULL),
        ('SAMPLE-ETF-BASKETS',       1, 0, 'Pat Sample', 'com.example.sample:etf-baskets',       'SETF', NULL, NULL, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 1, 'Lee Sample', 'com.example.sample:custody-ledger',    'SCL',  85,   98,   0),
        ('SAMPLE-SETTLEMENT',        1, 1, 'Lee Sample', 'com.example.sample:settlement',        'SSG',  NULL, NULL, NULL),
        ('SAMPLE-CORPORATE-ACTIONS', 0, 1, NULL,         NULL,                                   NULL,   NULL, NULL, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 1, 'Sky Sample', 'com.example.sample:pe-insights',       'SPEI', NULL, NULL, NULL),
        ('SAMPLE-DEAL-PIPELINE',     1, 1, 'Sky Sample', 'com.example.sample:deal-pipeline',     'SDPT', NULL, NULL, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 1, 'Kai Sample', 'com.example.sample:doc-intelligence',  'SDOC', NULL, NULL, NULL),
        ('SAMPLE-FINANCE-REPORTING', 1, 1, 'Kai Sample', 'com.example.sample:finance-reporting', 'SFIN', NULL, NULL, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 1, 'Kai Sample', 'com.example.sample:access-review',     'SACR', NULL, NULL, NULL)
       ) A (CODE, ENABLED, VISIBLE, QA_LEAD, SONAR_PROJECT_KEY, DEFECT_PROJECT_KEY, COVERAGE_TARGET,
            PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS)
  JOIN DSO_PRODUCT P ON P.CODE = A.CODE;
--rollback DELETE FROM QA_APPLICATION WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-departments dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_DEPARTMENT WHERE DEPARTMENT_ID IN (SELECT ID FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services'))
INSERT INTO AGL_DEPARTMENT (DEPARTMENT_ID, PILLAR, CREATED_AT, UPDATED_AT)
SELECT D.ID, A.PILLAR, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('AI Lab',               'Custody & Markets & AI Lab'),
        ('Capital Partners',     'Capital Partners Technology'),
        ('Corporate Technology', 'Corporate Technology'),
        ('Custody',              'Custody & Markets & AI Lab'),
        ('Fund Services',        'Fund Services & ETF')
       ) A (DEPARTMENT, PILLAR)
  JOIN DSO_DEPARTMENT D ON D.NAME = A.DEPARTMENT;
--rollback DELETE FROM AGL_DEPARTMENT WHERE DEPARTMENT_ID IN (SELECT ID FROM DSO_DEPARTMENT WHERE NAME IN ('AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services')) AND PILLAR IN ('Capital Partners Technology', 'Corporate Technology', 'Custody & Markets & AI Lab', 'Fund Services & ETF') AND EXISTS (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-teams dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_APPLICATION WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')
INSERT INTO AGL_APPLICATION (PRODUCT_ID, ENABLED, TEAM_NAME, FRAMEWORK, COACH, COACH_EMAIL, CREATED_AT,
                             UPDATED_AT)
SELECT P.ID, A.ENABLED, A.TEAM_NAME, A.FRAMEWORK, A.COACH, A.COACH_EMAIL, CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
  FROM (VALUES
        ('SAMPLE-ADX',               1, 'ADX',                   'SCRUM',  'Casey Sample', 'casey.sample@example.com'),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'Fund Accounting',       'KANBAN', 'Casey Sample', 'casey.sample@example.com'),
        ('SAMPLE-ETF-BASKETS',       1, 'ETF Baskets',           'SCRUM',  'Casey Sample', 'casey.sample@example.com'),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'Ledger',                'SAFE',   'Kim Sample',   'kim.sample@example.com'),
        ('SAMPLE-SETTLEMENT',        1, 'Settlement',            'SCRUM',  'Kim Sample',   'kim.sample@example.com'),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'Corporate Actions',     'KANBAN', 'Kim Sample',   'kim.sample@example.com'),
        ('SAMPLE-PE-INSIGHTS',       1, 'PE Insights',           'SCRUM',  'Casey Sample', 'casey.sample@example.com'),
        ('SAMPLE-DEAL-PIPELINE',     1, 'Deal Pipeline',         'OTHER',  'Casey Sample', 'casey.sample@example.com'),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'Document Intelligence', 'KANBAN', 'Kim Sample',   'kim.sample@example.com'),
        ('SAMPLE-FORECASTING',       0, NULL,                    NULL,     NULL,           NULL),
        ('SAMPLE-FINANCE-REPORTING', 1, 'Finance Reporting',     'SCRUM',  'Casey Sample', 'casey.sample@example.com'),
        ('SAMPLE-ACCESS-REVIEW',     1, 'Access Review',         'SCRUM',  'Casey Sample', 'casey.sample@example.com')
       ) A (CODE, ENABLED, TEAM_NAME, FRAMEWORK, COACH, COACH_EMAIL)
  JOIN DSO_PRODUCT P ON P.CODE = A.CODE;
--rollback DELETE FROM AGL_APPLICATION WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-roles dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_ROLE_ASSIGNMENT WHERE LOWER(EMAIL) IN ('alex.sample@example.com', 'avery.sample@example.com', 'casey.sample@example.com', 'drew.sample@example.com', 'jamie.sample@example.com', 'jordan.sample@example.com', 'kim.sample@example.com', 'morgan.sample@example.com', 'quinn.sample@example.com', 'riley.sample@example.com', 'robin.sample@example.com', 'sam.sample@example.com', 'taylor.sample@example.com')
INSERT INTO AGL_ROLE_ASSIGNMENT (EMAIL, ROLE_NAME, PILLAR, DEPARTMENT_ID, PRODUCT_ID, CREATED_AT, UPDATED_AT)
SELECT A.EMAIL, A.ROLE_NAME, A.PILLAR, D.ID, P.ID, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('robin.sample@example.com',  'ADMIN',           NULL,                         NULL,                   NULL),
        ('taylor.sample@example.com', 'EXECUTIVE',       NULL,                         NULL,                   NULL),
        ('jamie.sample@example.com',  'EXECUTIVE',       'Custody & Markets & AI Lab', NULL,                   NULL),
        ('morgan.sample@example.com', 'DEPARTMENT_HEAD', NULL,                         'Fund Services',        NULL),
        ('drew.sample@example.com',   'DEPARTMENT_HEAD', NULL,                         'Custody',              NULL),
        ('alex.sample@example.com',   'SYSTEM_OWNER',    NULL,                         'Fund Services',        NULL),
        ('sam.sample@example.com',    'SYSTEM_OWNER',    NULL,                         'Custody',              NULL),
        ('quinn.sample@example.com',  'SYSTEM_OWNER',    NULL,                         'Capital Partners',     NULL),
        ('avery.sample@example.com',  'SYSTEM_OWNER',    NULL,                         'AI Lab',               NULL),
        ('avery.sample@example.com',  'SYSTEM_OWNER',    NULL,                         'Corporate Technology', NULL),
        ('jordan.sample@example.com', 'TEAM_OWNER',      NULL,                         NULL,                   'SAMPLE-ADX'),
        ('riley.sample@example.com',  'TEAM_MEMBER',     NULL,                         NULL,                   'SAMPLE-PE-INSIGHTS'),
        ('casey.sample@example.com',  'AGILE_COACH',     NULL,                         NULL,                   NULL),
        ('kim.sample@example.com',    'AGILE_COACH',     'Custody & Markets & AI Lab', NULL,                   NULL)
       ) A (EMAIL, ROLE_NAME, PILLAR, DEPARTMENT, PRODUCT)
  LEFT JOIN DSO_DEPARTMENT D ON D.NAME = A.DEPARTMENT
  LEFT JOIN DSO_PRODUCT P ON P.CODE = A.PRODUCT;
--rollback DELETE FROM AGL_ROLE_ASSIGNMENT WHERE EMAIL IN ('alex.sample@example.com', 'avery.sample@example.com', 'casey.sample@example.com', 'drew.sample@example.com', 'jamie.sample@example.com', 'jordan.sample@example.com', 'kim.sample@example.com', 'morgan.sample@example.com', 'quinn.sample@example.com', 'riley.sample@example.com', 'robin.sample@example.com', 'sam.sample@example.com', 'taylor.sample@example.com') AND EXISTS (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-assessments dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')
INSERT INTO AGL_MATURITY_ASSESSMENT (PRODUCT_ID, STAGE, REQUESTED_AT, REQUESTED_BY, REQUEST_NOTE, STARTED_AT,
                                     STARTED_BY, OWNER_EMAIL, DUE_ON, INVITATION_TEXT, THRESHOLD_PERCENT,
                                     THRESHOLD_REACHED_AT, REPORT_REQUESTED_AT, REPORT_REQUESTED_BY,
                                     REPORT_RECIPIENT, REVIEW_STARTED_AT, REVIEWER, COMPLETED_AT,
                                     VALID_UNTIL, CANCELLED_AT, RESPONSE_COUNT, OVERALL_SCORE,
                                     SATISFACTION_SCORE, CREATED_AT, UPDATED_AT)
SELECT P.ID, A.STAGE,
       CAST(CURRENT_DATE + A.REQUESTED AS TIMESTAMP) + INTERVAL '09:00' HOUR TO MINUTE,
       A.REQUESTED_BY, A.REQUEST_NOTE,
       CAST(CURRENT_DATE + A.STARTED AS TIMESTAMP) + INTERVAL '10:00' HOUR TO MINUTE,
       CASE WHEN A.STARTED IS NULL THEN NULL ELSE A.OWNER_EMAIL END, A.OWNER_EMAIL, CURRENT_DATE + A.DUE,
       CASE WHEN A.STARTED IS NULL THEN NULL
            ELSE 'Hi,' || CHAR(10) || CHAR(10) ||
                 'Agile Core Team invites you to participate in the Agile maturity self-assessment of our team. ' ||
                 'It''s a crucial step in understanding our current strengths and identifying areas for further ' ||
                 'improvement - a great opportunity to directly influence the future of our agile journey.' || CHAR(10) || CHAR(10) ||
                 'The survey is anonymous. Estimated time: 60 minutes. Please choose ''I don''t know'' only if you ' ||
                 'really can''t choose any other option.' || CHAR(10) || CHAR(10) ||
                 'Thank you!'
       END,
       70,
       CAST(CURRENT_DATE + A.THRESHOLD_REACHED AS TIMESTAMP) + INTERVAL '14:00' HOUR TO MINUTE,
       CAST(CURRENT_DATE + A.REPORT_REQUESTED AS TIMESTAMP) + INTERVAL '11:00' HOUR TO MINUTE,
       A.REPORT_REQUESTED_BY, A.REPORT_RECIPIENT,
       CAST(CURRENT_DATE + A.REVIEW_STARTED AS TIMESTAMP) + INTERVAL '15:00' HOUR TO MINUTE, A.REVIEWER,
       CAST(CURRENT_DATE + A.COMPLETED AS TIMESTAMP) + INTERVAL '16:00' HOUR TO MINUTE,
       DATEADD('MONTH', 6, CURRENT_DATE + A.COMPLETED),
       CAST(CURRENT_DATE + A.CANCELLED AS TIMESTAMP) + INTERVAL '12:00' HOUR TO MINUTE,
       A.RESPONSE_COUNT, A.OVERALL_SCORE, A.SATISFACTION_SCORE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('SAMPLE-ADX',               'COMPLETED',        -250, -245, -231, -234, -229, -226, -222, NULL, 16,   1.667937, 3.250000, 'morgan.sample@example.com', 'alex.sample@example.com',  'alex.sample@example.com',  'casey.sample@example.com', 'casey.sample@example.com', 'Sample data: the first half-yearly maturity check of the team.'),
        ('SAMPLE-ADX',               'COMPLETED',        -75,  -70,  -56,  -59,  -54,  -50,  -45,  NULL, 21,   2.233517, 3.523810, 'morgan.sample@example.com', 'alex.sample@example.com',  'alex.sample@example.com',  'casey.sample@example.com', 'casey.sample@example.com', 'Sample data: the second half-yearly maturity check, to compare with the first one.'),
        ('SAMPLE-FUND-ACCOUNTING',   'REPORT_REQUESTED', -40,  -38,  -24,  -29,  -6,   NULL, NULL, NULL, 8,    2.449124, 3.500000, 'morgan.sample@example.com', 'alex.sample@example.com',  'alex.sample@example.com',  'casey.sample@example.com', NULL,                       'Sample data: maturity check before the platform migration.'),
        ('SAMPLE-CUSTODY-LEDGER',    'UNDER_REVIEW',     -35,  -33,  -19,  -20,  -15,  -8,   NULL, NULL, 9,    2.919918, 4.444444, 'drew.sample@example.com',   'sam.sample@example.com',   'sam.sample@example.com',   'kim.sample@example.com',   'kim.sample@example.com',   'Sample data: yearly maturity check of the SAFe release train team.'),
        ('SAMPLE-SETTLEMENT',        'IN_PROGRESS',      -20,  -18,  3,    -4,   NULL, NULL, NULL, NULL, NULL, NULL,     NULL,     'drew.sample@example.com',   'sam.sample@example.com',   NULL,                       NULL,                       NULL,                       'Sample data: first maturity check of the team.'),
        ('SAMPLE-CORPORATE-ACTIONS', 'IN_PROGRESS',      -30,  -28,  -5,   NULL, NULL, NULL, NULL, NULL, NULL, NULL,     NULL,     'drew.sample@example.com',   'sam.sample@example.com',   NULL,                       NULL,                       NULL,                       'Sample data: maturity check whose response period has ended.'),
        ('SAMPLE-PE-INSIGHTS',       'IN_PROGRESS',      -10,  -10,  4,    NULL, NULL, NULL, NULL, NULL, NULL, NULL,     NULL,     'quinn.sample@example.com',  'quinn.sample@example.com', NULL,                       NULL,                       NULL,                       'Sample data: maturity check started by the system owner.'),
        ('SAMPLE-DEAL-PIPELINE',     'REQUESTED',        -3,   NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL,     NULL,     'taylor.sample@example.com', NULL,                       NULL,                       NULL,                       NULL,                       'Sample data: please assess the team before the next planning increment.'),
        ('SAMPLE-DOC-INTELLIGENCE',  'CANCELLED',        -60,  -58,  -44,  NULL, NULL, NULL, NULL, -50,  NULL, NULL,     NULL,     'avery.sample@example.com',  'avery.sample@example.com', NULL,                       NULL,                       NULL,                       'Sample data: maturity check cancelled because the team was reorganised.'),
        ('SAMPLE-ACCESS-REVIEW',     'COMPLETED',        -235, -233, -219, -225, -218, -216, -212, NULL, 6,    1.909028, 3.000000, 'avery.sample@example.com',  'avery.sample@example.com', 'avery.sample@example.com', 'casey.sample@example.com', 'casey.sample@example.com', 'Sample data: maturity check whose validity has run out.')
       ) A (CODE, STAGE, REQUESTED, STARTED, DUE, THRESHOLD_REACHED, REPORT_REQUESTED, REVIEW_STARTED,
            COMPLETED, CANCELLED, RESPONSE_COUNT, OVERALL_SCORE, SATISFACTION_SCORE, REQUESTED_BY,
            OWNER_EMAIL, REPORT_REQUESTED_BY, REPORT_RECIPIENT, REVIEWER, REQUEST_NOTE)
  JOIN DSO_PRODUCT P ON P.CODE = A.CODE;
--rollback DELETE FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-assessment-scores dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_ASSESSMENT_CATEGORY WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'))
INSERT INTO AGL_ASSESSMENT_CATEGORY (ASSESSMENT_ID, CATEGORY_ID, AVERAGE_SCORE, UNKNOWN_SHARE)
SELECT S.ID, C.ID, A.AVERAGE_SCORE, A.UNKNOWN_SHARE
  FROM (VALUES
        ('SAMPLE-ADX',             1, 'VD', 1.654584, 0.270833),
        ('SAMPLE-ADX',             1, 'AR', 2.030769, 0.250000),
        ('SAMPLE-ADX',             1, 'TE', 1.773845, 0.250000),
        ('SAMPLE-ADX',             1, 'OL', 1.726422, 0.236111),
        ('SAMPLE-ADX',             1, 'TX', 1.584402, 0.239583),
        ('SAMPLE-ADX',             1, 'CI', 1.237599, 0.328125),
        ('SAMPLE-ADX',             2, 'VD', 2.211111, 0.309524),
        ('SAMPLE-ADX',             2, 'AR', 2.546148, 0.071429),
        ('SAMPLE-ADX',             2, 'TE', 2.540989, 0.153439),
        ('SAMPLE-ADX',             2, 'OL', 2.217303, 0.222222),
        ('SAMPLE-ADX',             2, 'TX', 2.094820, 0.206349),
        ('SAMPLE-ADX',             2, 'CI', 1.790731, 0.214286),
        ('SAMPLE-FUND-ACCOUNTING', 1, 'VD', 2.627976, 0.083333),
        ('SAMPLE-FUND-ACCOUNTING', 1, 'AR', 2.072917, 0.093750),
        ('SAMPLE-FUND-ACCOUNTING', 1, 'TE', 2.868651, 0.069444),
        ('SAMPLE-FUND-ACCOUNTING', 1, 'OL', 2.199603, 0.083333),
        ('SAMPLE-FUND-ACCOUNTING', 1, 'TX', 2.538690, 0.104167),
        ('SAMPLE-FUND-ACCOUNTING', 1, 'CI', 2.386905, 0.156250),
        ('SAMPLE-CUSTODY-LEDGER',  1, 'VD', 2.946098, 0.092593),
        ('SAMPLE-CUSTODY-LEDGER',  1, 'AR', 2.932540, 0.111111),
        ('SAMPLE-CUSTODY-LEDGER',  1, 'TE', 3.001764, 0.074074),
        ('SAMPLE-CUSTODY-LEDGER',  1, 'OL', 2.601411, 0.086420),
        ('SAMPLE-CUSTODY-LEDGER',  1, 'TX', 3.236111, 0.055556),
        ('SAMPLE-CUSTODY-LEDGER',  1, 'CI', 2.801587, 0.055556),
        ('SAMPLE-ACCESS-REVIEW',   1, 'VD', 1.791667, 0.194444),
        ('SAMPLE-ACCESS-REVIEW',   1, 'AR', 1.908333, 0.041667),
        ('SAMPLE-ACCESS-REVIEW',   1, 'TE', 2.251852, 0.074074),
        ('SAMPLE-ACCESS-REVIEW',   1, 'OL', 1.509259, 0.074074),
        ('SAMPLE-ACCESS-REVIEW',   1, 'TX', 2.005556, 0.111111),
        ('SAMPLE-ACCESS-REVIEW',   1, 'CI', 1.987500, 0.125000)
       ) A (CODE, N, CATEGORY, AVERAGE_SCORE, UNKNOWN_SHARE)
  JOIN (SELECT M.ID, M.STARTED_AT, M.DUE_ON, M.INVITATION_TEXT, P.CODE,
               ROW_NUMBER() OVER (PARTITION BY M.PRODUCT_ID ORDER BY M.REQUESTED_AT) AS N
          FROM AGL_MATURITY_ASSESSMENT M
          JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
         WHERE P.CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS',
                          'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS',
                          'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE',
                          'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW')) S
    ON S.CODE = A.CODE AND S.N = A.N
  JOIN AGL_CATEGORY C ON C.CODE = A.CATEGORY;
--rollback DELETE FROM AGL_ASSESSMENT_CATEGORY WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'));

--changeset oneview:063-sample-agl-participants dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_PARTICIPANT WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'))
INSERT INTO AGL_PARTICIPANT (ASSESSMENT_ID, EMAIL, DISPLAY_NAME, TOKEN, INVITED_AT, COMPLETED_ON, REMINDERS,
                             REMINDED_AT)
SELECT S.ID, A.EMAIL, A.DISPLAY_NAME, A.TOKEN, S.STARTED_AT, CURRENT_DATE + A.COMPLETED, A.REMINDERS,
       CAST(CURRENT_DATE + A.REMINDED AS TIMESTAMP) + INTERVAL '09:30' HOUR TO MINUTE
  FROM (VALUES
        ('SAMPLE-ADX',               1, 'adx.member01@example.com',                   'ADX member 01',                   'hVbduYP6pKze9Wdh2rhF01eDxCgalwtCBsOn9OGuzCw', -244, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member02@example.com',                   'ADX member 02',                   'KkZ__OutBGu3qr2vm3DdppolPw33Zi3-ZbeKLtHrMp4', -241, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member03@example.com',                   'ADX member 03',                   'sZA5zT8hkKBiSWiIu0D7OqclkHtFRMcVbhUBPhlOdtY', -241, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member04@example.com',                   'ADX member 04',                   '2aHnjUcQE7Wsw-RkU1u0jKqRemsJp3uHULs2afFxiAE', -241, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member05@example.com',                   'ADX member 05',                   '2U2o4o5xqi5d_CsiMBCnxXcXItg3dNf0hADb4zUhpog', -240, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member06@example.com',                   'ADX member 06',                   'xc-zoOax0lHgtaf49uXj2ShcM8LbqBKwJ-6yxmYgrpU', -240, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member07@example.com',                   'ADX member 07',                   '5uqo5BYaOSpTkJ26ELmKuv9JPqPZAHCZueJzpYwCpvo', -240, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member08@example.com',                   'ADX member 08',                   'MDT6N3MJLBf0RvF8082JLqFOrQi17GyzmOLbBCC4roM', NULL, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member09@example.com',                   'ADX member 09',                   'rAnzvMIN_DO4w983335ZNUD2qcDS9pwkc1J2bL8MPKs', -239, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member10@example.com',                   'ADX member 10',                   'aSzJNjcJX63-tVPsHMOl-mBugnde8B2VzCNrTgDaCvw', -238, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member11@example.com',                   'ADX member 11',                   's_h2eJi-pXIzqMUSWmlrfVwP33IYzVUVV1bei0_bVNo', -236, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member12@example.com',                   'ADX member 12',                   'evswMUPzFyhonYh_IBjh9pMPpXweqhMoE1a077pqwpU', -236, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member13@example.com',                   'ADX member 13',                   'CBlgje2T5ODRv5Hbi_p8JiRLcTxDgVuRUaE18KCcBEw', -236, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member14@example.com',                   'ADX member 14',                   '13btfYhrlcGwFA10zMVydfu7j-Ss9CCwgBFOcKZjkHA', -235, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member15@example.com',                   'ADX member 15',                   'B689MLIhuVy8gZAJA2ZhRy4htlLahUxGMM2b9DmVmbA', -234, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member16@example.com',                   'ADX member 16',                   '2iZWoADVdOgCd6tAhfZjeF8Lx7dSQ1mIipFPyjh2xAs', -233, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member17@example.com',                   'ADX member 17',                   'qQod_0b1zHSMdXOe5HU3Wcx-U0z8uKg2qmINiV4svv4', NULL, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member18@example.com',                   'ADX member 18',                   '0u19seNcJoNL1GaSiDNYYXjCjKmYQ9JtmR6qRgNS9Fc', NULL, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member19@example.com',                   'ADX member 19',                   'Q2xUX-DJSvuuTOtoUYWHHazwfd8FNZKEIxXnxHZGcDY', -232, 0, NULL),
        ('SAMPLE-ADX',               1, 'adx.member20@example.com',                   'ADX member 20',                   'IJzLV08fE_qz2dGNteT1mvGLri1ZwIhS8hz2NloHFVQ', NULL, 0, NULL),
        ('SAMPLE-ADX',               2, 'jordan.sample@example.com',                  'Jordan Sample',                   '0_5Ne3liVweWWmNG2KMR5MSCl5OcF0-P2LOBh2EzHkw', -69,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member02@example.com',                   'ADX member 02',                   'I3asED75mn2hQqo6-9YPLLSpBTcxmuc7IubFC_Zv72Y', -69,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member03@example.com',                   'ADX member 03',                   'epofUXy5vFjaP8IPDxdg5G388eShW7CgsR0bwhiIatU', -68,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member04@example.com',                   'ADX member 04',                   'UVEz0R26IpjYN2rKiBllFOUs6P81oo6FfpkWIV9Dq7s', -68,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member05@example.com',                   'ADX member 05',                   'mgqbqStFjplLJKtNELTErpZ0H36Q1QVJW-12Rt_Z9Cs', -67,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member06@example.com',                   'ADX member 06',                   'OueyJp-XxW6lVS6w1Bf33L_u_vYbNLDw4Lu1AUhcy6Q', -65,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member07@example.com',                   'ADX member 07',                   'NzO_llqHGIABu4QfMV_WU2L6yh4l2e1MbYq4vvWO8fU', -65,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member08@example.com',                   'ADX member 08',                   'tpur7MzEsznrAyOfDtpMdrYCp12aFKYuD3h6dQeuiq0', -65,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member09@example.com',                   'ADX member 09',                   '31qaBVYxl7RfIgW4FLAnz7zz2ZoDY92hI7ziRlYzazk', -64,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member10@example.com',                   'ADX member 10',                   'to8tbF0zE4WO7ti2LPhyb3ZoVsn9uRu_mWwGgC1Eg6E', -64,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member11@example.com',                   'ADX member 11',                   'tjSMEosqdy8FaDAy_bcEM28dIO8oIppyu7AIkVYyD64', NULL, 0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member12@example.com',                   'ADX member 12',                   'WC-Xbxeo-TrgCvPbJk1jA8miye1t3R114SEXQdQrdbs', -63,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member13@example.com',                   'ADX member 13',                   'e97lLJXv28qg1AzPodN5wUcaDge8JR__2VJgi8wpyN0', NULL, 0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member14@example.com',                   'ADX member 14',                   'LbX9l96zIljZCdD57h7noxM09DnlOFGt7hhwbc5u12Q', -62,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member15@example.com',                   'ADX member 15',                   'Ni2m92qZThlO3DOaRVJ3AeNIIUX1iEhBV0yPQVWBk_w', -62,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member16@example.com',                   'ADX member 16',                   'yWV0K-4GyPJ7KqVJmd0wWq0CbUmtdbB2mBfrJ8G2ZlA', -62,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member17@example.com',                   'ADX member 17',                   '-GgP5FKnmflcZLT89FuEPeXNSfOA1JAESFBnRfYG6yw', -61,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member18@example.com',                   'ADX member 18',                   '3gJZpO3gU0ZqK0ejVIsGBNNalTB88Dx2M2QbkNpY8sQ', NULL, 0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member19@example.com',                   'ADX member 19',                   'lIxOGmNSK2q_wCDuLZYqSdKActjDRN0tvnWb6hx3Nio', -59,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member20@example.com',                   'ADX member 20',                   'Q_laMpB-RXJNsd_Ngp52u7JnyM-CPrVuvh7oIAEByyQ', -59,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member21@example.com',                   'ADX member 21',                   'rsg5x2gO3YlrOp_rbgxcON0gf4ScaUfL9WPdeP8Kj6U', -59,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member22@example.com',                   'ADX member 22',                   'nnMShMTTC_NQsUNKOrRp-fK7EuaE3_cM7WNgw4g_EeY', NULL, 0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member23@example.com',                   'ADX member 23',                   'l3yLheMAnyzxaiWGdv2X0vqrWJtfvU37wjCQg_B1tp4', -59,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member24@example.com',                   'ADX member 24',                   'BJtur01hEVX4giXgJr0m99q2zQZ7YoLLPmdMa1nMJnk', -57,  0, NULL),
        ('SAMPLE-ADX',               2, 'adx.member25@example.com',                   'ADX member 25',                   '835uLtS4mq7PKmGz1nn7yX-jc9DVnLMgihIPu_2n-78', -57,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member01@example.com',       'Fund Accounting member 01',       'OklTUAVu5Hr_ivkEC_LGWQ2j1X9zE2K4fDtibAhRmkU', -37,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member02@example.com',       'Fund Accounting member 02',       'N9wtOQAG8_46lq5lkmpyd-HoG5v6kXQ9wezFhPWGhiI', NULL, 0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member03@example.com',       'Fund Accounting member 03',       'Mdv2EmYZEXiBBrT0fLjxEAfGfXgW-enl70ZZbjg6e0o', -37,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member04@example.com',       'Fund Accounting member 04',       'e8UlatQVuigA6pBxcVI6_D7KC8cMS80MEO3VhR4MEVc', -34,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member05@example.com',       'Fund Accounting member 05',       'XWc2M882adEVnvsHadnh7z1IuvZ8OvnYWTGsTQmjTBQ', -34,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member06@example.com',       'Fund Accounting member 06',       'kDQEORHe6713yzmy7cybh1l1HWFh35C41AzQURbMmkk', -32,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member07@example.com',       'Fund Accounting member 07',       '6Li_If-UtZFeDd1ouDRlr-UhWYrQhY6wR9rGRJ0K5pY', -30,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member08@example.com',       'Fund Accounting member 08',       'RQznDtURaAqO5jMxI1iEl3W4U5khBLJWnwQJAyou6CY', -29,  0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member09@example.com',       'Fund Accounting member 09',       'ALZjRzO_58f4kxHh9sNDLCjWqdYAygKaVG8abRwNW10', NULL, 0, NULL),
        ('SAMPLE-FUND-ACCOUNTING',   1, 'fund.accounting.member10@example.com',       'Fund Accounting member 10',       'nvR38zYab-krRAdNwOr6W6iKU6_yQRQ9c5j-zsyndKQ', -26,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member01@example.com',                'Ledger member 01',                'CNn1Ubgw0eplyCxNC9IV1xNmSiFijofCCOt0x8v7aGY', NULL, 0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member02@example.com',                'Ledger member 02',                'K_S2AZXVF7W-Zj3suiQ-HKOi861XFS3UXxb78fvwkRQ', -31,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member03@example.com',                'Ledger member 03',                'wynNvgdhS-FIXxXnAjxwTDPpSeNe6U_5fIlgi4yeG4o', -31,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member04@example.com',                'Ledger member 04',                't0APYZPJq_cYk6SDGPr8URVsURXfUqFv9RfgqC-tx7g', -29,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member05@example.com',                'Ledger member 05',                's5-5HCGrf3y08efNVfdAuXw_j7U7YZjfVmH948j9ywI', -28,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member06@example.com',                'Ledger member 06',                'Ch7XkGeQSVP2mEfoj3ObrHn564ATQUYpRUx-n3XEMqQ', -27,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member07@example.com',                'Ledger member 07',                'qAwXAD0EAkQAl9WD7HHqpOxEUY-MXWJrRjts-_i8CtA', NULL, 0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member08@example.com',                'Ledger member 08',                '110WxwRX-P8QFNTKSOmzfKFkjhCAzzuRket_NY-wBMA', -27,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member09@example.com',                'Ledger member 09',                'gDPFdhARxxZj6omuU1pP7X-N1Hn8Q630P8PDm1YaZJk', -25,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member10@example.com',                'Ledger member 10',                'p0g9lHTzUdP3OeYILN-Of2O_5hpBX-lXvtit_Kl-3FY', -21,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member11@example.com',                'Ledger member 11',                'SpkEoftuFbekY5pkNS8oUpNxvHx-bgA10Rlatgg5JaU', -20,  0, NULL),
        ('SAMPLE-CUSTODY-LEDGER',    1, 'ledger.member12@example.com',                'Ledger member 12',                '244NBED8zm92Xg1vbXwtStOhwBI1mHuf4CLb1-ZBDEw', NULL, 0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member01@example.com',            'Settlement member 01',            'X1xUd2xz4fqgVI4BSxdyPY13Xqqj3BMarwhpFr0flVY', -14,  0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member02@example.com',            'Settlement member 02',            'Cel1cKVCqmJAfb5MxW0NWg-MM24Jpd-2rhvlvYXYceo', -11,  0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member03@example.com',            'Settlement member 03',            'uLssf3XvUGzOIVWHYkfGalaE7h2JyODf8EazdyqPbXU', -9,   0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member04@example.com',            'Settlement member 04',            'dQHFY66RTy4XuENAaCfIf0JcLoAfFO4ZFmpdMinFYqM', NULL, 0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member05@example.com',            'Settlement member 05',            'Z3sdTv3jM_Z3UGGX5UkG5psrADwD3RjrpR3cztDovJY', -9,   0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member06@example.com',            'Settlement member 06',            'xs1y_5miRklYmokeyMKLsC5Uhbvf-NVgGKjkdisAiZI', NULL, 0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member07@example.com',            'Settlement member 07',            '_kEIuDwcETkNQJ2H9xB1Y0N2Cfhgc2E-L0qIWCIZvFE', -7,   0, NULL),
        ('SAMPLE-SETTLEMENT',        1, 'settlement.member08@example.com',            'Settlement member 08',            '-fSGBB_5gSKtGXkUiXF3Tfcd0YhOILT_Y4psDcsTrLA', -4,   0, NULL),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member01@example.com',     'Corporate Actions member 01',     'dnqY_b08lpGmKPUgUn62rYYQReduptFraFnd_BM6RJk', -24,  0, NULL),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member02@example.com',     'Corporate Actions member 02',     '0ii_GKFBmnKZ-qw97OHmF7x1X4NqX9YFQEfUpiJnUtY', NULL, 1, -8),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member03@example.com',     'Corporate Actions member 03',     'CE-ipw0ZQ-7Pnarp3NnmrNmw632bopGBG0CCdBLK29E', NULL, 1, -8),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member04@example.com',     'Corporate Actions member 04',     'EKnyKpjCzG82TqI7egp_X3BuIDhqhGo-3ZSuMANSuWA', -20,  0, NULL),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member05@example.com',     'Corporate Actions member 05',     'gPwSxQaVVDJu8K5sd4odJnX2pMLhIQYiGreqEv997-c', NULL, 1, -8),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member06@example.com',     'Corporate Actions member 06',     'zgnQele06k9oFjZfrebBeEAlqkJ9Ep2Ti9kIDdMAzNc', NULL, 1, -8),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member07@example.com',     'Corporate Actions member 07',     'KXOYDKlmEl7PpMKAZbe1NSuUZ0YmN09OXeAHHgoQ5Xs', -17,  0, NULL),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member08@example.com',     'Corporate Actions member 08',     '1LUj41LzSQAHFPIPjnA23dSZLWISqYwVyUcRouj2Yno', NULL, 1, -8),
        ('SAMPLE-CORPORATE-ACTIONS', 1, 'corporate.actions.member09@example.com',     'Corporate Actions member 09',     'Wk5Ij9cJqBNvEsnKzIfhGR9o4xuGIPhM75_FDZcx8G8', -10,  0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member01@example.com',           'PE Insights member 01',           'sr2WmtKEmOjxVXuPv-26cILR5b_4xSy8r-ZhcFmNIX4', -3,   0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member02@example.com',           'PE Insights member 02',           'kPW9J-oRB8utsaPmPPBFX9QurcOXdV_xkyp43EPGzNg', NULL, 0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member03@example.com',           'PE Insights member 03',           'gd3o3enqswiBfst44_eLlmklc5xjUkbw0UyBkpXfyyo', -2,   0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member04@example.com',           'PE Insights member 04',           'wrF1LRIj3L3xm7iBP1KfW0X2D8WKIwHiCxAoV9-1WJs', NULL, 0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member05@example.com',           'PE Insights member 05',           'Tawq6lw9v56XhCexJTfDA_apShF0RBZjM8TiNLLHa3Q', -2,   0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member06@example.com',           'PE Insights member 06',           'hgGvcYQUoV01uTbS67UfTqwYoTTWwUioPG6JDdMwxF8', NULL, 0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member07@example.com',           'PE Insights member 07',           'ZdFzGpOjr3w9t8ocDkIf9_kWNKm2O-UCzLTP0KRJGmM', NULL, 0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member08@example.com',           'PE Insights member 08',           'FH1H1-WG5oNxwO-dWERd2Rk1D_KONez8NfRA_I6PE3g', NULL, 0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'pe.insights.member09@example.com',           'PE Insights member 09',           'SpO_tTQNnACl7hbC9mkq2WAWi4NVaQwQwOdYn7PpTvU', NULL, 0, NULL),
        ('SAMPLE-PE-INSIGHTS',       1, 'riley.sample@example.com',                   'Riley Sample',                    'fGeACjFHb5_E2ij0umCHwJqi9UriZaICH8n_UswkxiY', NULL, 0, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'document.intelligence.member01@example.com', 'Document Intelligence member 01', 'TuvSjeR53EfkG2yx4zc-qDs07qD04AjG3lK7zBPco4A', NULL, 0, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'document.intelligence.member02@example.com', 'Document Intelligence member 02', 'N-wxUqGOtJrlHuFqMeN8-xwsvc1FNDqC2Kpi3F_eoiM', NULL, 0, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'document.intelligence.member03@example.com', 'Document Intelligence member 03', 'cOIPDPDmFmew-pKsuGA8ApbY_8hZ8mp8opbCcMMkCVs', NULL, 0, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'document.intelligence.member04@example.com', 'Document Intelligence member 04', 'BiKbU9t7wxk1IEyfQKVwidfC7Oqrges0IdseeTyA9Fg', NULL, 0, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'document.intelligence.member05@example.com', 'Document Intelligence member 05', 'JPp87qjO8rfYpq2AGvzldPB85sLgq4o6Tiv1i2wfp4s', NULL, 0, NULL),
        ('SAMPLE-DOC-INTELLIGENCE',  1, 'document.intelligence.member06@example.com', 'Document Intelligence member 06', 'HWarZG12RaS1FFnpkGqcQeWQaToQrZvWjDhpE5V1Zu4', NULL, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member01@example.com',         'Access Review member 01',         'XlKV0N7LK11lSmZX3uJhVv-0Jw9wQWwOEeBKl16IgbY', NULL, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member02@example.com',         'Access Review member 02',         'ka8KTe0eUMOXLZOiDHLUzsCHn2BrJaNMqYoMSsoHEbY', -229, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member03@example.com',         'Access Review member 03',         'osgZYpMmvJCUS1ZTEdbfPJu7X-Y2FL265K6gPLJBYmo', -228, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member04@example.com',         'Access Review member 04',         'sjjAKQiNlvGXQYIzG0fnZ0Ojv7jVDYH-ZBpIqUM3N2w', -227, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member05@example.com',         'Access Review member 05',         'eC2GQ7sny8d2zQn_6ZuUI1fFv2tKeB6c5pLiGIlmelo', -226, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member06@example.com',         'Access Review member 06',         '9UV3u6PWVCvUBjYYoAmpRmoXiqaBmm48qjsuBloHrEU', -225, 0, NULL),
        ('SAMPLE-ACCESS-REVIEW',     1, 'access.review.member07@example.com',         'Access Review member 07',         'Shv6yeNUrNkF7u20V4GMz5RT0v_vpF8XYu6hZyQF8CE', -220, 0, NULL)
       ) A (CODE, N, EMAIL, DISPLAY_NAME, TOKEN, COMPLETED, REMINDERS, REMINDED)
  JOIN (SELECT M.ID, M.STARTED_AT, M.DUE_ON, M.INVITATION_TEXT, P.CODE,
               ROW_NUMBER() OVER (PARTITION BY M.PRODUCT_ID ORDER BY M.REQUESTED_AT) AS N
          FROM AGL_MATURITY_ASSESSMENT M
          JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
         WHERE P.CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS',
                          'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS',
                          'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE',
                          'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW')) S
    ON S.CODE = A.CODE AND S.N = A.N;
--rollback DELETE FROM AGL_PARTICIPANT WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'));

--changeset oneview:063-sample-agl-responses dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_RESPONSE WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')) OR ID IN (4893398738325943789, 494124995150833584, 2363099635348548944, 1291383139131398156, 4441242772173784603, 185432707504427484, 4244358544417731839, 9215582682369500989, 8973618816450314361, 4488075358869738081, 1066278816794107045, 4514236683067024898, 9120468458941211188, 7554946885565789006, 1030795691687186423, 270873256980151611, 2051616930582392355, 7844668277360568782, 5771971701144738188, 8041382791455601453, 4758041841728274640, 8489567343812958070, 4808219758290895410, 3842532850007645951, 4901702618698115639, 7661685733684002270, 3032965090956629625, 8495487849400151495, 1573875850582386478, 1167637394533184165, 3110377492159385829, 7040051024080379344, 1156245495749199508, 695314744546416523, 1096811072668591638, 7892868574488094072, 2902110656221599258, 5861376288752047951, 1001475809532838140, 6458377382798482471, 3952665083836765797, 6560549606954397949, 7041210011846434818, 6884356538823801291, 7312306193380329912, 928698205439809179, 3235257410837034043, 4010932722883803538, 3712476550378655710, 7044379996731615978, 6606015093775015547, 3868246977771240105, 3003007107440389133, 7348881024102655808, 7719214991341005394, 3898578695135186455, 168158405448656891, 1180515700217837787, 8502749688543997377, 7618592054398965522, 850817818749993737, 8783751246207219751, 3442557040125755006, 6584628707885789888, 3066789497713551541, 9120097752927094814, 7051028114177872508, 6781109385422646491, 9076842508080342491, 4245300340772350375, 5696368757996813275, 7164093085753014829, 8038746648790105114)
INSERT INTO AGL_RESPONSE (ID, ASSESSMENT_ID, ORGANIZATION, RESPONDENT_ROLES, WANTS_TEAM_RESULTS,
                          WANTS_ORGANIZATION_RESULTS, WANTS_TO_SHARE_DETAILS, CONTACT, SATISFACTION,
                          SUPPORT_NEEDS)
SELECT A.ID, S.ID, NULL, REPLACE(A.ROLES, ';', CHAR(10)), A.TEAM_RESULTS, A.ORGANIZATION_RESULTS,
       A.SHARE_DETAILS, NULL,
       A.SATISFACTION, A.SUPPORT_NEEDS
  FROM (VALUES
        (4893398738325943789, 'SAMPLE-ADX',               1, 'Business Analyst',                                                      'NOT_SURE', 'YES',      'NO',       4, 'Guidance on long term planning and the roadmap'),
        (494124995150833584,  'SAMPLE-ADX',               1, 'Agile/Scrum Master',                                                    'YES',      'NO',       'NOT_SURE', 3, 'I don''t see any need for support.'),
        (2363099635348548944, 'SAMPLE-ADX',               1, 'Developer',                                                             'YES',      'NOT_SURE', 'YES',      3, '-'),
        (1291383139131398156, 'SAMPLE-ADX',               1, 'Other',                                                                 'YES',      'NOT_SURE', 'NOT_SURE', 4, 'Knowledge sharing sessions about the older modules'),
        (4441242772173784603, 'SAMPLE-ADX',               1, 'Product Manager',                                                       'NOT_SURE', 'NOT_SURE', 'YES',      2, 'Coaching on Kanban flow metrics'),
        (185432707504427484,  'SAMPLE-ADX',               1, 'Developer',                                                             'NOT_SURE', 'YES',      'NO',       2, 'Guidance on long term planning and the roadmap'),
        (4244358544417731839, 'SAMPLE-ADX',               1, 'Developer',                                                             'YES',      'NOT_SURE', 'YES',      5, 'Team building with the consultants'),
        (9215582682369500989, 'SAMPLE-ADX',               1, 'Product Owner',                                                         'NOT_SURE', 'NO',       'YES',      3, 'Not sure'),
        (8973618816450314361, 'SAMPLE-ADX',               1, 'Tester',                                                                'YES',      'YES',      'YES',      3, 'Coaching on Kanban flow metrics'),
        (4488075358869738081, 'SAMPLE-ADX',               1, 'Developer',                                                             'YES',      'YES',      'NOT_SURE', 4, 'Help with backlog prioritization and product ownership'),
        (1066278816794107045, 'SAMPLE-ADX',               1, 'Developer',                                                             'YES',      'YES',      'YES',      4, 'Not sure'),
        (4514236683067024898, 'SAMPLE-ADX',               1, 'Developer',                                                             'YES',      'NOT_SURE', 'YES',      2, 'Knowledge sharing sessions about the older modules'),
        (9120468458941211188, 'SAMPLE-ADX',               1, 'Business Analyst',                                                      'NOT_SURE', 'YES',      'NOT_SURE', 2, '-'),
        (7554946885565789006, 'SAMPLE-ADX',               1, 'Project Manager',                                                       'YES',      'YES',      'YES',      2, 'Agile training for the new joiners'),
        (1030795691687186423, 'SAMPLE-ADX',               1, 'Developer',                                                             'YES',      'NO',       'YES',      4, 'Not sure'),
        (270873256980151611,  'SAMPLE-ADX',               1, 'Business Analyst',                                                      'YES',      'YES',      'NO',       5, 'Guidance on long term planning and the roadmap'),
        (2051616930582392355, 'SAMPLE-ADX',               2, 'Other',                                                                 'YES',      'NOT_SURE', 'NO',       5, '-'),
        (7844668277360568782, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       4, 'No'),
        (5771971701144738188, 'SAMPLE-ADX',               2, 'Business Analyst',                                                      'YES',      'NOT_SURE', 'NO',       2, 'Not sure'),
        (8041382791455601453, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       2, 'Missing requirements in stories. Better understanding business logic from BA side'),
        (4758041841728274640, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       2, 'Team Building for Employees and Consultants'),
        (8489567343812958070, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       4, 'No'),
        (4808219758290895410, 'SAMPLE-ADX',               2, 'Product Owner;Business Analyst;Tester;Project Manager;Product Manager', 'YES',      'NOT_SURE', 'NO',       3, 'Testing Business requirements gathering'),
        (3842532850007645951, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       5, 'No'),
        (4901702618698115639, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       2, 'manual testing'),
        (7661685733684002270, 'SAMPLE-ADX',               2, 'Tester',                                                                'YES',      'NOT_SURE', 'NO',       4, '-'),
        (3032965090956629625, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       3, 'How scrum master handles daily meetings. Sometimes the same person has lot of tasks but scrum master does not warn/advice to work only one task per time'),
        (8495487849400151495, 'SAMPLE-ADX',               2, 'Other',                                                                 'YES',      'NOT_SURE', 'NO',       5, 'i would like to learn more about agile way of working'),
        (1573875850582386478, 'SAMPLE-ADX',               2, 'Tester',                                                                'YES',      'NOT_SURE', 'NO',       4, 'long term planning, business'),
        (1167637394533184165, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       3, 'Refinements'),
        (3110377492159385829, 'SAMPLE-ADX',               2, 'Tester',                                                                'YES',      'NOT_SURE', 'NO',       5, 'I don''t see any need for support.'),
        (7040051024080379344, 'SAMPLE-ADX',               2, 'Business Analyst',                                                      'YES',      'NOT_SURE', 'NO',       4, 'Not sure'),
        (1156245495749199508, 'SAMPLE-ADX',               2, 'Agile/Scrum Master',                                                    'YES',      'NOT_SURE', 'NO',       2, 'Management, prioritization, product ownership'),
        (695314744546416523,  'SAMPLE-ADX',               2, 'People Manager;Technical Lead;Delivery Manager',                        'YES',      'NOT_SURE', 'NO',       3, 'Business side communication (purpose, goals, feedback)'),
        (1096811072668591638, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       4, 'we could schedule few call for explaining the existing functionality of the products in the existing system for better understanding of all.'),
        (7892868574488094072, 'SAMPLE-ADX',               2, 'Developer',                                                             'YES',      'NOT_SURE', 'NO',       4, 'Distribute application knowledge more evenly in the team so that workload can be distributed.'),
        (2902110656221599258, 'SAMPLE-ADX',               2, 'Business Analyst;Delivery Manager;People Manager',                      'YES',      'NOT_SURE', 'NO',       4, 'Issues with Prod Data are reoccurring during onboarding new clients/funds. Way to sustain or improve cooperation, communication across the team. Engage more Business and Alts Prod members in gathering requirements, UAT testing. Team stability.'),
        (5861376288752047951, 'SAMPLE-FUND-ACCOUNTING',   1, 'People Manager',                                                        'NOT_SURE', 'YES',      'NOT_SURE', 5, 'Coaching on Kanban flow metrics'),
        (1001475809532838140, 'SAMPLE-FUND-ACCOUNTING',   1, 'Product Manager',                                                       'NOT_SURE', 'YES',      'YES',      4, 'Team building with the consultants'),
        (6458377382798482471, 'SAMPLE-FUND-ACCOUNTING',   1, 'People Manager',                                                        'YES',      'YES',      'YES',      3, 'Agile training for the new joiners'),
        (3952665083836765797, 'SAMPLE-FUND-ACCOUNTING',   1, 'People Manager',                                                        'YES',      'YES',      'NOT_SURE', 3, '-'),
        (6560549606954397949, 'SAMPLE-FUND-ACCOUNTING',   1, 'Tester',                                                                'YES',      'YES',      'NOT_SURE', 3, '-'),
        (7041210011846434818, 'SAMPLE-FUND-ACCOUNTING',   1, 'System Analyst;Developer',                                              'YES',      'NOT_SURE', 'NOT_SURE', 3, 'No'),
        (6884356538823801291, 'SAMPLE-FUND-ACCOUNTING',   1, 'Other',                                                                 'NOT_SURE', 'NOT_SURE', 'NO',       4, 'More time for refinement with the business side'),
        (7312306193380329912, 'SAMPLE-FUND-ACCOUNTING',   1, 'Tester;Developer',                                                      'NOT_SURE', 'YES',      'NOT_SURE', 3, 'Coaching on Kanban flow metrics'),
        (928698205439809179,  'SAMPLE-CUSTODY-LEDGER',    1, 'Business Analyst',                                                      'YES',      'YES',      'YES',      5, '-'),
        (3235257410837034043, 'SAMPLE-CUSTODY-LEDGER',    1, 'Project Manager',                                                       'NO',       'YES',      'NO',       4, 'No'),
        (4010932722883803538, 'SAMPLE-CUSTODY-LEDGER',    1, 'Business Analyst',                                                      'YES',      'NOT_SURE', 'NO',       4, 'Better understanding of the business logic behind the requirements'),
        (3712476550378655710, 'SAMPLE-CUSTODY-LEDGER',    1, 'Developer',                                                             'NOT_SURE', 'NO',       'NO',       5, '-'),
        (7044379996731615978, 'SAMPLE-CUSTODY-LEDGER',    1, 'Other',                                                                 'NOT_SURE', 'NO',       'NOT_SURE', 5, '-'),
        (6606015093775015547, 'SAMPLE-CUSTODY-LEDGER',    1, 'Developer',                                                             'YES',      'YES',      'YES',      4, 'Not sure'),
        (3868246977771240105, 'SAMPLE-CUSTODY-LEDGER',    1, 'Tester',                                                                'YES',      'YES',      'YES',      3, 'Test automation training for the whole team'),
        (3003007107440389133, 'SAMPLE-CUSTODY-LEDGER',    1, 'Developer',                                                             'YES',      'NO',       'YES',      5, 'Knowledge sharing sessions about the older modules'),
        (7348881024102655808, 'SAMPLE-CUSTODY-LEDGER',    1, 'Developer',                                                             'YES',      'YES',      'YES',      5, 'Team building with the consultants'),
        (7719214991341005394, 'SAMPLE-SETTLEMENT',        1, 'Business Analyst;Product Manager',                                      'NOT_SURE', 'NO',       'YES',      2, 'Not sure'),
        (3898578695135186455, 'SAMPLE-SETTLEMENT',        1, 'Project Manager',                                                       'YES',      'YES',      'YES',      2, 'Nothing at the moment'),
        (168158405448656891,  'SAMPLE-SETTLEMENT',        1, 'Business Analyst',                                                      'NOT_SURE', 'YES',      'NOT_SURE', 3, 'No'),
        (1180515700217837787, 'SAMPLE-SETTLEMENT',        1, 'Product Manager',                                                       'NO',       'NOT_SURE', 'YES',      3, 'I don''t see any need for support.'),
        (8502749688543997377, 'SAMPLE-SETTLEMENT',        1, 'Technical Lead',                                                        'YES',      'NOT_SURE', 'YES',      3, 'Knowledge sharing sessions about the older modules'),
        (7618592054398965522, 'SAMPLE-SETTLEMENT',        1, 'Developer',                                                             'NOT_SURE', 'YES',      'YES',      4, 'I don''t see any need for support.'),
        (850817818749993737,  'SAMPLE-CORPORATE-ACTIONS', 1, 'Product Owner',                                                         'NOT_SURE', 'NO',       'NOT_SURE', 2, 'Better understanding of the business logic behind the requirements'),
        (8783751246207219751, 'SAMPLE-CORPORATE-ACTIONS', 1, 'Other',                                                                 'YES',      'YES',      'YES',      4, 'I don''t see any need for support.'),
        (3442557040125755006, 'SAMPLE-CORPORATE-ACTIONS', 1, 'Developer',                                                             'NOT_SURE', 'YES',      'YES',      5, 'More time for refinement with the business side'),
        (6584628707885789888, 'SAMPLE-CORPORATE-ACTIONS', 1, 'Product Manager',                                                       'YES',      'YES',      'NOT_SURE', 5, 'More time for refinement with the business side'),
        (3066789497713551541, 'SAMPLE-PE-INSIGHTS',       1, 'Product Owner',                                                         'YES',      'YES',      'YES',      4, '-'),
        (9120097752927094814, 'SAMPLE-PE-INSIGHTS',       1, 'Developer',                                                             'YES',      'YES',      'NO',       4, 'Test automation training for the whole team'),
        (7051028114177872508, 'SAMPLE-PE-INSIGHTS',       1, 'Product Owner;Business Analyst',                                        'NO',       'NOT_SURE', 'NOT_SURE', 4, 'Team building with the consultants'),
        (6781109385422646491, 'SAMPLE-ACCESS-REVIEW',     1, 'Developer',                                                             'NOT_SURE', 'YES',      'YES',      3, 'Nothing at the moment'),
        (9076842508080342491, 'SAMPLE-ACCESS-REVIEW',     1, 'Developer',                                                             'YES',      'YES',      'YES',      3, 'Better understanding of the business logic behind the requirements'),
        (4245300340772350375, 'SAMPLE-ACCESS-REVIEW',     1, 'Tester',                                                                'YES',      'NOT_SURE', 'YES',      3, 'Coaching on Kanban flow metrics'),
        (5696368757996813275, 'SAMPLE-ACCESS-REVIEW',     1, 'Developer',                                                             'YES',      'YES',      'NOT_SURE', 2, 'Guidance on long term planning and the roadmap'),
        (7164093085753014829, 'SAMPLE-ACCESS-REVIEW',     1, 'Product Manager',                                                       'NOT_SURE', 'YES',      'NO',       3, 'Not sure'),
        (8038746648790105114, 'SAMPLE-ACCESS-REVIEW',     1, 'Tester',                                                                'YES',      'NOT_SURE', 'YES',      4, 'A stable test environment with realistic data')
       ) A (ID, CODE, N, ROLES, TEAM_RESULTS, ORGANIZATION_RESULTS, SHARE_DETAILS, SATISFACTION,
            SUPPORT_NEEDS)
  JOIN (SELECT M.ID, M.STARTED_AT, M.DUE_ON, M.INVITATION_TEXT, P.CODE,
               ROW_NUMBER() OVER (PARTITION BY M.PRODUCT_ID ORDER BY M.REQUESTED_AT) AS N
          FROM AGL_MATURITY_ASSESSMENT M
          JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
         WHERE P.CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS',
                          'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS',
                          'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE',
                          'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW')) S
    ON S.CODE = A.CODE AND S.N = A.N;
--rollback DELETE FROM AGL_RESPONSE WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'));

--changeset oneview:063-sample-agl-answers dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_RESPONSE_ANSWER WHERE RESPONSE_ID IN (SELECT ID FROM AGL_RESPONSE WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')))
INSERT INTO AGL_RESPONSE_ANSWER (RESPONSE_ID, QUESTION_ID, ANSWER_LEVEL)
SELECT A.RESPONSE_ID, Q.ID,
       CASE Q.CODE
            WHEN 'Q10' THEN A.Q10 WHEN 'Q11' THEN A.Q11 WHEN 'Q12' THEN A.Q12 WHEN 'Q13' THEN A.Q13 WHEN 'Q14' THEN A.Q14
            WHEN 'Q15' THEN A.Q15 WHEN 'Q17' THEN A.Q17 WHEN 'Q18' THEN A.Q18 WHEN 'Q19' THEN A.Q19 WHEN 'Q20' THEN A.Q20
            WHEN 'Q22' THEN A.Q22 WHEN 'Q23' THEN A.Q23 WHEN 'Q24' THEN A.Q24 WHEN 'Q25' THEN A.Q25 WHEN 'Q26' THEN A.Q26
            WHEN 'Q27' THEN A.Q27 WHEN 'Q28' THEN A.Q28 WHEN 'Q29' THEN A.Q29 WHEN 'Q30' THEN A.Q30 WHEN 'Q32' THEN A.Q32
            WHEN 'Q33' THEN A.Q33 WHEN 'Q34' THEN A.Q34 WHEN 'Q35' THEN A.Q35 WHEN 'Q36' THEN A.Q36 WHEN 'Q37' THEN A.Q37
            WHEN 'Q38' THEN A.Q38 WHEN 'Q39' THEN A.Q39 WHEN 'Q40' THEN A.Q40 WHEN 'Q42' THEN A.Q42 WHEN 'Q43' THEN A.Q43
            WHEN 'Q44' THEN A.Q44 WHEN 'Q45' THEN A.Q45 WHEN 'Q46' THEN A.Q46 WHEN 'Q47' THEN A.Q47 WHEN 'Q49' THEN A.Q49
            WHEN 'Q50' THEN A.Q50 WHEN 'Q51' THEN A.Q51 WHEN 'Q52' THEN A.Q52
       END
  FROM (VALUES
        (4893398738325943789, 1,    1,    1,    1,    1,    NULL, 1,    NULL, 1,    3,    3,    1,    2,    1,    NULL, 3,    NULL, 1,    3,    0,    2,    1,    2,    1,    3,    1,    0,    1,    1,    1,    NULL, 2,    1,    1,    NULL, NULL, NULL, NULL),
        (494124995150833584,  2,    1,    1,    2,    2,    3,    0,    4,    1,    2,    1,    0,    NULL, 1,    NULL, 3,    NULL, 3,    2,    1,    2,    NULL, 3,    2,    1,    2,    2,    2,    0,    2,    1,    0,    1,    1,    2,    2,    0,    2),
        (2363099635348548944, 0,    NULL, 2,    2,    1,    2,    3,    NULL, 2,    1,    2,    0,    2,    NULL, 4,    3,    0,    1,    3,    0,    NULL, 2,    3,    0,    1,    1,    NULL, 1,    NULL, 2,    NULL, 2,    1,    2,    1,    0,    0,    NULL),
        (1291383139131398156, 2,    1,    NULL, 1,    NULL, NULL, 2,    2,    NULL, 2,    2,    NULL, 3,    1,    NULL, 3,    2,    2,    NULL, 0,    2,    2,    NULL, 3,    2,    2,    NULL, 0,    1,    NULL, 2,    4,    NULL, NULL, 0,    3,    NULL, 1),
        (4441242772173784603, 1,    NULL, NULL, 3,    NULL, 2,    2,    NULL, 1,    NULL, 3,    0,    3,    NULL, 4,    0,    1,    0,    2,    2,    NULL, 2,    2,    3,    NULL, 2,    3,    1,    NULL, NULL, NULL, NULL, NULL, 3,    2,    NULL, NULL, 0),
        (185432707504427484,  3,    0,    2,    3,    1,    2,    3,    3,    0,    1,    0,    NULL, 3,    0,    3,    NULL, 1,    0,    3,    2,    3,    NULL, 3,    2,    2,    2,    1,    1,    3,    NULL, 1,    2,    0,    0,    3,    2,    NULL, NULL),
        (4244358544417731839, 2,    2,    NULL, 0,    0,    NULL, 3,    NULL, 1,    2,    1,    NULL, NULL, 0,    NULL, 2,    NULL, 2,    3,    0,    3,    NULL, NULL, 1,    3,    2,    1,    0,    0,    1,    1,    NULL, 3,    3,    NULL, 1,    2,    0),
        (9215582682369500989, 3,    NULL, 3,    NULL, NULL, NULL, NULL, 2,    NULL, 3,    3,    2,    2,    0,    4,    1,    NULL, NULL, 2,    1,    NULL, NULL, 3,    2,    1,    2,    NULL, 1,    1,    3,    1,    3,    NULL, 1,    0,    NULL, NULL, 1),
        (8973618816450314361, 3,    1,    2,    3,    NULL, 3,    3,    3,    3,    2,    NULL, 2,    2,    0,    3,    3,    0,    0,    2,    2,    2,    NULL, 4,    3,    NULL, 2,    2,    2,    NULL, 1,    2,    1,    2,    2,    1,    NULL, 2,    0),
        (4488075358869738081, 1,    0,    3,    0,    2,    NULL, 0,    2,    0,    2,    NULL, 2,    2,    1,    2,    3,    NULL, 1,    NULL, 2,    2,    1,    3,    NULL, NULL, 3,    4,    0,    2,    1,    NULL, NULL, 2,    2,    2,    NULL, 1,    0),
        (1066278816794107045, 1,    2,    NULL, 2,    1,    3,    2,    3,    2,    2,    2,    NULL, NULL, 2,    3,    3,    NULL, NULL, 2,    0,    1,    1,    2,    NULL, NULL, NULL, 2,    1,    1,    2,    4,    2,    1,    NULL, 2,    NULL, 0,    0),
        (4514236683067024898, 2,    1,    2,    2,    2,    1,    2,    3,    NULL, 3,    4,    NULL, NULL, NULL, 1,    3,    1,    0,    2,    NULL, 2,    1,    NULL, 3,    NULL, 1,    2,    NULL, 1,    0,    NULL, 1,    1,    3,    3,    NULL, 1,    0),
        (9120468458941211188, 3,    1,    NULL, NULL, 3,    1,    2,    NULL, 2,    NULL, NULL, 1,    2,    0,    3,    2,    1,    NULL, 3,    0,    NULL, 0,    3,    2,    NULL, 1,    NULL, 3,    1,    2,    NULL, 2,    0,    2,    1,    NULL, 0,    0),
        (7554946885565789006, 1,    NULL, 1,    1,    1,    2,    NULL, 2,    1,    2,    NULL, 2,    3,    0,    NULL, 3,    1,    1,    2,    0,    NULL, 1,    NULL, NULL, 3,    NULL, 2,    1,    2,    2,    NULL, 2,    1,    NULL, 2,    2,    1,    NULL),
        (1030795691687186423, NULL, NULL, 2,    1,    2,    1,    NULL, NULL, 4,    2,    NULL, 1,    1,    0,    NULL, 2,    2,    2,    2,    0,    2,    1,    4,    2,    1,    2,    1,    2,    3,    3,    2,    NULL, 0,    2,    2,    2,    NULL, 0),
        (270873256980151611,  3,    2,    NULL, NULL, NULL, NULL, 1,    3,    NULL, NULL, 2,    1,    3,    2,    NULL, 2,    1,    1,    2,    0,    2,    2,    NULL, 1,    3,    1,    NULL, NULL, 2,    3,    1,    2,    0,    1,    3,    3,    NULL, 3),
        (2051616930582392355, 1,    2,    NULL, 1,    2,    NULL, 0,    3,    4,    1,    3,    2,    3,    1,    4,    1,    2,    4,    1,    2,    3,    0,    NULL, 3,    0,    2,    4,    0,    1,    3,    0,    2,    4,    0,    2,    2,    0,    1),
        (7844668277360568782, 1,    2,    NULL, 1,    2,    NULL, 0,    3,    4,    1,    3,    4,    3,    2,    4,    2,    2,    4,    1,    2,    4,    0,    NULL, 3,    2,    2,    4,    0,    2,    4,    1,    2,    4,    1,    2,    3,    1,    1),
        (5771971701144738188, 1,    2,    NULL, 1,    2,    NULL, 1,    3,    4,    2,    3,    4,    3,    2,    4,    2,    2,    NULL, 2,    2,    4,    1,    NULL, 4,    2,    2,    4,    0,    2,    4,    1,    3,    NULL, 1,    2,    3,    1,    1),
        (8041382791455601453, 1,    2,    NULL, 1,    2,    NULL, 2,    3,    NULL, 2,    3,    4,    3,    3,    4,    3,    2,    NULL, 2,    2,    4,    1,    NULL, NULL, 2,    2,    NULL, 0,    2,    4,    1,    3,    NULL, 1,    3,    3,    1,    2),
        (4758041841728274640, 1,    3,    NULL, 1,    3,    NULL, 2,    3,    NULL, 2,    4,    4,    3,    3,    4,    3,    2,    NULL, 3,    2,    4,    1,    NULL, NULL, 2,    3,    NULL, 1,    3,    4,    1,    3,    NULL, 1,    3,    4,    1,    2),
        (8489567343812958070, 1,    3,    NULL, 1,    3,    NULL, 2,    3,    NULL, 2,    4,    NULL, 3,    3,    4,    3,    2,    NULL, 3,    2,    NULL, 1,    NULL, NULL, 2,    3,    NULL, 1,    4,    4,    2,    3,    NULL, 2,    3,    NULL, 1,    2),
        (4808219758290895410, 1,    3,    NULL, 1,    3,    NULL, 2,    4,    NULL, 3,    4,    NULL, 3,    4,    NULL, 3,    2,    NULL, 3,    3,    NULL, 1,    NULL, NULL, 2,    4,    NULL, 1,    4,    NULL, 2,    4,    NULL, 2,    3,    NULL, 1,    2),
        (3842532850007645951, 2,    3,    0,    2,    4,    0,    2,    4,    0,    3,    4,    1,    3,    NULL, 3,    3,    2,    1,    3,    3,    0,    1,    NULL, 0,    2,    4,    0,    1,    NULL, 0,    2,    4,    0,    2,    3,    1,    1,    2),
        (4901702618698115639, 3,    NULL, 0,    2,    4,    2,    2,    4,    1,    3,    4,    1,    3,    NULL, 3,    3,    3,    1,    3,    3,    0,    1,    NULL, 0,    3,    NULL, 1,    2,    NULL, 1,    2,    NULL, 0,    2,    3,    1,    1,    4),
        (7661685733684002270, 3,    NULL, 1,    2,    4,    2,    2,    4,    1,    3,    4,    1,    3,    NULL, 3,    3,    NULL, 1,    3,    3,    1,    1,    NULL, 1,    3,    NULL, 1,    2,    NULL, 1,    3,    NULL, 0,    3,    4,    1,    2,    NULL),
        (3032965090956629625, 3,    NULL, 1,    3,    NULL, 2,    2,    4,    2,    3,    4,    1,    3,    NULL, 3,    3,    NULL, 2,    3,    3,    1,    1,    NULL, 1,    3,    NULL, 1,    2,    NULL, 1,    3,    NULL, 0,    3,    NULL, 1,    2,    NULL),
        (8495487849400151495, 3,    NULL, 2,    3,    NULL, 2,    2,    4,    2,    3,    NULL, 1,    3,    NULL, 3,    3,    NULL, 2,    4,    4,    1,    2,    NULL, 1,    3,    NULL, 1,    3,    NULL, 1,    3,    NULL, 1,    3,    NULL, 2,    2,    NULL),
        (1573875850582386478, 3,    NULL, 2,    3,    NULL, 3,    2,    4,    2,    3,    NULL, 1,    3,    NULL, 3,    4,    NULL, 2,    4,    4,    1,    2,    NULL, 1,    4,    NULL, 1,    3,    NULL, 1,    3,    NULL, 1,    3,    NULL, 2,    3,    NULL),
        (1167637394533184165, 3,    NULL, 4,    4,    NULL, 3,    2,    NULL, 2,    3,    NULL, 1,    3,    NULL, 3,    4,    NULL, 2,    4,    NULL, 2,    2,    NULL, 2,    4,    NULL, 3,    3,    NULL, 2,    3,    NULL, 1,    3,    NULL, 2,    4,    NULL),
        (3110377492159385829, 4,    0,    4,    4,    0,    3,    2,    0,    2,    3,    0,    2,    3,    0,    4,    4,    0,    2,    4,    0,    2,    3,    2,    2,    4,    0,    3,    4,    0,    2,    4,    1,    1,    3,    1,    2,    NULL, 0),
        (7040051024080379344, NULL, 0,    4,    4,    0,    4,    3,    0,    2,    3,    0,    2,    4,    0,    4,    4,    1,    2,    4,    0,    2,    3,    2,    2,    4,    2,    3,    4,    0,    2,    4,    1,    2,    3,    1,    2,    NULL, 0),
        (1156245495749199508, NULL, 1,    4,    4,    1,    4,    3,    2,    2,    3,    1,    2,    4,    0,    4,    4,    1,    2,    4,    0,    3,    3,    3,    2,    NULL, 2,    3,    4,    1,    2,    4,    1,    2,    4,    1,    2,    NULL, 1),
        (695314744546416523,  NULL, 1,    4,    4,    1,    4,    3,    2,    2,    4,    1,    2,    4,    0,    4,    4,    1,    2,    NULL, 0,    3,    3,    3,    2,    NULL, 2,    3,    NULL, 1,    3,    NULL, 1,    2,    4,    1,    2,    NULL, 1),
        (1096811072668591638, NULL, 2,    NULL, NULL, 1,    NULL, 4,    3,    3,    4,    1,    2,    4,    0,    4,    4,    1,    2,    NULL, 0,    3,    3,    4,    3,    NULL, 2,    3,    NULL, 1,    3,    NULL, 2,    3,    NULL, 2,    2,    NULL, 1),
        (7892868574488094072, NULL, 2,    NULL, NULL, 1,    NULL, 4,    3,    3,    4,    1,    2,    4,    0,    4,    4,    2,    3,    NULL, 1,    3,    NULL, 4,    3,    NULL, 2,    3,    NULL, 1,    3,    NULL, 2,    3,    NULL, 2,    2,    NULL, 1),
        (2902110656221599258, NULL, 2,    NULL, NULL, 1,    NULL, 4,    3,    3,    NULL, 2,    2,    NULL, 0,    4,    NULL, 2,    3,    NULL, 1,    3,    NULL, 4,    3,    NULL, 2,    3,    NULL, 1,    3,    NULL, 2,    3,    NULL, 2,    2,    NULL, 1),
        (5861376288752047951, 1,    2,    4,    NULL, 2,    3,    2,    3,    2,    2,    4,    3,    NULL, 2,    4,    2,    2,    2,    3,    2,    1,    NULL, 3,    3,    3,    2,    3,    2,    2,    3,    3,    NULL, 1,    2,    NULL, 4,    1,    1),
        (1001475809532838140, 2,    2,    4,    3,    2,    3,    2,    2,    2,    3,    3,    3,    3,    1,    4,    4,    1,    3,    4,    3,    1,    NULL, 3,    1,    1,    NULL, 2,    3,    NULL, 3,    3,    2,    3,    2,    NULL, 3,    4,    2),
        (6458377382798482471, 3,    3,    1,    NULL, 1,    1,    2,    1,    NULL, 3,    3,    2,    NULL, NULL, 4,    4,    1,    3,    4,    2,    2,    2,    4,    NULL, 2,    2,    2,    2,    2,    2,    3,    NULL, 3,    2,    1,    NULL, 0,    2),
        (3952665083836765797, 2,    3,    2,    2,    3,    NULL, 2,    1,    2,    3,    1,    2,    NULL, 2,    4,    4,    2,    3,    3,    2,    4,    1,    4,    2,    4,    2,    2,    2,    0,    2,    3,    4,    1,    4,    4,    2,    1,    1),
        (6560549606954397949, 1,    3,    2,    3,    2,    4,    NULL, 1,    2,    1,    3,    3,    4,    2,    3,    4,    3,    3,    2,    NULL, 3,    2,    1,    2,    4,    3,    3,    3,    NULL, 3,    3,    3,    1,    3,    3,    4,    3,    2),
        (7041210011846434818, NULL, 2,    3,    3,    4,    3,    2,    3,    1,    3,    3,    2,    4,    1,    3,    4,    1,    NULL, 4,    1,    3,    1,    2,    1,    3,    3,    2,    2,    2,    NULL, 2,    4,    3,    4,    4,    3,    NULL, 2),
        (6884356538823801291, 3,    2,    3,    3,    4,    4,    2,    3,    1,    3,    3,    3,    4,    1,    4,    3,    1,    2,    4,    1,    4,    NULL, 3,    2,    2,    2,    2,    3,    2,    4,    4,    2,    3,    3,    4,    2,    2,    NULL),
        (7312306193380329912, 3,    2,    3,    4,    2,    3,    2,    3,    NULL, 2,    3,    2,    4,    1,    4,    3,    3,    3,    4,    1,    1,    2,    4,    2,    3,    0,    1,    2,    4,    3,    2,    3,    0,    1,    1,    2,    3,    3),
        (928698205439809179,  3,    2,    2,    2,    1,    3,    3,    3,    NULL, 2,    3,    3,    4,    2,    4,    4,    2,    2,    4,    0,    3,    2,    3,    1,    3,    3,    4,    1,    2,    3,    3,    4,    4,    2,    4,    4,    2,    2),
        (3235257410837034043, 3,    2,    3,    2,    2,    2,    2,    4,    3,    3,    3,    3,    4,    2,    4,    4,    3,    4,    2,    2,    3,    3,    3,    2,    3,    3,    3,    1,    4,    3,    3,    3,    NULL, 3,    2,    1,    2,    2),
        (4010932722883803538, 2,    4,    3,    3,    NULL, 4,    2,    NULL, 3,    4,    4,    2,    4,    2,    4,    4,    1,    3,    4,    2,    2,    1,    4,    3,    4,    3,    2,    1,    3,    3,    3,    4,    3,    4,    3,    3,    NULL, 3),
        (3712476550378655710, 3,    2,    3,    3,    3,    3,    3,    4,    2,    NULL, 3,    3,    3,    NULL, 4,    4,    1,    4,    2,    1,    3,    2,    4,    4,    4,    2,    3,    2,    2,    4,    4,    4,    2,    4,    3,    3,    NULL, 2),
        (7044379996731615978, 3,    NULL, 2,    3,    3,    4,    2,    3,    3,    3,    2,    3,    4,    1,    4,    4,    2,    3,    1,    2,    1,    NULL, 4,    3,    3,    4,    3,    2,    3,    NULL, 3,    4,    3,    4,    4,    4,    4,    2),
        (6606015093775015547, NULL, 4,    3,    4,    4,    3,    3,    2,    4,    4,    3,    4,    3,    NULL, 4,    NULL, 2,    2,    4,    2,    3,    NULL, 3,    NULL, 3,    3,    NULL, 3,    3,    4,    3,    3,    2,    3,    4,    4,    1,    2),
        (3868246977771240105, 3,    3,    3,    4,    3,    3,    2,    4,    2,    3,    4,    1,    4,    2,    4,    3,    2,    4,    3,    3,    2,    4,    3,    3,    4,    4,    4,    NULL, 3,    4,    4,    3,    3,    NULL, 3,    3,    2,    3),
        (3003007107440389133, 3,    3,    3,    4,    3,    3,    3,    3,    3,    3,    2,    4,    3,    2,    4,    NULL, 3,    NULL, NULL, 2,    NULL, 1,    3,    1,    3,    2,    2,    2,    3,    2,    3,    4,    4,    4,    3,    4,    2,    2),
        (7348881024102655808, 4,    NULL, NULL, 4,    2,    4,    2,    NULL, 3,    3,    2,    3,    4,    1,    4,    4,    2,    2,    4,    2,    3,    2,    3,    3,    4,    3,    3,    NULL, 3,    3,    3,    3,    3,    4,    3,    3,    4,    3),
        (7719214991341005394, 2,    1,    NULL, 2,    0,    NULL, NULL, 3,    2,    NULL, 3,    NULL, 2,    1,    3,    3,    NULL, 1,    1,    1,    1,    0,    1,    1,    3,    2,    3,    0,    0,    1,    3,    NULL, 2,    3,    NULL, 3,    1,    1),
        (3898578695135186455, 0,    1,    1,    2,    0,    1,    2,    2,    2,    2,    1,    2,    3,    2,    4,    2,    0,    2,    NULL, 1,    NULL, 0,    1,    1,    1,    2,    1,    1,    1,    3,    NULL, 3,    NULL, 3,    NULL, 2,    NULL, 0),
        (168158405448656891,  2,    1,    1,    2,    2,    1,    1,    NULL, 1,    2,    0,    2,    NULL, 1,    3,    3,    0,    3,    4,    1,    0,    1,    2,    2,    NULL, 1,    NULL, 1,    0,    1,    1,    3,    NULL, 3,    2,    1,    2,    NULL),
        (1180515700217837787, 2,    1,    1,    2,    1,    3,    1,    3,    1,    3,    3,    2,    3,    NULL, 3,    3,    NULL, NULL, 3,    3,    2,    1,    1,    1,    3,    1,    1,    0,    2,    NULL, 1,    2,    1,    2,    NULL, 1,    1,    1),
        (8502749688543997377, 1,    1,    2,    2,    2,    2,    3,    2,    1,    NULL, 2,    1,    2,    1,    4,    2,    0,    3,    3,    0,    2,    0,    3,    1,    1,    2,    1,    0,    1,    1,    1,    3,    1,    0,    2,    2,    NULL, 3),
        (7618592054398965522, 1,    1,    3,    3,    3,    3,    1,    3,    2,    2,    2,    1,    NULL, 0,    4,    NULL, 1,    2,    3,    2,    NULL, 0,    NULL, 0,    1,    1,    2,    1,    1,    NULL, 1,    2,    3,    1,    3,    2,    2,    1),
        (850817818749993737,  3,    2,    3,    2,    1,    2,    2,    3,    1,    2,    2,    1,    3,    NULL, 4,    2,    2,    2,    2,    0,    2,    0,    3,    NULL, 2,    1,    2,    2,    1,    3,    1,    1,    NULL, 2,    2,    2,    NULL, 2),
        (8783751246207219751, 2,    2,    3,    1,    3,    2,    3,    NULL, 1,    4,    2,    1,    2,    1,    4,    3,    2,    3,    NULL, 1,    NULL, NULL, 2,    2,    2,    2,    1,    NULL, 2,    2,    NULL, 3,    1,    1,    2,    3,    1,    1),
        (3442557040125755006, 2,    1,    2,    2,    3,    3,    2,    NULL, 1,    3,    3,    3,    4,    NULL, 2,    4,    2,    3,    4,    0,    2,    2,    4,    NULL, NULL, 1,    1,    2,    1,    2,    3,    NULL, 1,    1,    NULL, 1,    1,    1),
        (6584628707885789888, 2,    1,    2,    1,    2,    3,    1,    1,    2,    3,    4,    2,    4,    1,    NULL, 3,    3,    NULL, 3,    1,    2,    2,    1,    2,    1,    2,    2,    2,    1,    NULL, 3,    3,    2,    2,    1,    2,    3,    2),
        (3066789497713551541, 1,    0,    1,    2,    3,    NULL, 4,    3,    NULL, 2,    4,    2,    4,    1,    NULL, 3,    1,    3,    NULL, 1,    3,    0,    3,    NULL, 3,    0,    NULL, NULL, 3,    2,    3,    2,    NULL, 3,    3,    4,    1,    1),
        (9120097752927094814, 2,    3,    2,    2,    NULL, 4,    2,    3,    NULL, 3,    2,    NULL, 3,    2,    2,    3,    1,    3,    3,    1,    2,    2,    2,    1,    2,    1,    3,    2,    NULL, 3,    2,    3,    3,    2,    4,    2,    3,    1),
        (7051028114177872508, 2,    2,    4,    2,    1,    4,    2,    2,    2,    3,    3,    1,    4,    3,    4,    2,    1,    2,    3,    1,    3,    1,    4,    1,    2,    NULL, 2,    2,    1,    3,    1,    3,    0,    2,    3,    1,    2,    3),
        (6781109385422646491, NULL, 1,    2,    2,    NULL, 2,    2,    2,    1,    2,    2,    3,    3,    1,    3,    3,    1,    NULL, 4,    1,    2,    2,    1,    2,    1,    2,    3,    1,    2,    3,    2,    1,    NULL, 2,    2,    2,    3,    2),
        (9076842508080342491, 3,    2,    1,    NULL, NULL, 2,    2,    NULL, 2,    2,    2,    1,    3,    0,    4,    3,    1,    2,    1,    1,    2,    1,    3,    2,    2,    0,    2,    NULL, 2,    NULL, 3,    2,    0,    1,    2,    2,    NULL, 2),
        (4245300340772350375, NULL, 3,    2,    3,    1,    2,    1,    1,    3,    2,    2,    2,    NULL, 1,    3,    3,    1,    2,    3,    1,    0,    0,    2,    1,    1,    1,    2,    1,    2,    2,    2,    NULL, 1,    3,    NULL, 3,    1,    2),
        (5696368757996813275, 2,    1,    2,    3,    NULL, 1,    1,    2,    2,    3,    2,    2,    4,    0,    4,    2,    2,    3,    2,    1,    1,    NULL, 4,    1,    NULL, 1,    2,    1,    2,    2,    1,    3,    1,    3,    1,    1,    NULL, 1),
        (7164093085753014829, 1,    1,    2,    1,    NULL, 2,    0,    2,    2,    3,    2,    1,    3,    NULL, 3,    3,    2,    NULL, 3,    2,    1,    0,    2,    1,    NULL, 2,    2,    1,    2,    3,    2,    2,    2,    NULL, 2,    2,    1,    2),
        (8038746648790105114, 1,    1,    4,    1,    2,    2,    3,    2,    1,    3,    4,    3,    2,    1,    3,    4,    1,    1,    3,    1,    2,    2,    4,    1,    3,    1,    2,    1,    0,    3,    3,    2,    3,    2,    4,    2,    2,    3)
       ) A (RESPONSE_ID, Q10, Q11, Q12, Q13, Q14, Q15, Q17, Q18, Q19, Q20, Q22, Q23, Q24, Q25, Q26,
            Q27, Q28, Q29, Q30, Q32, Q33, Q34, Q35, Q36, Q37, Q38, Q39, Q40, Q42, Q43, Q44,
            Q45, Q46, Q47, Q49, Q50, Q51, Q52)
  JOIN AGL_QUESTION Q ON Q.CODE IN ('Q10', 'Q11', 'Q12', 'Q13', 'Q14', 'Q15', 'Q17', 'Q18', 'Q19', 'Q20',
                                    'Q22', 'Q23', 'Q24', 'Q25', 'Q26', 'Q27', 'Q28', 'Q29', 'Q30', 'Q32',
                                    'Q33', 'Q34', 'Q35', 'Q36', 'Q37', 'Q38', 'Q39', 'Q40', 'Q42', 'Q43',
                                    'Q44', 'Q45', 'Q46', 'Q47', 'Q49', 'Q50', 'Q51', 'Q52');
--rollback DELETE FROM AGL_RESPONSE_ANSWER WHERE RESPONSE_ID IN (SELECT ID FROM AGL_RESPONSE WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')));

--changeset oneview:063-sample-agl-comments dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_RESPONSE_COMMENT WHERE RESPONSE_ID IN (SELECT ID FROM AGL_RESPONSE WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')))
INSERT INTO AGL_RESPONSE_COMMENT (RESPONSE_ID, CATEGORY_ID, COMMENT_TEXT)
SELECT A.RESPONSE_ID, C.ID, A.COMMENT_TEXT
  FROM (VALUES
        (494124995150833584,  'TX', 'The release pipeline is slow and the test environment is often down.'),
        (4441242772173784603, 'TE', 'Knowledge of the older modules sits with two people.'),
        (9215582682369500989, 'TX', 'The release pipeline is slow and the test environment is often down.'),
        (4808219758290895410, 'TX', '45. too little QA capacity to cover more by automation tests.'),
        (1156245495749199508, 'VD', 'I am a new joiner, so far the project seems to be well coordinated and planned.'),
        (2902110656221599258, 'OL', '39. test env issue'),
        (1001475809532838140, 'VD', 'We rarely hear back how the business uses what we release.'),
        (6560549606954397949, 'CI', 'We started to track a few metrics and discuss them every month.'),
        (3235257410837034043, 'AR', 'Priorities change in the middle of the sprint without a clear reason.'),
        (7044379996731615978, 'VD', 'Value is discussed at the start of a project but not measured afterwards.'),
        (3898578695135186455, 'VD', 'Value is discussed at the start of a project but not measured afterwards.'),
        (8502749688543997377, 'AR', 'Bigger changes still need several approval meetings.'),
        (850817818749993737,  'TX', 'Automated regression tests cover only the main flows.'),
        (8783751246207219751, 'VD', 'Value is discussed at the start of a project but not measured afterwards.'),
        (9120097752927094814, 'VD', 'We rarely hear back how the business uses what we release.'),
        (9076842508080342491, 'AR', 'Priorities change in the middle of the sprint without a clear reason.'),
        (7164093085753014829, 'AR', 'Bigger changes still need several approval meetings.')
       ) A (RESPONSE_ID, CATEGORY, COMMENT_TEXT)
  JOIN AGL_CATEGORY C ON C.CODE = A.CATEGORY;
--rollback DELETE FROM AGL_RESPONSE_COMMENT WHERE RESPONSE_ID IN (SELECT ID FROM AGL_RESPONSE WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')));

--changeset oneview:063-sample-agl-reports dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_REPORT WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'))
INSERT INTO AGL_REPORT (ASSESSMENT_ID, FILE_NAME, CONTENT_TYPE, FILE_SIZE, CONTENT, NOTE, UPLOADED_BY,
                        UPLOADED_AT)
SELECT M.ID, 'Sample final report - ADX - first check.pdf', 'application/pdf', 1122,
       X'255044462D312E340A312030206F626A0A3C3C202F54797065202F436174616C6F67202F506167657320322030205220' ||
       X'3E3E0A656E646F626A0A322030206F626A0A3C3C202F54797065202F5061676573202F4B696473205B33203020525D20' ||
       X'2F436F756E742031203E3E0A656E646F626A0A332030206F626A0A3C3C202F54797065202F50616765202F506172656E' ||
       X'74203220302052202F4D65646961426F78205B30203020363132203739325D202F5265736F7572636573203C3C202F46' ||
       X'6F6E74203C3C202F4631203420302052202F4632203520302052203E3E203E3E202F436F6E74656E7473203620302052' ||
       X'203E3E0A656E646F626A0A342030206F626A0A3C3C202F54797065202F466F6E74202F53756274797065202F54797065' ||
       X'31202F42617365466F6E74202F48656C766574696361203E3E0A656E646F626A0A352030206F626A0A3C3C202F547970' ||
       X'65202F466F6E74202F53756274797065202F5479706531202F42617365466F6E74202F48656C7665746963612D426F6C' ||
       X'64203E3E0A656E646F626A0A362030206F626A0A3C3C202F4C656E67746820343733203E3E0A73747265616D0A42540A' ||
       X'2F46322031362054660A3732203734302054640A2853616D706C652066696E616C207265706F72742920546A0A2F4631' ||
       X'2031312054660A30202D32382054640A313620544C0A284167696C65206D617475726974792073656C662D6173736573' ||
       X'736D656E74202D20414458205C2853616D706C6520416C74732044617461204578706C6F726572205C284144585C295C' ||
       X'292920546A0A542A0A282920546A0A542A0A285468697320646F63756D656E742069732073616D706C65206461746120' ||
       X'6F66204954535320434F45204F6E65566965772E20497420776173206C6F616465642077697468207468652920546A0A' ||
       X'542A0A2873616D706C652064617461206F662061206C6F63616C20483220646174616261736520616E64206973206E6F' ||
       X'7420746865207265706F7274206F662061207265616C206173736573736D656E742E2920546A0A542A0A282920546A0A' ||
       X'542A0A28526573706F6E7365733A203136206F6620323020696E7669746564205C283830255C292920546A0A542A0A28' ||
       X'4F766572616C6C206D617475726974793A204A7573742073746172746564205C28312E36372F345C292920546A0A542A' ||
       X'0A28576F726B20736174697366616374696F6E3A20332E32352F352920546A0A542A0A45540A656E6473747265616D0A' ||
       X'656E646F626A0A787265660A3020370A303030303030303030302036353533352066200A303030303030303030392030' ||
       X'30303030206E200A30303030303030303538203030303030206E200A30303030303030313135203030303030206E200A' ||
       X'30303030303030323531203030303030206E200A30303030303030333231203030303030206E200A3030303030303033' ||
       X'3936203030303030206E200A747261696C65720A3C3C202F53697A652037202F526F6F74203120302052203E3E0A7374' ||
       X'617274787265660A3931390A2525454F460A',
       'Sample data: a placeholder file, not a real report.', M.REVIEWER, M.COMPLETED_AT
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-ADX' AND M.STAGE = 'COMPLETED' AND M.REQUEST_NOTE = 'Sample data: the first half-yearly maturity check of the team.';

INSERT INTO AGL_REPORT (ASSESSMENT_ID, FILE_NAME, CONTENT_TYPE, FILE_SIZE, CONTENT, NOTE, UPLOADED_BY,
                        UPLOADED_AT)
SELECT M.ID, 'Sample final report - ADX - second check.pdf', 'application/pdf', 1117,
       X'255044462D312E340A312030206F626A0A3C3C202F54797065202F436174616C6F67202F506167657320322030205220' ||
       X'3E3E0A656E646F626A0A322030206F626A0A3C3C202F54797065202F5061676573202F4B696473205B33203020525D20' ||
       X'2F436F756E742031203E3E0A656E646F626A0A332030206F626A0A3C3C202F54797065202F50616765202F506172656E' ||
       X'74203220302052202F4D65646961426F78205B30203020363132203739325D202F5265736F7572636573203C3C202F46' ||
       X'6F6E74203C3C202F4631203420302052202F4632203520302052203E3E203E3E202F436F6E74656E7473203620302052' ||
       X'203E3E0A656E646F626A0A342030206F626A0A3C3C202F54797065202F466F6E74202F53756274797065202F54797065' ||
       X'31202F42617365466F6E74202F48656C766574696361203E3E0A656E646F626A0A352030206F626A0A3C3C202F547970' ||
       X'65202F466F6E74202F53756274797065202F5479706531202F42617365466F6E74202F48656C7665746963612D426F6C' ||
       X'64203E3E0A656E646F626A0A362030206F626A0A3C3C202F4C656E67746820343638203E3E0A73747265616D0A42540A' ||
       X'2F46322031362054660A3732203734302054640A2853616D706C652066696E616C207265706F72742920546A0A2F4631' ||
       X'2031312054660A30202D32382054640A313620544C0A284167696C65206D617475726974792073656C662D6173736573' ||
       X'736D656E74202D20414458205C2853616D706C6520416C74732044617461204578706C6F726572205C284144585C295C' ||
       X'292920546A0A542A0A282920546A0A542A0A285468697320646F63756D656E742069732073616D706C65206461746120' ||
       X'6F66204954535320434F45204F6E65566965772E20497420776173206C6F616465642077697468207468652920546A0A' ||
       X'542A0A2873616D706C652064617461206F662061206C6F63616C20483220646174616261736520616E64206973206E6F' ||
       X'7420746865207265706F7274206F662061207265616C206173736573736D656E742E2920546A0A542A0A282920546A0A' ||
       X'542A0A28526573706F6E7365733A203231206F6620323520696E7669746564205C283834255C292920546A0A542A0A28' ||
       X'4F766572616C6C206D617475726974793A20446566696E6564205C28322E32332F345C292920546A0A542A0A28576F72' ||
       X'6B20736174697366616374696F6E3A20332E35322F352920546A0A542A0A45540A656E6473747265616D0A656E646F62' ||
       X'6A0A787265660A3020370A303030303030303030302036353533352066200A3030303030303030303920303030303020' ||
       X'6E200A30303030303030303538203030303030206E200A30303030303030313135203030303030206E200A3030303030' ||
       X'3030323531203030303030206E200A30303030303030333231203030303030206E200A30303030303030333936203030' ||
       X'303030206E200A747261696C65720A3C3C202F53697A652037202F526F6F74203120302052203E3E0A73746172747872' ||
       X'65660A3931340A2525454F460A',
       'Sample data: a placeholder file, not a real report.', M.REVIEWER, M.COMPLETED_AT
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-ADX' AND M.STAGE = 'COMPLETED' AND M.REQUEST_NOTE = 'Sample data: the second half-yearly maturity check, to compare with the first one.';

INSERT INTO AGL_REPORT (ASSESSMENT_ID, FILE_NAME, CONTENT_TYPE, FILE_SIZE, CONTENT, NOTE, UPLOADED_BY,
                        UPLOADED_AT)
SELECT M.ID, 'Sample final report - Access Review.pdf', 'application/pdf', 1112,
       X'255044462D312E340A312030206F626A0A3C3C202F54797065202F436174616C6F67202F506167657320322030205220' ||
       X'3E3E0A656E646F626A0A322030206F626A0A3C3C202F54797065202F5061676573202F4B696473205B33203020525D20' ||
       X'2F436F756E742031203E3E0A656E646F626A0A332030206F626A0A3C3C202F54797065202F50616765202F506172656E' ||
       X'74203220302052202F4D65646961426F78205B30203020363132203739325D202F5265736F7572636573203C3C202F46' ||
       X'6F6E74203C3C202F4631203420302052202F4632203520302052203E3E203E3E202F436F6E74656E7473203620302052' ||
       X'203E3E0A656E646F626A0A342030206F626A0A3C3C202F54797065202F466F6E74202F53756274797065202F54797065' ||
       X'31202F42617365466F6E74202F48656C766574696361203E3E0A656E646F626A0A352030206F626A0A3C3C202F547970' ||
       X'65202F466F6E74202F53756274797065202F5479706531202F42617365466F6E74202F48656C7665746963612D426F6C' ||
       X'64203E3E0A656E646F626A0A362030206F626A0A3C3C202F4C656E67746820343633203E3E0A73747265616D0A42540A' ||
       X'2F46322031362054660A3732203734302054640A2853616D706C652066696E616C207265706F72742920546A0A2F4631' ||
       X'2031312054660A30202D32382054640A313620544C0A284167696C65206D617475726974792073656C662D6173736573' ||
       X'736D656E74202D2041636365737320526576696577205C2853616D706C6520416363657373205265766965775C292920' ||
       X'546A0A542A0A282920546A0A542A0A285468697320646F63756D656E742069732073616D706C652064617461206F6620' ||
       X'4954535320434F45204F6E65566965772E20497420776173206C6F616465642077697468207468652920546A0A542A0A' ||
       X'2873616D706C652064617461206F662061206C6F63616C20483220646174616261736520616E64206973206E6F742074' ||
       X'6865207265706F7274206F662061207265616C206173736573736D656E742E2920546A0A542A0A282920546A0A542A0A' ||
       X'28526573706F6E7365733A2036206F66203720696E7669746564205C283836255C292920546A0A542A0A284F76657261' ||
       X'6C6C206D617475726974793A20446566696E6564205C28312E39312F345C292920546A0A542A0A28576F726B20736174' ||
       X'697366616374696F6E3A20332E30302F352920546A0A542A0A45540A656E6473747265616D0A656E646F626A0A787265' ||
       X'660A3020370A303030303030303030302036353533352066200A30303030303030303039203030303030206E200A3030' ||
       X'3030303030303538203030303030206E200A30303030303030313135203030303030206E200A30303030303030323531' ||
       X'203030303030206E200A30303030303030333231203030303030206E200A30303030303030333936203030303030206E' ||
       X'200A747261696C65720A3C3C202F53697A652037202F526F6F74203120302052203E3E0A7374617274787265660A3930' ||
       X'390A2525454F460A',
       'Sample data: a placeholder file, not a real report.', M.REVIEWER, M.COMPLETED_AT
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-ACCESS-REVIEW' AND M.STAGE = 'COMPLETED' AND M.REQUEST_NOTE = 'Sample data: maturity check whose validity has run out.';
--rollback DELETE FROM AGL_REPORT WHERE ASSESSMENT_ID IN (SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'));

--changeset oneview:063-sample-agl-notifications dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_NOTIFICATION WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')
INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, COPY_TO, SUBJECT, BODY, ATTACHMENTS,
                              DELIVERY, DELIVERY_DETAIL, CREATED_AT, CREATED_BY)
SELECT M.PRODUCT_ID, M.ID, 'ASSESSMENT_REQUEST', 'quinn.sample@example.com', NULL,
       'Assessment request: Agile maturity self-assessment - Deal Pipeline',
       'Hi,' || CHAR(10) || CHAR(10) ||
       'taylor.sample@example.com requested an Agile maturity self-assessment of Sample Deal Pipeline ' ||
       'Tracker (team Deal Pipeline).' || CHAR(10) || CHAR(10) ||
       'Note: Sample data: please assess the team before the next planning increment.' || CHAR(10) || CHAR(10) ||
       'Open the product in Agile COE and choose "Start assessment" to invite the team.',
       NULL, 'RECORDED', 'Recorded, not sent: no delivery address is configured for Agile COE.', M.REQUESTED_AT, M.REQUESTED_BY
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-DEAL-PIPELINE';

INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, COPY_TO, SUBJECT, BODY, ATTACHMENTS,
                              DELIVERY, DELIVERY_DETAIL, CREATED_AT, CREATED_BY)
SELECT M.PRODUCT_ID, M.ID, 'INVITATION', T.EMAIL, NULL, 'Invitation: Agile maturity self-assessment - PE Insights',
       M.INVITATION_TEXT || CHAR(10) || CHAR(10) || 'Your personal survey link:' || CHAR(10) || '[personal link, sent only to the participant]' ||
       CHAR(10) || CHAR(10) || 'Please complete the survey by ' || FORMATDATETIME(M.DUE_ON, 'dd MMM yyyy', 'en') || '.',
       NULL, 'RECORDED', 'Recorded, not sent: no delivery address is configured for Agile COE.', M.STARTED_AT, M.STARTED_BY
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
  JOIN AGL_PARTICIPANT T ON T.ASSESSMENT_ID = M.ID
 WHERE P.CODE = 'SAMPLE-PE-INSIGHTS';

INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, COPY_TO, SUBJECT, BODY, ATTACHMENTS,
                              DELIVERY, DELIVERY_DETAIL, CREATED_AT, CREATED_BY)
SELECT M.PRODUCT_ID, M.ID, 'THRESHOLD_REACHED', M.OWNER_EMAIL, NULL,
       'Settlement: 75% of invited people completed the Agile maturity survey',
       'Good news! 6 of 8 invited people (75%) completed the survey - the required 70% threshold has ' ||
       'been reached.' || CHAR(10) || CHAR(10) ||
       'Open the product in Agile COE and choose "Request report" to send the results to the agile ' ||
       'coaches.',
       NULL, 'RECORDED', 'Recorded, not sent: no delivery address is configured for Agile COE.', M.THRESHOLD_REACHED_AT, NULL
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-SETTLEMENT';

INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, COPY_TO, SUBJECT, BODY, ATTACHMENTS,
                              DELIVERY, DELIVERY_DETAIL, CREATED_AT, CREATED_BY)
SELECT M.PRODUCT_ID, M.ID, 'REMINDER', T.EMAIL, NULL, 'Reminder: Agile maturity self-assessment - Corporate Actions',
       'Hi,' || CHAR(10) || CHAR(10) ||
       'This is a friendly reminder to complete the Agile maturity self-assessment for team Corporate ' ||
       'Actions by ' ||
       FORMATDATETIME(M.DUE_ON, 'dd MMM yyyy', 'en') ||
       '. It''s anonymous and your input really matters.' || CHAR(10) || CHAR(10) ||
       'Your personal survey link:' || CHAR(10) ||
       '[personal link, sent only to the participant]',
       NULL, 'RECORDED', 'Recorded, not sent: no delivery address is configured for Agile COE.', T.REMINDED_AT, M.STARTED_BY
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
  JOIN AGL_PARTICIPANT T ON T.ASSESSMENT_ID = M.ID
 WHERE P.CODE = 'SAMPLE-CORPORATE-ACTIONS' AND T.COMPLETED_ON IS NULL;

INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, COPY_TO, SUBJECT, BODY, ATTACHMENTS,
                              DELIVERY, DELIVERY_DETAIL, CREATED_AT, CREATED_BY)
SELECT M.PRODUCT_ID, M.ID, 'REPORT_REQUEST', M.REPORT_RECIPIENT, M.OWNER_EMAIL,
       'Agile maturity report request - Fund Accounting (8/10 responses, 80%)',
       'Hello Agile Coaches,' || CHAR(10) || CHAR(10) ||
       'Team Fund Accounting (Sample Fund Accounting Hub) requests the Agile maturity report.' || CHAR(10) || CHAR(10) ||
       'Responses: 8 of 10 invited (80%)' || CHAR(10) ||
       'Overall maturity: Defined (2.45/4)' || CHAR(10) ||
       'Work satisfaction: 3.50/5' || CHAR(10) || CHAR(10) ||
       'Category averages (0-4):' || CHAR(10) ||
       ' - Value Delivery: 2.63 (Defined), I don''t know 8%' || CHAR(10) ||
       ' - Adaptability & Responsiveness to Change: 2.07 (Defined), I don''t know 9%' || CHAR(10) ||
       ' - Team Empowerment: 2.87 (Maturing), I don''t know 7%' || CHAR(10) ||
       ' - Organizational & Leadership Support: 2.20 (Defined), I don''t know 8%' || CHAR(10) ||
       ' - Technical Excellence: 2.54 (Defined), I don''t know 10%' || CHAR(10) ||
       ' - Continuous Improvements: 2.39 (Defined), I don''t know 16%' || CHAR(10) || CHAR(10) ||
       'Strengths: Work progress synchronization; Communication outside the team; Progress tracking' || CHAR(10) ||
       'Key gaps: Work in progress limits (1.43); Product vision (1.60); Design and architecture ' ||
       'approach (1.67)' || CHAR(10) || CHAR(10) ||
       'Metrics implementation: no metrics linked yet' || CHAR(10) || CHAR(10) ||
       'Attached:' || CHAR(10) ||
       ' - Agile maturity self-assessment - Fund Accounting team.xlsx (initially processed data)' || CHAR(10) ||
       ' - Fund Accounting summary brief - DRAFT.docx (draft summary brief)' || CHAR(10) ||
       ' - Agile maturity report - Fund Accounting - DRAFT.pptx (draft report)' || CHAR(10) || CHAR(10) ||
       'Requested by: alex.sample@example.com',
       'XLSX,DOCX,PPTX', 'RECORDED', 'Recorded, not sent: no delivery address is configured for Agile COE.', M.REPORT_REQUESTED_AT, M.REPORT_REQUESTED_BY
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-FUND-ACCOUNTING';

INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, COPY_TO, SUBJECT, BODY, ATTACHMENTS,
                              DELIVERY, DELIVERY_DETAIL, CREATED_AT, CREATED_BY)
SELECT M.PRODUCT_ID, M.ID, 'REPORT_UPLOADED', M.OWNER_EMAIL, NULL, 'Final report: Agile maturity self-assessment - ADX',
       'Hi,' || CHAR(10) || CHAR(10) ||
       'casey.sample@example.com uploaded the final Agile maturity report of Sample Alts Data Explorer ' ||
       '(ADX) (team ADX): Sample final report - ADX - second check.pdf.' || CHAR(10) || CHAR(10) ||
       'The assessment is completed; the next assessment is due on ' ||
       FORMATDATETIME(M.VALID_UNTIL, 'dd MMM yyyy', 'en') ||
       '.' || CHAR(10) || CHAR(10) ||
       'Note: Sample data: a placeholder file, not a real report.' || CHAR(10) || CHAR(10) ||
       'Open the product in Agile COE and choose "Reports" to read it.',
       NULL, 'RECORDED', 'Recorded, not sent: no delivery address is configured for Agile COE.', M.COMPLETED_AT, M.REVIEWER
  FROM AGL_MATURITY_ASSESSMENT M
  JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
 WHERE P.CODE = 'SAMPLE-ADX' AND M.REQUEST_NOTE = 'Sample data: the second half-yearly maturity check, to compare with the first one.';
--rollback DELETE FROM AGL_NOTIFICATION WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-metrics dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_METRIC WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.')
INSERT INTO AGL_METRIC (PRODUCT_ID, METRIC_CODE, STATUS, METRIC_OWNER, IMPLEMENTED_SINCE, NOTES, UNIT,
                        TARGET_VALUE, BETTER_WHEN, CREATED_AT, UPDATED_AT)
SELECT P.ID, A.METRIC_CODE, A.STATUS, A.METRIC_OWNER, CURRENT_DATE + A.IMPLEMENTED_SINCE, A.NOTES, A.UNIT,
       A.TARGET_VALUE, A.BETTER_WHEN, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
  FROM (VALUES
        ('SAMPLE-ADX',            'M07', 'IMPLEMENTED', 'Jordan Sample', -200, 'Sample data: measured from Ready to Done on the team board.',                        'days',                 10,   'LOWER'),
        ('SAMPLE-ADX',            'M31', 'IMPLEMENTED', 'Alex Sample',   -150, 'Sample data: deployments to production counted from the release pipeline.',          'deployments per week', 3,    'HIGHER'),
        ('SAMPLE-ADX',            'M19', 'PLANNED',     'Jordan Sample', NULL, 'Sample data: coverage from SonarQube, to be added once the quality gate is agreed.', '%',                    80,   'HIGHER'),
        ('SAMPLE-CUSTODY-LEDGER', 'M02', 'IMPLEMENTED', 'Lee Sample',    -120, 'Sample data: days from the defect report to the fix in production.',                 'days',                 5,    'LOWER'),
        ('SAMPLE-CUSTODY-LEDGER', 'M24', 'PLANNED',     'Sam Sample',    NULL, 'Sample data: to be reported at every sprint review.',                                '%',                    80,   'HIGHER'),
        ('SAMPLE-SETTLEMENT',     'M17', 'NONE',        NULL,            NULL, NULL,                                                                                 'story points',         NULL, NULL)
       ) A (CODE, METRIC_CODE, STATUS, METRIC_OWNER, IMPLEMENTED_SINCE, NOTES, UNIT, TARGET_VALUE,
            BETTER_WHEN)
  JOIN DSO_PRODUCT P ON P.CODE = A.CODE;
--rollback DELETE FROM AGL_METRIC WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.');

--changeset oneview:063-sample-agl-metric-evidence dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_METRIC_EVIDENCE WHERE METRIC_ID IN (SELECT ID FROM AGL_METRIC WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'))
INSERT INTO AGL_METRIC_EVIDENCE (METRIC_ID, POSITION, LABEL, URL)
SELECT M.ID, A.POSITION, A.LABEL, A.URL
  FROM (VALUES
        ('SAMPLE-ADX',            'M07', 0, 'Team board',        'https://jira.example.com/secure/RapidBoard.jspa?rapidView=101'),
        ('SAMPLE-ADX',            'M07', 1, 'Lead time report',  'https://confluence.example.com/display/ADX/Lead+time'),
        ('SAMPLE-ADX',            'M31', 0, 'Release dashboard', 'https://grafana.example.com/d/sample-adx/releases'),
        ('SAMPLE-CUSTODY-LEDGER', 'M02', 0, 'Defect report',     'https://jira.example.com/browse/SCL-DEFECTS')
       ) A (CODE, METRIC_CODE, POSITION, LABEL, URL)
  JOIN DSO_PRODUCT P ON P.CODE = A.CODE
  JOIN AGL_METRIC M ON M.PRODUCT_ID = P.ID AND M.METRIC_CODE = A.METRIC_CODE;
--rollback DELETE FROM AGL_METRIC_EVIDENCE WHERE METRIC_ID IN (SELECT ID FROM AGL_METRIC WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'));

--changeset oneview:063-sample-agl-metric-measurements dbms:h2 context:@sample-data
--preconditions onFail:MARK_RAN
--precondition-sql-check expectedResult:12 SELECT COUNT(*) FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM AGL_METRIC_MEASUREMENT WHERE METRIC_ID IN (SELECT ID FROM AGL_METRIC WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'))
INSERT INTO AGL_METRIC_MEASUREMENT (METRIC_ID, MEASURED_ON, MEASURED_VALUE)
SELECT M.ID, CURRENT_DATE + A.MEASURED, A.MEASURED_VALUE
  FROM (VALUES
        ('SAMPLE-ADX',            'M07', -168, 18.5),
        ('SAMPLE-ADX',            'M07', -140, 16),
        ('SAMPLE-ADX',            'M07', -112, 15.2),
        ('SAMPLE-ADX',            'M07', -84,  13.8),
        ('SAMPLE-ADX',            'M07', -56,  12.5),
        ('SAMPLE-ADX',            'M07', -28,  11.9),
        ('SAMPLE-ADX',            'M31', -140, 1),
        ('SAMPLE-ADX',            'M31', -112, 1.5),
        ('SAMPLE-ADX',            'M31', -84,  2),
        ('SAMPLE-ADX',            'M31', -56,  2),
        ('SAMPLE-ADX',            'M31', -28,  2.5),
        ('SAMPLE-CUSTODY-LEDGER', 'M02', -112, 9.5),
        ('SAMPLE-CUSTODY-LEDGER', 'M02', -84,  8),
        ('SAMPLE-CUSTODY-LEDGER', 'M02', -56,  7.2),
        ('SAMPLE-CUSTODY-LEDGER', 'M02', -28,  6.1),
        ('SAMPLE-SETTLEMENT',     'M17', -42,  21),
        ('SAMPLE-SETTLEMENT',     'M17', -28,  25),
        ('SAMPLE-SETTLEMENT',     'M17', -14,  23)
       ) A (CODE, METRIC_CODE, MEASURED, MEASURED_VALUE)
  JOIN DSO_PRODUCT P ON P.CODE = A.CODE
  JOIN AGL_METRIC M ON M.PRODUCT_ID = P.ID AND M.METRIC_CODE = A.METRIC_CODE;
--rollback DELETE FROM AGL_METRIC_MEASUREMENT WHERE METRIC_ID IN (SELECT ID FROM AGL_METRIC WHERE PRODUCT_ID IN (SELECT ID FROM DSO_PRODUCT WHERE CODE IN ('SAMPLE-ADX', 'SAMPLE-FUND-ACCOUNTING', 'SAMPLE-ETF-BASKETS', 'SAMPLE-CUSTODY-LEDGER', 'SAMPLE-SETTLEMENT', 'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-DEAL-PIPELINE', 'SAMPLE-DOC-INTELLIGENCE', 'SAMPLE-FORECASTING', 'SAMPLE-FINANCE-REPORTING', 'SAMPLE-ACCESS-REVIEW') AND DESCRIPTION = 'Sample application of the local sample data; not a real BBH application.'));
