--liquibase formatted sql

--changeset oneview:057-pipeline-optional-steps dbms:oracle,h2
ALTER TABLE DSO_PIPELINE ADD OPTIONAL_STEPS VARCHAR2(500);
--rollback ALTER TABLE DSO_PIPELINE DROP COLUMN OPTIONAL_STEPS;
