package com.bbh.itss.coe.oneview.config

import com.zaxxer.hikari.HikariDataSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest
import spock.lang.Specification

import javax.sql.DataSource

import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@JdbcTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:local-pool;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa',
        'spring.liquibase.enabled=false'])
@AutoConfigureTestDatabase(replace = NONE)
class LocalDatabasePoolSpec extends Specification {

    @Autowired
    DataSource dataSource

    def "the pool of the local profile never retires a connection, so the session that created the H2 check constraints stays open"() {
        expect:
        dataSource instanceof HikariDataSource
        (dataSource as HikariDataSource).maxLifetime == 0
    }
}
