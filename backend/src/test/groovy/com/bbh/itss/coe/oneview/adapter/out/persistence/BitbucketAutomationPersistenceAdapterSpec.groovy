package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification
import spock.lang.Subject

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:bitbucket-automation;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Import(BitbucketAutomationPersistenceAdapter)
class BitbucketAutomationPersistenceAdapterSpec extends Specification {

    @Subject
    @Autowired
    BitbucketAutomationPersistenceAdapter adapter

    @Autowired
    JdbcTemplate jdbc

    def account = new GenericUserAccount('svc-bitbucket', 'ois-qc.bbh.com', 'a2a-key')

    def "the account is stored in the one row and read back unchanged"() {
        expect:
        adapter.load() == Optional.empty()

        when:
        def saved = adapter.save(new BitbucketAutomation(account, 0, null))

        then:
        saved.account() == account
        saved.version() == 0
        saved.updatedAt() != null
        adapter.load().get() == saved
        jdbc.queryForMap('SELECT ID, GENERIC_USER, OIS_HOST, OIS_API_KEY FROM DSO_BITBUCKET_AUTOMATION') ==
                [ID: 1, GENERIC_USER: 'svc-bitbucket', OIS_HOST: 'ois-qc.bbh.com', OIS_API_KEY: 'a2a-key']
    }

    def "a change is written over the stored account as the next version, and an older one is refused"() {
        given:
        def first = adapter.save(new BitbucketAutomation(account, 0, null))

        when:
        def second = adapter.save(first.change(0, GenericUserAccount.NONE))

        then:
        second.version() == 1
        second.account() == GenericUserAccount.NONE
        adapter.load().get().account() == GenericUserAccount.NONE
        jdbc.queryForObject('SELECT COUNT(*) FROM DSO_BITBUCKET_AUTOMATION', Integer) == 1
        jdbc.queryForObject('SELECT OIS_API_KEY FROM DSO_BITBUCKET_AUTOMATION', String) == null

        when:
        adapter.save(new BitbucketAutomation(account, 0, null))

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION
    }
}
