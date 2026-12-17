package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import org.springframework.mock.web.MockHttpServletRequest
import spock.lang.Specification

class AgileViewerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)

    UserProfile user = UserProfile.defaultAdmin()
    def request = new MockHttpServletRequest()
    def viewers = new AgileViewer(Stub(CurrentUserProvider) { getCurrentUser() >> { user } }, request)

    def "the header that names the viewed person is X-OneView-View-As"() {
        expect:
        AgileViewer.VIEW_AS == 'X-OneView-View-As'
    }

    def "without the header the effective user is the administrator who is signed in"() {
        expect:
        viewers.current() == ADMINISTRATOR
        viewers.actual() == ADMINISTRATOR
        viewers.viewingAs() == null
    }

    def "with the header the effective user is the viewed person, who is no administrator of OneView"() {
        given:
        request.addHeader('X-OneView-View-As', header)

        expect:
        viewers.current() == new Viewer(ANNA, ANNA, false)
        viewers.actual() == ADMINISTRATOR
        viewers.viewingAs() == ANNA

        where:
        header << [ANNA, "  $ANNA ".toString()]
    }

    def "a header that says nothing is no header"() {
        given:
        request.addHeader('X-OneView-View-As', header)

        expect:
        viewers.current() == ADMINISTRATOR
        viewers.viewingAs() == null

        where:
        header << ['', '   ']
    }

    def "a user who is no administrator stays themselves, whatever the header says"() {
        given:
        user = new UserProfile('jan.nowak', 'Jan Nowak', 'jan.nowak@bbh.com', false)
        request.addHeader('X-OneView-View-As', ANNA)

        expect:
        viewers.current() == new Viewer('jan.nowak@bbh.com', 'Jan Nowak', false)
        viewers.actual() == viewers.current()
        viewers.viewingAs() == null
    }
}
