package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Person;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileAssessmentUseCase {

    AssessmentSubject subjectOfProduct(long productId);

    AssessmentSubject subjectOfAssessment(long assessmentId);

    AgileProductView product(Viewer viewer, long productId);

    Notified<AssessmentView> request(Viewer viewer, long productId, String note);

    AssessmentStart start(Viewer viewer, long productId, AssessmentOpening opening, List<Person> participants);

    AssessmentView cancel(Viewer viewer, long assessmentId, Long version);

    List<ParticipantView> participants(Viewer viewer, long assessmentId);

    InvitationView invite(Viewer viewer, long assessmentId, List<Person> participants, String message);

    List<OutgoingNotification> removeParticipant(Viewer viewer, long assessmentId, long participantId);

    Notified<Integer> remind(Viewer viewer, long assessmentId, List<Long> participantIds);

    MaturityResultsView results(Viewer viewer, long assessmentId);

    List<AgileNotification> notifications(Viewer viewer, long productId);
}
