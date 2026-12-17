package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class AgileReferenceSpec extends Specification {

    def "there are five maturity levels from 0 to 4, each with its name, short label and description"() {
        expect:
        AgileReference.LEVELS*.level() == [0, 1, 2, 3, 4]
        AgileReference.LEVELS*.name() == ['NON-EXISTENT', 'JUST STARTED / initial', 'DEFINED / Agile process in place',
                                          'MATURING / Developing in agile manner', 'SEASONED / Agile applied']
        AgileReference.LEVELS*.label() == ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned']
        AgileReference.LEVELS.every { it.description().length() > 100 && it.description().endsWith('.') }
        AgileReference.level(3).label() == 'Maturing'
        AgileReference.level(0).description().startsWith("The team doesn't have agile-related knowledge")
    }

    def "there are six pillars and twelve roles a respondent can choose, the last one being Other"() {
        expect:
        AgileReference.PILLARS == ['IT Shared Services', 'Custody & Markets & AI Lab', 'Fund Services & ETF',
                                   'Capital Partners Technology', 'Corporate Technology', 'Other']
        AgileReference.RESPONDENT_ROLES == ['Business Analyst', 'System Analyst', 'Agile/Scrum Master',
                                            'Product Owner', 'Product Manager', 'Developer', 'Tester',
                                            'Project Manager', 'Delivery Manager', 'People Manager',
                                            'Technical Lead', 'Other']
    }

    def "the topics support is asked for are recognised by keywords in lower case"() {
        expect:
        AgileReference.SUPPORT_TOPICS*.name() == ['Requirements gathering and refinement', 'Testing',
                                                  'Team building/integration', 'Knowledge sharing (product)',
                                                  'Agile knowledge', 'Product ownership & planning',
                                                  'Data quality / environment']
        AgileReference.SUPPORT_TOPICS.every { !it.keywords().empty }
        AgileReference.SUPPORT_TOPICS*.keywords().flatten().every { it == it.toLowerCase() }
        AgileReference.SUPPORT_TOPICS[1].keywords() == ['test', 'qa ']
        AgileReference.SUPPORT_TOPICS[6].keywords() == ['data', 'environment', ' env', 'vdi']
    }

    def "the three agreements are asked with three answers"() {
        expect:
        AgreementQuestion.values()*.name() == ['TEAM_RESULTS', 'ORGANIZATION_RESULTS', 'SHARE_DETAILS']
        AgreementQuestion.values()*.text() == ["I'd like to see the results of assessment for my team",
                                               "I'd like to see the results of assessment for the whole organization",
                                               "I'd like to share more details about my team's way of working"]
        Agreement.values()*.name() == ['YES', 'NO', 'NOT_SURE']
        Agreement.values()*.label() == ['Yes', 'No', 'Not sure']
    }

    def "the stages and statuses of an assessment are the agreed ones"() {
        expect:
        AssessmentStage.values()*.name() == ['REQUESTED', 'IN_PROGRESS', 'REPORT_REQUESTED', 'UNDER_REVIEW',
                                             'COMPLETED', 'CANCELLED']
        AssessmentStatus.values()*.name() == ['NOT_STARTED', 'REQUESTED', 'IN_PROGRESS', 'READY_FOR_REVIEW',
                                              'REPORT_REQUESTED', 'UNDER_REVIEW', 'COMPLETED', 'OVERDUE']
        AssessmentStatus.values()*.label() == ['Not started', 'Requested', 'In progress', 'Ready for review',
                                               'Report requested', 'Under review', 'Completed', 'Overdue']
    }

    def "the roles and the permissions are the agreed ones, every permission explained in one sentence"() {
        expect:
        AgileRole.values()*.name() == ['ADMIN', 'EXECUTIVE', 'DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'TEAM_OWNER',
                                       'TEAM_MEMBER', 'AGILE_COACH']
        AgileRole.values()*.label() == ['Administrator', 'Executive / Pillar manager', 'Department head',
                                        'System owner', 'Team owner', 'Team member', 'Agile coach']
        AgilePermission.values()*.name() == ['VIEW_EXECUTIVE_DASHBOARD', 'VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT',
                                             'VIEW_RESULTS', 'VIEW_REPORTS', 'REQUEST_ASSESSMENT',
                                             'START_ASSESSMENT', 'MANAGE_PARTICIPANTS', 'SEND_REMINDERS',
                                             'REQUEST_REPORT', 'REVIEW_ASSESSMENT', 'MANAGE_METRICS', 'CONFIGURE']
        AgilePermission.values()*.label() == ['View executive dashboard', 'View department dashboard', 'View product',
                                              'View results', 'View reports', 'Request assessment',
                                              'Start assessment', 'Manage participants', 'Send reminders',
                                              'Request report', 'Review assessment', 'Manage metrics',
                                              'Configure Agile COE']
        AgilePermission.values().every {
            it.description().endsWith('.') && it.description().count('.') == 1 && it.description().length() <= 120
        }
    }

    def "notifications, deliveries, documents, metrics and frameworks have the agreed values"() {
        expect:
        NotificationKind.values()*.name() == ['ASSESSMENT_REQUEST', 'INVITATION', 'REMINDER', 'THRESHOLD_REACHED',
                                              'REPORT_REQUEST', 'REPORT_UPLOADED', 'DELIVERY_TEST']
        Delivery.values()*.name() == ['RECORDED', 'SENT', 'FAILED']
        DeliveryMode.values()*.name() == ['RECORD_ONLY', 'WEBHOOK']
        DocumentKind.values()*.name() == ['XLSX', 'DOCX', 'PPTX']
        MetricStatus.values()*.name() == ['NONE', 'PLANNED', 'IMPLEMENTED']
        MetricStatus.values()*.label() == ['Not implemented', 'Planned / in progress', 'Implemented']
        AgileFramework.values()*.label() == ['Scrum', 'Kanban', 'SAFe', 'Other']
    }

    def "a notification is recorded while no delivery address is configured, sent, or failed with the reason"() {
        expect:
        DeliveryReceipt.recorded() == new DeliveryReceipt(Delivery.RECORDED,
                'Recorded, not sent: no delivery address is configured for Agile COE.')
        DeliveryReceipt.sent() == new DeliveryReceipt(Delivery.SENT, null)
        DeliveryReceipt.failed('The address answered 503') == new DeliveryReceipt(Delivery.FAILED,
                'The address answered 503')
    }
}
