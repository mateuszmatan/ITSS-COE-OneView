package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.EmailAddress
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.Participant
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.ScoredResponse

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound

class AssessmentStore implements AssessmentRepositoryPort, NotificationRepositoryPort, AssessmentLookupPort {

    final Map<Long, MaturityAssessment> assessments = [:]
    final Map<Long, Participant> participants = [:]
    final Map<Long, AnonymousResponse> responses = [:]
    final Map<Long, Integer> reportCounts = [:]
    final List<AgileNotification> notifications = []
    final List<Long> askedForIds = []
    final List<String> calls = []
    boolean completionLost
    int idsTaken
    private long nextId = 100

    @Override
    List<MaturityAssessment> findAssessments(long productId) {
        calls << "find assessments of product $productId".toString()
        assessments.values().findAll { it.productId() == productId } as List
    }

    @Override
    Optional<MaturityAssessment> loadAssessment(long id) {
        calls << "load assessment $id".toString()
        Optional.ofNullable(assessments[id])
    }

    @Override
    boolean lockProduct(long productId) {
        calls << "lock product $productId".toString()
        true
    }

    @Override
    Optional<MaturityAssessment> lockAssessment(long id) {
        calls << "lock assessment $id".toString()
        Optional.ofNullable(assessments[id])
    }

    @Override
    MaturityAssessment saveAssessment(MaturityAssessment assessment) {
        def saved = assessment.id() == null ? assessment.withId(nextId++).withVersion(0L)
                : assessment.withVersion(assessment.version() + 1)
        assessments[saved.id()] = saved
        saved
    }

    @Override
    boolean markThresholdReached(long assessmentId, Instant at) {
        def assessment = assessments[assessmentId]
        if (assessment.thresholdReachedAt() != null) {
            return false
        }
        assessments[assessmentId] = assessment.withThresholdReachedAt(at)
        true
    }

    @Override
    Map<Long, Participation> participation(Collection<Long> assessmentIds) {
        calls << "count participation of $assessmentIds".toString()
        assessmentIds.findAll { id -> participants.values().any { it.assessmentId() == id } }.collectEntries { id ->
            def invited = participants.values().findAll { it.assessmentId() == id }
            [(id): new Participation(invited.size(), invited.count { it.completed() } as int)]
        }
    }

    @Override
    Map<Long, Integer> reports(Collection<Long> assessmentIds) {
        assessmentIds.findAll { reportCounts.containsKey(it) }.collectEntries { [(it): reportCounts[it]] }
    }

    @Override
    List<Participant> findParticipants(long assessmentId) {
        participants.values().findAll { it.assessmentId() == assessmentId }.sort { it.id() }
    }

    @Override
    List<Participant> findInvitations(String email) {
        participants.values().findAll { it.email() == EmailAddress.normalised(email) }.sort { it.id() }
    }

    @Override
    Optional<Participant> findParticipant(String token) {
        Optional.ofNullable(participants.values().find { it.token() == token })
    }

    @Override
    Participant saveParticipant(Participant participant) {
        if (participant.id() != null && !participants.containsKey(participant.id())) {
            throw notFound('Participant', participant.id())
        }
        def saved = participant.id() != null ? participant : with(participant, nextId++, participant.completedOn())
        participants[saved.id()] = saved
        saved
    }

    @Override
    void deleteParticipant(long id) {
        participants.remove(id)
    }

    @Override
    boolean markCompleted(long participantId, LocalDate on) {
        calls << "complete participant $participantId".toString()
        def participant = participants[participantId]
        if (completionLost || participant.completed()) {
            return false
        }
        participants[participantId] = with(participant, participantId, on)
        true
    }

    @Override
    boolean responseExists(long id) {
        askedForIds << id
        if (idsTaken > 0) {
            idsTaken--
            return true
        }
        responses.containsKey(id)
    }

    @Override
    void saveResponse(AnonymousResponse response) {
        responses[response.id()] = response
    }

    @Override
    List<ScoredResponse> findResponses(long assessmentId) {
        calls << "find responses of assessment $assessmentId".toString()
        responses.values().findAll { it.assessmentId() == assessmentId }*.scored()
    }

    @Override
    AgileNotification saveNotification(AgileNotification notification) {
        def saved = new AgileNotification(nextId++, notification.productId(), notification.assessmentId(),
                notification.kind(), notification.recipient(), notification.copyTo(), notification.subject(),
                notification.body(), notification.attachments(), notification.delivery(),
                notification.deliveryDetail(), notification.createdAt(), notification.createdBy())
        notifications << saved
        saved
    }

    @Override
    void markDelivered(long notificationId, DeliveryReceipt receipt) {
        calls << 'mark delivered'
        def index = notifications.findIndexOf { it.id() == notificationId }
        if (index < 0) {
            throw notFound('Notification', notificationId)
        }
        def kept = notifications[index]
        notifications[index] = new AgileNotification(kept.id(), kept.productId(), kept.assessmentId(), kept.kind(),
                kept.recipient(), kept.copyTo(), kept.subject(), kept.body(), kept.attachments(), receipt.delivery(),
                receipt.detail(), kept.createdAt(), kept.createdBy())
    }

    @Override
    List<AgileNotification> findNotifications(long productId, int limit) {
        notifications.findAll { it.productId() == productId }.reverse().take(limit)
    }

    @Override
    Map<Long, AssessmentStatus> statusOfProducts(LocalDate today) {
        [:]
    }

    @Override
    Set<Long> participatedProducts(String email) {
        findInvitations(email).collect { assessments[it.assessmentId()].productId() } as Set
    }

    MaturityAssessment add(MaturityAssessment assessment) {
        saveAssessment(assessment)
    }

    Participant invite(long assessmentId, String email, LocalDate completedOn = null) {
        saveParticipant(new Participant(null, assessmentId, email, null, 'token-' + email,
                Instant.parse('2026-12-10T09:00:00Z'), completedOn, 0, null))
    }

    private static Participant with(Participant participant, long id, LocalDate completedOn) {
        new Participant(id, participant.assessmentId(), participant.email(), participant.name(), participant.token(),
                participant.invitedAt(), completedOn, participant.reminders(), participant.remindedAt())
    }
}
