--liquibase formatted sql

-- How OneView reads Bitbucket by itself, so that Self-service can fill in a service from its sources: the generic
-- user with read access to the repositories, the OIS host and the OIS API key its secret is fetched with. The secret
-- of the generic user is never stored: OneView fetches it from OIS with its certificate for every request. The
-- generic user of the Jenkins automation (changeset 053) no longer reads Bitbucket.

--changeset oneview:054-bitbucket-automation dbms:oracle,h2
CREATE TABLE DSO_BITBUCKET_AUTOMATION (
    ID                          NUMBER(19)      NOT NULL,
    GENERIC_USER                VARCHAR2(200),
    OIS_HOST                    VARCHAR2(255),
    OIS_API_KEY                 VARCHAR2(500),
    CREATED_AT                  TIMESTAMP       NOT NULL,
    UPDATED_AT                  TIMESTAMP       NOT NULL,
    VERSION                     NUMBER(19)      DEFAULT 0 NOT NULL,
    CONSTRAINT PK_DSO_BITBUCKET_AUTOMATION PRIMARY KEY (ID),
    CONSTRAINT CK_DSO_BITBUCKET_AUTOMATION_ONE_ROW CHECK (ID = 1)
);
--rollback DROP TABLE DSO_BITBUCKET_AUTOMATION;
